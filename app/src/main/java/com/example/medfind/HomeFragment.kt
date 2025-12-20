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

// ViewModel za HomeFragment
class HomeViewModel : androidx.lifecycle.ViewModel() {
    var userLocation: GeoPoint? = null
    var zoomLevel: Double = 13.0
    var institutions: List<Element>? = null
    var markersAdded = false // Flag za sledenje ali so markerji že dodani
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

// Lastna struktura za lokacijo
data class LocationData(
    val mTime: Long = 0L,
    val mElapsedRealtimeNanos: Long = 0L,
    val mLatitude: Double = 0.0,
    val mLongitude: Double = 0.0,
    val mAltitude: Double = 0.0,
    val mSpeed: Float = 0.0f,
    val mBearing: Float = 0.0f,
    val mHorizontalAccuracyMeters: Float = 0.0f,
    val mVerticalAccuracyMeters: Float = 0.0f,
    val mSpeedAccuracyMetersPerSecond: Float = 0.0f,
    val mBearingAccuracyDegrees: Float = 0.0f
)

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var mapView: MapView
    private lateinit var locationManager: LocationManager
    private val client = OkHttpClient()
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(OverpassResponse::class.java)
    private val radiusMeters = 5000.0

    private val viewModel: HomeViewModel by viewModels()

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

            // Počakamo da se MapView inicializira, nato dodamo markerje
            mapView.post {
                // Počistimo vse stare overlaye pred dodajanjem novih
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

            // Pridobimo lokacijo uporabnika
            requestUserLocation()
        }
    }

    private fun requestUserLocation() {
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

        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            2000L,
            1f,
            object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val userPoint = GeoPoint(location.latitude, location.longitude)

                    mapView.controller.setZoom(18.0)
                    mapView.controller.setCenter(userPoint)

                    viewModel.userLocation = userPoint
                    viewModel.zoomLevel = 18.0

                    addUserMarker(userPoint)

                    // API klic samo, če še nimamo ustanov
                    if (viewModel.institutions == null) {
                        loadHealthInstitutions(location.latitude, location.longitude, radiusMeters)
                    }

                    locationManager.removeUpdates(this)
                }
            }
        )
    }

    private fun addUserMarker(point: GeoPoint) {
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

        mapView.overlays.add(marker)
        mapView.invalidate()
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

                Log.d("HomeFragment", "Dodan marker: ${marker.title} na (${instLat}, ${instLon})")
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

            // Dodamo markerje direktno, brez mapView.post
            addInstitutionMarkers(institutions)
        }
    }

    private fun fetchInstitutionsNearby(lat: Double, lon: Double, radius: Double): List<Element> {
        return try {
            val query = """
                [out:json][timeout:50];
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

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e("HomeFragment", "API klic ni uspel: ${response.code}")
                    return emptyList()
                }
                val json = response.body?.string() ?: return emptyList()
                val result = adapter.fromJson(json)?.elements ?: emptyList()
                Log.d("HomeFragment", "API vrnil ${result.size} ustanov")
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
    }

    override fun onPause() {
        mapView.onPause()
        super.onPause()
    }
}