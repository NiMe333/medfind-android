package com.example.medfind

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit

// ViewModel za HomeFragment
class HomeViewModel : androidx.lifecycle.ViewModel() {
    var userLocation: GeoPoint? = null
    var zoomLevel: Double = 18.0
    var institutions: List<Element>? = null
}

// Overpass API modeli
data class OverpassResponse(val elements: List<Element>)
data class Element(
    val id: Long,
    val lat: Double?,
    val lon: Double?,
    val center: Center?,
    val tags: Tags?
)
data class Center(val lat: Double, val lon: Double)
data class Tags(val name: String?)

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var mapView: MapView
    private lateinit var locationManager: LocationManager

    // OkHttp client z krajšimi timeouts za hitrejše odgovore
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(OverpassResponse::class.java)
    private val radiusMeters = 5000.0
    private val MIN_DISTANCE_CHANGE = 100.0 // Minimalna sprememba v metrih za ponovno nalaganje

    private val viewModel: HomeViewModel by viewModels()

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val newLocation = GeoPoint(location.latitude, location.longitude)

            // Če je to prva lokacija ali se je uporabnik premaknil dovolj daleč
            if (viewModel.userLocation == null ||
                calculateDistance(viewModel.userLocation!!, newLocation) > MIN_DISTANCE_CHANGE) {

                Log.d("HomeFragment", "Lokacija spremenjena na ($newLocation)")

                viewModel.userLocation = newLocation

                // Premakni fokus kamere na novo lokacijo z zoom 18
                mapView.controller.animateTo(newLocation, 18.0, 1000L)
                viewModel.zoomLevel = 18.0

                // Posodobi marker uporabnika
                mapView.post {
                    updateUserMarker(newLocation)
                }

                // Naloži nove ustanove
                loadHealthInstitutions(location.latitude, location.longitude, radiusMeters)
            }
        }

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mapView = view.findViewById(R.id.mapView)
        Configuration.getInstance().load(
            requireContext(),
            androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext())
        )
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)

        locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // Če imamo že lokacijo in ustanove, jih ponovno narišemo
        if (viewModel.userLocation != null) {
            mapView.controller.setZoom(viewModel.zoomLevel)
            mapView.controller.setCenter(viewModel.userLocation)

            mapView.post {
                mapView.overlays.clear()
                addUserMarker(viewModel.userLocation!!)

                if (viewModel.institutions != null) {
                    Log.d("HomeFragment", "Ponovno risanje ${viewModel.institutions!!.size} ustanov")
                    addInstitutionMarkers(viewModel.institutions!!)
                }

                mapView.invalidate()
            }
        } else {
            // Default center Slovenije
            mapView.controller.setZoom(7.0)
            mapView.controller.setCenter(GeoPoint(46.1512, 14.9955))
            mapView.invalidate()
        }

        // Vedno začnemo s spremljanjem lokacije
        startLocationUpdates()
    }

    private fun startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                requireActivity(),
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                1001
            )
            return
        }

        // Zahtevaj posodobitve vsake 5 sekund ALI pri premiku 10m
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            5000L,      // Vsake 5 sekund
            10f,        // Ali pri premiku 10 metrov
            locationListener
        )

        Log.d("HomeFragment", "Spremljanje lokacije začeto (vsake 5s)")
    }

    private fun stopLocationUpdates() {
        locationManager.removeUpdates(locationListener)
        Log.d("HomeFragment", "Spremljanje lokacije ustavljeno")
    }

    private fun calculateDistance(point1: GeoPoint, point2: GeoPoint): Double {
        val results = FloatArray(1)
        Location.distanceBetween(
            point1.latitude, point1.longitude,
            point2.latitude, point2.longitude,
            results
        )
        return results[0].toDouble()
    }

    private fun addUserMarker(point: GeoPoint) {
        // Odstrani star marker uporabnika če obstaja
        mapView.overlays.removeAll { it is Marker && it.title == "Tvoja lokacija" }

        val marker = Marker(mapView)
        marker.position = point
        marker.title = "Tvoja lokacija"
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        val size = 50
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { color = Color.BLUE; isAntiAlias = true }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        marker.icon = BitmapDrawable(resources, bitmap)

        mapView.overlays.add(0, marker) // Na začetek da je vedno na vrhu
        mapView.invalidate()
    }

    private fun updateUserMarker(point: GeoPoint) {
        // Počisti vse in ponovno nariši
        mapView.overlays.clear()
        addUserMarker(point)

        // Dodaj nazaj ustanove če obstajajo
        if (viewModel.institutions != null) {
            addInstitutionMarkers(viewModel.institutions!!)
        }
    }

    private fun addInstitutionMarkers(institutions: List<Element>) {
        Log.d("HomeFragment", "Dodajam ${institutions.size} markerjev")

        institutions.forEach { inst ->
            val instLat = inst.lat ?: inst.center?.lat
            val instLon = inst.lon ?: inst.center?.lon
            if (instLat != null && instLon != null) {
                val marker = Marker(mapView)
                marker.position = GeoPoint(instLat, instLon)
                marker.title = inst.tags?.name ?: "Zdravstvena ustanova"
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                mapView.overlays.add(marker)
            }
        }
        mapView.invalidate()
    }

    private fun loadHealthInstitutions(lat: Double, lon: Double, radius: Double) {
        Log.d("HomeFragment", "Nalagam ustanove za lokacijo ($lat, $lon)")

        lifecycleScope.launch {
            val institutions = withContext(Dispatchers.IO) {
                fetchInstitutionsNearby(lat, lon, radius)
            }

            Log.d("HomeFragment", "Pridobljenih ${institutions.size} ustanov")
            viewModel.institutions = institutions

            // Posodobi celoten prikaz z novimi ustanovami
            mapView.post {
                mapView.overlays.clear()
                addUserMarker(GeoPoint(lat, lon))
                addInstitutionMarkers(institutions)
            }
        }
    }

    private fun fetchInstitutionsNearby(lat: Double, lon: Double, radius: Double): List<Element> {
        return try {
            // Krajši timeout za hitrejši odgovor
            val query = """
                [out:json][timeout:15];
                (
                  node["amenity"~"hospital|clinic|doctors|pharmacy"](around:$radius,$lat,$lon);
                  way["amenity"~"hospital|clinic|doctors|pharmacy"](around:$radius,$lat,$lon);
                  relation["amenity"~"hospital|clinic|doctors|pharmacy"](around:$radius,$lat,$lon);
                );
                out center;
            """.trimIndent()

            val body = query.toRequestBody("text/plain".toMediaType())
            val request = Request.Builder()
                .url("https://overpass-api.de/api/interpreter")
                .post(body)
                .build()

            val startTime = System.currentTimeMillis()
            client.newCall(request).execute().use { response ->
                val duration = System.currentTimeMillis() - startTime

                if (!response.isSuccessful) {
                    Log.e("HomeFragment", "API klic ni uspel: ${response.code}")
                    return emptyList()
                }

                val json = response.body?.string() ?: return emptyList()
                val result = adapter.fromJson(json)?.elements ?: emptyList()

                Log.d("HomeFragment", "API vrnil ${result.size} ustanov v ${duration}ms")
                result
            }
        } catch (e: Exception) {
            Log.e("HomeFragment", "Napaka pri API klicu", e)
            e.printStackTrace()
            emptyList()
        }
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        // Ponovno začni spremljanje lokacije ko se fragment vrne
        if (viewModel.userLocation != null) {
            startLocationUpdates()
        }
    }

    override fun onPause() {
        // Ustavi spremljanje lokacije ko fragment ni viden
        stopLocationUpdates()
        mapView.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        stopLocationUpdates()
        super.onDestroyView()
    }
}