package com.example.medfind

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.lib.Institution
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.concurrent.TimeUnit

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var mapView: MapView
    private lateinit var locationManager: LocationManager
    private lateinit var sosFab: MaterialButton

    private val radiusMeters = 3000.0
    private val MIN_DISTANCE_CHANGE = 100.0

    private val viewModel: HomeViewModel by viewModels()

    // Repositories
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val healthRepo = HealthInstitutionsRepository(client)
    private val routingRepo = RoutingRepository(client)

    private var pendingInstitution: Institution? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val newLocation = GeoPoint(location.latitude, location.longitude)

            if (viewModel.userLocation == null ||
                GeoUtils.calculateDistance(viewModel.userLocation!!, newLocation) > MIN_DISTANCE_CHANGE
            ) {

                Log.d("HomeFragment", "Lokacija spremenjena na ($newLocation)")

                val wasNull = viewModel.userLocation == null
                viewModel.userLocation = newLocation

                mapView.controller.animateTo(newLocation, 18.0, 1000L)
                viewModel.zoomLevel = 18.0

                mapView.post {
                    updateUserMarker(newLocation)
                }

                // Če imamo čakajočo institucijo in smo ravno dobili prvo lokacijo
                if (wasNull && pendingInstitution != null) {
                    Log.d("HomeFragment", "Risanje poti do čakajoče institucije")
                    drawRouteTo(pendingInstitution!!)
                    pendingInstitution = null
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

        mapView.overlays.clear()

        Configuration.getInstance().load(
            requireContext(),
            androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext())
        )
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)

        locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager

        sosFab.setOnClickListener {
            handleSOSClick()
        }

        // Najprej preveri za navigacijo do institucije
        val shouldNavigate = arguments?.getBoolean("navigateToInstitution", false) ?: false
        val institution = arguments?.getSerializable("institution") as? Institution

        if (shouldNavigate && institution != null) {
            // Počisti argumente najprej
            arguments?.clear()

            // Nastavi zemljevid
            mapView.post {
                handleInstitutionNavigation(institution)
            }
        } else if (viewModel.userLocation != null) {
            // Normalen prikaz z obstoječo lokacijo
            mapView.controller.setZoom(viewModel.zoomLevel)
            mapView.controller.setCenter(viewModel.userLocation)

            mapView.post {
                mapView.overlays.clear()
                addUserMarker(viewModel.userLocation!!)

                if (viewModel.institutions != null) {
                    Log.d("HomeFragment", "Ponovno risanje ${viewModel.institutions!!.size} ustanov")
                    addInstitutionMarkers(viewModel.institutions!!)
                }

                if (viewModel.routePoints != null) {
                    Log.d("HomeFragment", "Obnavljam pot z ${viewModel.routePoints!!.size} točkami")

                    val newPolyline = Polyline().apply {
                        outlinePaint.color = Color.RED
                        outlinePaint.strokeWidth = 8f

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
            // Še ni lokacije - prikaži Slovenijo
            mapView.controller.setZoom(7.0)
            mapView.controller.setCenter(GeoPoint(46.1512, 14.9955))
            mapView.invalidate()
        }

        startLocationUpdates()
    }

    private fun handleInstitutionNavigation(institution: Institution) {
        // Nastavi zoom in centriraj na institucijo
        val institutionLocation = GeoPoint(institution.latitude, institution.longitude)
        mapView.controller.setZoom(17.0)
        mapView.controller.setCenter(institutionLocation)

        // Počisti obstoječe overlaye
        mapView.overlays.clear()

        // Dodaj marker za institucijo
        val marker = Marker(mapView)
        marker.position = institutionLocation
        marker.title = institution.name
        marker.snippet = institution.address
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

        // Nastavi ikono glede na tip
        when {
            institution.isHospital() -> {
                marker.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_hospital)
            }
            institution.isPharmacy() -> {
                marker.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_pharmacy)
            }
            institution.isClinic() -> {
                marker.icon = ContextCompat.getDrawable(requireContext(), android.R.drawable.ic_menu_mylocation)
            }
        }

        mapView.overlays.add(marker)

        // Če imamo uporabnikovo lokacijo, nariši pot
        if (viewModel.userLocation != null) {
            // Dodaj uporabniški marker
            addUserMarker(viewModel.userLocation!!)

            // Nariši pot do institucije
            drawRouteTo(institution)
        } else {
            // Shrani institucijo za risanje poti, ko dobimo lokacijo
            pendingInstitution = institution
            Log.d("HomeFragment", "Lokacija še ni na voljo, čakam...")
            Toast.makeText(
                requireContext(),
                "Čakam na lokacijo...",
                Toast.LENGTH_SHORT
            ).show()
        }

        mapView.invalidate()

        Toast.makeText(
            requireContext(),
            "Navigacija do ${institution.name}",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun drawRouteTo(institution: Institution) {
        viewModel.userLocation?.let { userLoc ->
            val institutionLocation = GeoPoint(institution.latitude, institution.longitude)

            lifecycleScope.launch {
                try {
                    val route = withContext(Dispatchers.IO) {
                        routingRepo.fetchRoute(userLoc, institutionLocation)
                    }

                    if (route != null && route.isNotEmpty()) {
                        // Odstrani staro pot
                        viewModel.routePolyline?.let { mapView.overlays.remove(it) }

                        // Dodaj novo pot
                        val polyline = Polyline().apply {
                            outlinePaint.color = Color.RED
                            outlinePaint.strokeWidth = 8f
                        }

                        route.forEach { point ->
                            polyline.addPoint(point)
                        }

                        viewModel.routePolyline = polyline
                        viewModel.routePoints = route
                        mapView.overlays.add(polyline)
                        mapView.invalidate()

                        Log.d("HomeFragment", "Pot narisana do ${institution.name}")
                    } else {
                        // Fallback - nariši direktno črto
                        val polyline = Polyline().apply {
                            outlinePaint.color = Color.RED
                            outlinePaint.strokeWidth = 8f
                            outlinePaint.setPathEffect(
                                android.graphics.DashPathEffect(floatArrayOf(20f, 10f), 0f)
                            )
                            addPoint(userLoc)
                            addPoint(institutionLocation)
                        }

                        viewModel.routePolyline = polyline
                        viewModel.routePoints = listOf(userLoc, institutionLocation)
                        mapView.overlays.add(polyline)
                        mapView.invalidate()

                        Toast.makeText(
                            requireContext(),
                            "Prikazana je direktna razdalja",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } catch (e: Exception) {
                    Log.e("HomeFragment", "Napaka pri risanju poti", e)
                    Toast.makeText(
                        requireContext(),
                        "Napaka pri izračunu poti",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun handleSOSClick() {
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

        val hospitals = institutions.filter { it.tags?.amenity == "hospital" }

        if (hospitals.isEmpty()) {
            Toast.makeText(requireContext(), "Ni najdenih bolnišnic v bližini", Toast.LENGTH_SHORT).show()
            return
        }

        val nearest = hospitals.minByOrNull { hospital ->
            val hospLat = hospital.lat ?: hospital.center?.lat ?: return@minByOrNull Double.MAX_VALUE
            val hospLon = hospital.lon ?: hospital.center?.lon ?: return@minByOrNull Double.MAX_VALUE
            val hospLocation = GeoPoint(hospLat, hospLon)
            GeoUtils.calculateDistance(userLoc, hospLocation)
        }

        if (nearest != null) {
            viewModel.nearestHospital = nearest
            val hospLat = nearest.lat ?: nearest.center?.lat!!
            val hospLon = nearest.lon ?: nearest.center?.lon!!
            val distance = GeoUtils.calculateDistance(userLoc, GeoPoint(hospLat, hospLon))

            Toast.makeText(
                requireContext(),
                "Najbližja: ${nearest.tags?.name ?: "Bolnišnica"} (${String.format("%.1f", distance / 1000)}km)",
                Toast.LENGTH_LONG
            ).show()

            drawRouteToHospital(userLoc, GeoPoint(hospLat, hospLon))
            mapView.controller.animateTo(GeoPoint(hospLat, hospLon), 17.0, 1500L)
        }
    }

    private fun drawRouteToHospital(from: GeoPoint, to: GeoPoint) {
        lifecycleScope.launch {
            val route = withContext(Dispatchers.IO) {
                routingRepo.fetchRoute(from, to)
            }

            if (route != null) {
                viewModel.routePolyline?.let { mapView.overlays.remove(it) }

                val polyline = Polyline().apply {
                    outlinePaint.color = Color.RED
                    outlinePaint.strokeWidth = 8f
                }

                route.forEach { point ->
                    polyline.addPoint(point)
                }

                viewModel.routePolyline = polyline
                viewModel.routePoints = route
                viewModel.destinationPoint = to

                mapView.overlays.add(polyline)
                mapView.invalidate()

                Log.d("HomeFragment", "Pot narisana z ${route.size} točkami")
            } else {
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
        viewModel.routePoints = listOf(from, to)
        viewModel.destinationPoint = to

        mapView.overlays.add(polyline)
        mapView.invalidate()

        Log.d("HomeFragment", "Direktna linija narisana")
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

    private fun addUserMarker(point: GeoPoint) {
        mapView.overlays.removeAll { it is Marker && it.title == "Tvoja lokacija" }

        val marker = MapUtils.createUserMarker(requireContext(), mapView, point)
        mapView.overlays.add(0, marker)
        mapView.invalidate()
    }

    private fun updateUserMarker(point: GeoPoint) {
        mapView.overlays.removeAll { it is Marker && it.title == "Tvoja lokacija" }

        addUserMarker(point)

        if (viewModel.institutions != null) {
            val hasInstitutionMarkers = mapView.overlays.any {
                it is Marker && it.title != "Tvoja lokacija"
            }

            if (!hasInstitutionMarkers) {
                addInstitutionMarkers(viewModel.institutions!!)
            }
        }

        if (viewModel.routePolyline != null && !mapView.overlays.contains(viewModel.routePolyline)) {
            mapView.overlays.add(viewModel.routePolyline)
        }

        mapView.invalidate()
    }

    private fun addInstitutionMarkers(institutions: List<Element>) {
        Log.d("HomeFragment", "Dodajam ${institutions.size} markerjev")

        institutions.forEach { inst ->
            val marker = MapUtils.createInstitutionMarker(
                requireContext(),
                mapView,
                inst,
                viewModel.userLocation,
                onNavigateClick = { position ->
                    // Navigacija
                    viewModel.userLocation?.let { userLoc ->
                        drawRouteToHospital(userLoc, position)
                        mapView.controller.animateTo(position, 18.0, 1500L)
                        Toast.makeText(
                            requireContext(),
                            "Navigacija do ${inst.tags?.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onInfoClick = { element ->
                    // Pretvori Element v Institution in odpri InstituteFragment
                    val institution = elementToInstitution(element)
                    openInstituteFragment(institution)
                }
            )

            marker?.let { mapView.overlays.add(it) }
        }
        mapView.invalidate()
    }

    private fun elementToInstitution(element: Element): Institution {
        val tags = element.tags
        val instLat = element.lat ?: element.center?.lat ?: 0.0
        val instLon = element.lon ?: element.center?.lon ?: 0.0

        val address = buildAddress(tags)

        val phones = mutableListOf<String>()
        tags?.phone?.let { phones.add(it) }
        tags?.contactPhone?.let { if (!phones.contains(it)) phones.add(it) }

        val email = tags?.contactEmail ?: tags?.email
        val website = tags?.contactWebsite ?: tags?.website

        return Institution(
            name = tags?.name ?: "Neznana ustanova",
            address = address,
            latitude = instLat,
            longitude = instLon,
            amenity = tags?.amenity,
            phones = phones,
            email = email,
            website = website,
            openingHours = tags?.opening_hours,
            emergency = tags?.emergency,
            healthcare = tags?.healthcare,
            speciality = tags?.speciality,
            contacts = tags?.amenity
        )
    }

    private fun buildAddress(tags: Tags?): String {
        if (tags == null) return "Naslov ni na voljo"

        val parts = mutableListOf<String>()

        tags.street?.let { street ->
            val address = if (tags.houseNumber != null) {
                "$street ${tags.houseNumber}"
            } else {
                street
            }
            parts.add(address)
        }

        val cityPart = when {
            tags.postcode != null && tags.city != null -> "${tags.postcode} ${tags.city}"
            tags.city != null -> tags.city
            else -> null
        }
        cityPart?.let { parts.add(it) }

        return if (parts.isNotEmpty()) {
            parts.joinToString(", ")
        } else {
            tags.name ?: "Naslov ni na voljo"
        }
    }

    private fun openInstituteFragment(institution: Institution) {
        val bundle = Bundle().apply {
            putSerializable("institution", institution)
            viewModel.userLocation?.let {
                putDouble("userLat", it.latitude)
                putDouble("userLon", it.longitude)
            }
        }

        findNavController().navigate(
            R.id.action_homeFragment_to_instituteFragment,
            bundle
        )
    }

    private fun loadHealthInstitutions(lat: Double, lon: Double, radius: Double) {
        Log.d("HomeFragment", "Nalagam ustanove za lokacijo ($lat, $lon)")

        lifecycleScope.launch {
            val institutions = withContext(Dispatchers.IO) {
                healthRepo.fetchInstitutionsNearby(lat, lon, radius)
            }

            Log.d("HomeFragment", "Pridobljenih ${institutions.size} ustanov")
            viewModel.institutions = institutions

            mapView.post {
                mapView.overlays.clear()
                addUserMarker(GeoPoint(lat, lon))
                addInstitutionMarkers(institutions)

                if (viewModel.routePolyline != null) {
                    mapView.overlays.add(viewModel.routePolyline)
                }
            }
        }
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
        mapView.overlays.clear()
        viewModel.routePolyline = null
        mapView.onDetach()
        super.onDestroyView()
    }
}