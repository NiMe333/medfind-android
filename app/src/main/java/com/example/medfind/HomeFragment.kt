package com.example.medfind

import android.widget.ImageView
import android.widget.TextView
import org.osmdroid.views.overlay.infowindow.InfoWindow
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
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// ViewModel za HomeFragment
class HomeViewModel : androidx.lifecycle.ViewModel() {
    var userLocation: GeoPoint? = null
    var zoomLevel: Double = 18.0
    var institutions: List<Element>? = null
    var nearestHospital: Element? = null
    var routePolyline: Polyline? = null
    var routePoints: List<GeoPoint>? = null  // ← DODAJ TO - shrani koordinate poti
    var destinationPoint: GeoPoint? = null   // ← DODAJ TO - destinacija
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
data class Tags(val name: String?, val amenity: String?)

// OSRM API modeli za navigacijo
data class OSRMResponse(val routes: List<Route>?)
data class Route(val geometry: String?, val distance: Double?, val duration: Double?)

// Dodaj na začetek datoteke, pred class HomeFragment
class CustomInfoWindow(
    private val mapView: MapView,
    private val context: Context,
    private val onNavigateClick: (GeoPoint) -> Unit
) : InfoWindow(R.layout.custom_marker_info, mapView) {

    override fun onOpen(item: Any?) {
        val marker = item as? Marker ?: return

        val infoIcon = mView.findViewById<ImageView>(R.id.infoIcon)
        val infoType = mView.findViewById<TextView>(R.id.infoType)
        val infoTitle = mView.findViewById<TextView>(R.id.infoTitle)
        val infoDistance = mView.findViewById<TextView>(R.id.infoDistance)
        val btnNavigate = mView.findViewById<MaterialButton>(R.id.btnNavigate)

        // Nastavi ime
        infoTitle.text = marker.title ?: "Neznana ustanova"

        // Nastavi tip in ikono glede na amenity
        val amenity = marker.snippet ?: ""
        when (amenity) {
            "hospital" -> {
                infoIcon.setImageResource(R.drawable.ic_hospital)
                infoType.text = "BOLNIŠNICA"
                infoIcon.setColorFilter(context.getColor(android.R.color.holo_red_light))
            }
            "pharmacy" -> {
                infoIcon.setImageResource(R.drawable.ic_pharmacy)
                infoType.text = "LEKARNA"
                infoIcon.setColorFilter(context.getColor(android.R.color.holo_green_light))
            }
            "clinic" -> {
                infoIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                infoType.text = "AMBULANTA"
                infoIcon.setColorFilter(context.getColor(android.R.color.holo_blue_light))
            }
            else -> {
                infoIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                infoType.text = "ZDRAVSTVENA USTANOVA"
                infoIcon.setColorFilter(context.getColor(android.R.color.darker_gray))
            }
        }

        // Izračunaj razdaljo (če je na voljo userLocation)
        val subDescription = marker.subDescription
        if (subDescription != null) {
            infoDistance.text = subDescription
            infoDistance.visibility = View.VISIBLE
        } else {
            infoDistance.visibility = View.GONE
        }

        // Klik na navigacijo
        btnNavigate.setOnClickListener {
            onNavigateClick(marker.position)
            close()
        }
    }

    override fun onClose() {
        // Cleanup če je potrebno
    }
}
class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var mapView: MapView
    private lateinit var locationManager: LocationManager
    private lateinit var sosFab: MaterialButton

    // OkHttp client z daljšimi timeouts
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(OverpassResponse::class.java)
    private val osrmAdapter = moshi.adapter(OSRMResponse::class.java)
    private val radiusMeters = 3000.0
    private val MIN_DISTANCE_CHANGE = 100.0

    private val viewModel: HomeViewModel by viewModels()

    // Različni Overpass strežniki za fallback
    private val overpassServers = listOf(
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://overpass.openstreetmap.fr/api/interpreter"
    )

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val newLocation = GeoPoint(location.latitude, location.longitude)

            if (viewModel.userLocation == null ||
                calculateDistance(viewModel.userLocation!!, newLocation) > MIN_DISTANCE_CHANGE) {

                Log.d("HomeFragment", "Lokacija spremenjena na ($newLocation)")

                viewModel.userLocation = newLocation

                mapView.controller.animateTo(newLocation, 18.0, 1000L)
                viewModel.zoomLevel = 18.0

                mapView.post {
                    updateUserMarker(newLocation)
                }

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
        sosFab = view.findViewById(R.id.sosFab)

        // Počisti stare overlaye če obstajajo
        mapView.overlays.clear()

        Configuration.getInstance().load(
            requireContext(),
            androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext())
        )
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)

        locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager

        // SOS button click handler
        sosFab.setOnClickListener {
            handleSOSClick()
        }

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

                // Ponovno nariši pot če obstaja
                if (viewModel.routePoints != null) {
                    Log.d("HomeFragment", "Obnavljam pot z ${viewModel.routePoints!!.size} točkami")

                    val newPolyline = Polyline().apply {
                        outlinePaint.color = Color.RED
                        outlinePaint.strokeWidth = 8f

                        // Če je samo 2 točki, uporabi črtkano linijo (direktna linija)
                        if (viewModel.routePoints!!.size == 2) {
                            outlinePaint.setPathEffect(
                                android.graphics.DashPathEffect(floatArrayOf(20f, 10f), 0f)
                            )
                        }
                    }

                    viewModel.routePoints!!.forEach { point ->
                        newPolyline.addPoint(point)
                    }

                    viewModel.routePolyline = newPolyline
                    mapView.overlays.add(newPolyline)
                }

                mapView.invalidate()
            }
        } else {
            mapView.controller.setZoom(7.0)
            mapView.controller.setCenter(GeoPoint(46.1512, 14.9955))
            mapView.invalidate()
        }

        startLocationUpdates()
    }    private fun handleSOSClick() {
        val userLoc = viewModel.userLocation
        val institutions = viewModel.institutions

        if (userLoc == null) {
            Toast.makeText(requireContext(), "Čakam na lokacijo...", Toast.LENGTH_SHORT).show()
            return
        }

        if (institutions.isNullOrEmpty()) {
            Toast.makeText(requireContext(), "Nalagam ustanove...", Toast.LENGTH_SHORT).show()
            return
        }

        // Najdi najbližjo bolnišnico
        val hospitals = institutions.filter {
            it.tags?.amenity == "hospital"
        }

        if (hospitals.isEmpty()) {
            Toast.makeText(requireContext(), "Ni najdenih bolnišnic v bližini", Toast.LENGTH_SHORT).show()
            return
        }

        val nearest = hospitals.minByOrNull { hospital ->
            val hospLat = hospital.lat ?: hospital.center?.lat ?: return@minByOrNull Double.MAX_VALUE
            val hospLon = hospital.lon ?: hospital.center?.lon ?: return@minByOrNull Double.MAX_VALUE
            val hospLocation = GeoPoint(hospLat, hospLon)
            calculateDistance(userLoc, hospLocation)
        }

        if (nearest != null) {
            viewModel.nearestHospital = nearest
            val hospLat = nearest.lat ?: nearest.center?.lat!!
            val hospLon = nearest.lon ?: nearest.center?.lon!!
            val distance = calculateDistance(userLoc, GeoPoint(hospLat, hospLon))

            Toast.makeText(
                requireContext(),
                "Najbližja: ${nearest.tags?.name ?: "Bolnišnica"} (${String.format("%.1f", distance/1000)}km)",
                Toast.LENGTH_LONG
            ).show()

            // Nariši pot
            drawRouteToHospital(userLoc, GeoPoint(hospLat, hospLon))

            // Zoomaj na bolnišnico
            mapView.controller.animateTo(GeoPoint(hospLat, hospLon), 16.0, 1500L)
        }
    }

    private fun drawRouteToHospital(from: GeoPoint, to: GeoPoint) {
        lifecycleScope.launch {
            val route = withContext(Dispatchers.IO) {
                fetchRoute(from, to)
            }

            if (route != null) {
                // Odstrani staro pot
                viewModel.routePolyline?.let { mapView.overlays.remove(it) }

                val polyline = Polyline().apply {
                    outlinePaint.color = Color.RED
                    outlinePaint.strokeWidth = 8f
                }

                route.forEach { point ->
                    polyline.addPoint(point)
                }

                viewModel.routePolyline = polyline
                viewModel.routePoints = route  // ← SHRANI koordinate
                viewModel.destinationPoint = to  // ← SHRANI destinacijo

                mapView.overlays.add(polyline)
                mapView.invalidate()

                Log.d("HomeFragment", "Pot narisana z ${route.size} točkami")
            } else {
                // Fallback: direktna linija
                drawDirectLine(from, to)
            }
        }
    }

    private fun drawDirectLine(from: GeoPoint, to: GeoPoint) {
        viewModel.routePolyline?.let { mapView.overlays.remove(it) }

        val polyline = Polyline().apply {
            outlinePaint.color = Color.RED
            outlinePaint.strokeWidth = 8f
            outlinePaint.setPathEffect(android.graphics.DashPathEffect(floatArrayOf(20f, 10f), 0f))
        }

        polyline.addPoint(from)
        polyline.addPoint(to)

        viewModel.routePolyline = polyline
        viewModel.routePoints = listOf(from, to)  // ← SHRANI koordinate
        viewModel.destinationPoint = to  // ← SHRANI destinacijo

        mapView.overlays.add(polyline)
        mapView.invalidate()

        Log.d("HomeFragment", "Direktna linija narisana")
    }

    private fun fetchRoute(from: GeoPoint, to: GeoPoint): List<GeoPoint>? {
        var attempts = 0
        val maxAttempts = 3

        while (attempts < maxAttempts) {
            try {
                // OSRM API za routing (brezplačen open-source routing service)
                val url = "https://router.project-osrm.org/route/v1/driving/" +
                        "${from.longitude},${from.latitude};${to.longitude},${to.latitude}" +
                        "?overview=full&geometries=polyline"

                val request = Request.Builder()
                    .url(url)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.code == 504 && attempts < maxAttempts - 1) {
                        attempts++
                        Log.w("HomeFragment", "OSRM timeout, poskus ${attempts + 1}/$maxAttempts")
                        Thread.sleep(2000)
                        return@use
                    }

                    if (!response.isSuccessful) {
                        Log.e("HomeFragment", "OSRM klic ni uspel: ${response.code}")
                        if (attempts < maxAttempts - 1) {
                            attempts++
                            Thread.sleep(2000)
                            return@use
                        }
                        return null
                    }

                    val json = response.body?.string() ?: return null
                    val osrmResponse = osrmAdapter.fromJson(json)
                    val geometry = osrmResponse?.routes?.firstOrNull()?.geometry

                    if (geometry != null) {
                        return decodePolyline(geometry)
                    }

                    return null
                }
            } catch (e: Exception) {
                Log.e("HomeFragment", "Napaka pri OSRM klicu (poskus ${attempts + 1})", e)
                if (attempts >= maxAttempts - 1) {
                    return null
                }
                attempts++
                Thread.sleep(2000)
            }
        }
        return null
    }

    // Dekodiranje polyline formata (Google/OSRM format)
    private fun decodePolyline(encoded: String): List<GeoPoint> {
        val poly = mutableListOf<GeoPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            val latLng = GeoPoint(lat.toDouble() / 1E5, lng.toDouble() / 1E5)
            poly.add(latLng)
        }

        return poly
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

        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            5000L,
            10f,
            locationListener
        )

        Log.d("HomeFragment", "Spremljanje lokacije začeto (vsake 5s)")
    }

    private fun stopLocationUpdates() {
        locationManager.removeUpdates(locationListener)
        Log.d("HomeFragment", "Spremljanje lokacije ustavljeno")
    }

    private fun calculateDistance(point1: GeoPoint, point2: GeoPoint): Double {
        val R = 6371000.0 // Radius zemlje v metrih
        val lat1Rad = Math.toRadians(point1.latitude)
        val lat2Rad = Math.toRadians(point2.latitude)
        val dLat = Math.toRadians(point2.latitude - point1.latitude)
        val dLon = Math.toRadians(point2.longitude - point1.longitude)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1Rad) * cos(lat2Rad) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return R * c
    }

    private fun addUserMarker(point: GeoPoint) {
        mapView.overlays.removeAll { it is Marker && it.title == "Tvoja lokacija" }

        val marker = Marker(mapView)
        marker.position = point
        marker.title = "Tvoja lokacija"
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.setInfoWindowAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)

        val size = 50
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply { color = Color.BLUE; isAntiAlias = true }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        marker.icon = BitmapDrawable(resources, bitmap)

        mapView.overlays.add(0, marker)
        mapView.invalidate()
    }

    private fun updateUserMarker(point: GeoPoint) {
        // Najprej odstrani samo user marker
        mapView.overlays.removeAll { it is Marker && it.title == "Tvoja lokacija" }

        // Dodaj novega
        addUserMarker(point)

        // Če institucije še niso dodane, jih dodaj
        if (viewModel.institutions != null) {
            // Preveri če so že na mapi
            val hasInstitutionMarkers = mapView.overlays.any {
                it is Marker && it.title != "Tvoja lokacija"
            }

            if (!hasInstitutionMarkers) {
                addInstitutionMarkers(viewModel.institutions!!)
            }
        }

        // Ponovno dodaj pot če obstaja
        if (viewModel.routePolyline != null && !mapView.overlays.contains(viewModel.routePolyline)) {
            mapView.overlays.add(viewModel.routePolyline)
        }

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
                marker.snippet = inst.tags?.amenity // Shrani tip za InfoWindow
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

                // Izračunaj razdaljo če imamo user location
                viewModel.userLocation?.let { userLoc ->
                    val distance = calculateDistance(userLoc, marker.position)
                    marker.subDescription = String.format("%.1f km stran", distance / 1000)
                }

                // Različne ikone za različne tipe
                when (inst.tags?.amenity) {
                    "hospital" -> {
                        marker.icon = resources.getDrawable(R.drawable.ic_hospital, null)
                    }
                    "pharmacy" -> {
                        marker.icon = resources.getDrawable(R.drawable.ic_pharmacy, null)
                    }
                    else -> {
                        marker.icon = resources.getDrawable(android.R.drawable.ic_menu_mylocation, null)
                    }
                }

                // Nastavi custom InfoWindow
                marker.infoWindow = CustomInfoWindow(mapView, requireContext()) { position ->
                    // Ko uporabnik klikne "Navigiraj"
                    viewModel.userLocation?.let { userLoc ->
                        drawRouteToHospital(userLoc, position)
                        mapView.controller.animateTo(position, 16.0, 1500L)
                        Toast.makeText(
                            requireContext(),
                            "Navigacija do ${marker.title}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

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

            mapView.post {
                mapView.overlays.clear()
                addUserMarker(GeoPoint(lat, lon))
                addInstitutionMarkers(institutions)

                // Ponovno dodaj pot če obstaja
                if (viewModel.routePolyline != null) {
                    mapView.overlays.add(viewModel.routePolyline)
                }
            }
        }
    }

    private fun fetchInstitutionsNearby(lat: Double, lon: Double, radius: Double): List<Element> {
        var attempts = 0
        val maxAttempts = 3
        var serverIndex = 0

        while (attempts < maxAttempts) {
            try {
                val query = """
                    [out:json][timeout:25];
                    (
                      node["amenity"="hospital"](around:$radius,$lat,$lon);
                      way["amenity"="hospital"](around:$radius,$lat,$lon);
                      node["amenity"="clinic"](around:$radius,$lat,$lon);
                      way["amenity"="clinic"](around:$radius,$lat,$lon);
                      node["amenity"="pharmacy"](around:$radius,$lat,$lon);
                      way["amenity"="pharmacy"](around:$radius,$lat,$lon);
                    );
                    out center;
                """.trimIndent()

                val body = query.toRequestBody("text/plain".toMediaType())
                val currentServer = overpassServers[serverIndex % overpassServers.size]

                Log.d("HomeFragment", "Poskus ${attempts + 1}/$maxAttempts z strežnikom: $currentServer")

                val request = Request.Builder()
                    .url(currentServer)
                    .post(body)
                    .build()

                val startTime = System.currentTimeMillis()
                client.newCall(request).execute().use { response ->
                    val duration = System.currentTimeMillis() - startTime

                    if (response.code == 504) {
                        Log.w("HomeFragment", "504 Timeout na $currentServer po ${duration}ms")
                        if (attempts < maxAttempts - 1) {
                            attempts++
                            serverIndex++
                            Thread.sleep(2000)
                            return@use
                        }
                        return emptyList()
                    }

                    if (!response.isSuccessful) {
                        Log.e("HomeFragment", "API klic ni uspel: ${response.code} na $currentServer")
                        if (attempts < maxAttempts - 1) {
                            attempts++
                            serverIndex++
                            Thread.sleep(2000)
                            return@use
                        }
                        return emptyList()
                    }

                    val json = response.body?.string() ?: return emptyList()
                    val result = adapter.fromJson(json)?.elements ?: emptyList()

                    Log.d("HomeFragment", "API vrnil ${result.size} ustanov v ${duration}ms z $currentServer")
                    return result
                }
            } catch (e: Exception) {
                Log.e("HomeFragment", "Napaka pri API klicu (poskus ${attempts + 1}/$maxAttempts)", e)
                if (attempts >= maxAttempts - 1) {
                    e.printStackTrace()
                    return emptyList()
                }
                attempts++
                serverIndex++
                Thread.sleep(2000)
            }
        }
        return emptyList()
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        if (viewModel.userLocation != null) {
            startLocationUpdates()
        }
    }

    override fun onPause() {
        stopLocationUpdates()
        mapView.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        stopLocationUpdates()

        // Počisti samo MapView overlaye, ne ViewModel podatkov
        mapView.overlays.clear()

        // NE nastavljaj routePolyline na null - samo ga odstrani iz mape
        viewModel.routePolyline = null

        // routePoints in destinationPoint ostaneta v ViewModelu za ponovno uporabo

        // Počisti MapView
        mapView.onDetach()

        super.onDestroyView()
    }
}