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
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.lib.Institution
import com.example.medfind.databinding.FragmentHomeBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.util.concurrent.TimeUnit

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var locationManager: LocationManager
    private lateinit var cacheManager: InstitutionCacheManager
    private val radiusMeters = 3000.0
    private val MIN_DISTANCE_CHANGE = 50.0
    private val viewModel: HomeViewModel by viewModels()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val healthRepo = HealthInstitutionsRepository(client)
    private val routingRepo = RoutingRepository(client)

    private var pendingInstitution: Institution? = null
    private var loadingJob: Job? = null // Sledenje trenutnemu API klicu
    private var isLoadingInstitutions = false // Flag za preprečitev prekrivanja klicev

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val newLocation = GeoPoint(location.latitude, location.longitude)

            Log.d("HomeFragment", "Location changed: ${location.latitude}, ${location.longitude}")

            if (viewModel.userLocation == null ||
                GeoUtils.calculateDistance(viewModel.userLocation!!, newLocation) > MIN_DISTANCE_CHANGE
            ) {
                val wasNull = viewModel.userLocation == null
                viewModel.userLocation = newLocation

                binding.mapView.controller.animateTo(newLocation, 18.0, 1000L)
                viewModel.zoomLevel = 18.0

                binding.mapView.post {
                    updateUserMarker(newLocation)
                }

                if (wasNull && pendingInstitution != null) {
                    drawRouteTo(pendingInstitution!!)
                    pendingInstitution = null
                }

                // Prekliči prejšnji API klic če še teče
                loadingJob?.cancel()

                loadingJob = lifecycleScope.launch {
                    kotlinx.coroutines.delay(500) // Počakaj 500ms
                    loadHealthInstitutions(location.latitude, location.longitude, radiusMeters)
                }
            }
        }

        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {
            Log.d("HomeFragment", "Location provider enabled: $provider")
        }
        override fun onProviderDisabled(provider: String) {
            Log.w("HomeFragment", "Location provider disabled: $provider")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cacheManager = InstitutionCacheManager(requireContext())

        Configuration.getInstance().load(
            requireContext(),
            androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext())
        )
        binding.mapView.setTileSource(TileSourceFactory.MAPNIK)
        binding.mapView.setMultiTouchControls(true)

        locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager

        binding.sosFab.setOnClickListener {
            handleSOSClick()
        }

        val shouldNavigate = arguments?.getBoolean("navigateToInstitution", false) ?: false
        val institution = arguments?.getSerializable("institution", Institution::class.java)

        if (shouldNavigate && institution != null) {
            arguments?.clear()

            binding.mapView.post {
                handleInstitutionNavigation(institution)
            }
        } else if (viewModel.userLocation != null) {
            binding.mapView.controller.setZoom(viewModel.zoomLevel)
            binding.mapView.controller.setCenter(viewModel.userLocation)

            binding.mapView.post {
                restoreMapState()
            }
        } else {
            binding.mapView.controller.setZoom(7.0)
            binding.mapView.controller.setCenter(GeoPoint(46.1512, 14.9955))
            binding.mapView.invalidate()
        }

        startLocationUpdates()
    }

    private fun restoreMapState() {
        binding.mapView.overlays.clear()

        viewModel.userLocation?.let { addUserMarker(it) }

        viewModel.institutions?.let { institutions ->
            addInstitutionMarkersFromCache(institutions)
        }

        viewModel.routePolyline?.let { polyline ->
            binding.mapView.overlays.add(polyline)
        }

        binding.mapView.invalidate()
    }

    private fun handleInstitutionNavigation(institution: Institution) {
        val institutionLocation = GeoPoint(institution.latitude, institution.longitude)
        binding.mapView.controller.setZoom(17.0)
        binding.mapView.controller.setCenter(institutionLocation)

        binding.mapView.overlays.clear()

        val marker = Marker(binding.mapView)
        marker.position = institutionLocation
        marker.title = institution.name
        marker.snippet = institution.address
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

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

        binding.mapView.overlays.add(marker)

        if (viewModel.userLocation != null) {
            addUserMarker(viewModel.userLocation!!)
            drawRouteTo(institution)
        } else {
            pendingInstitution = institution
            Toast.makeText(requireContext(), "Waiting for location...", Toast.LENGTH_SHORT).show()
        }

        binding.mapView.invalidate()
        Toast.makeText(requireContext(), "Navigation to ${institution.name}", Toast.LENGTH_SHORT).show()
    }

    private fun drawRouteTo(institution: Institution) {
        viewModel.userLocation?.let { userLoc ->
            val institutionLocation = GeoPoint(institution.latitude, institution.longitude)

            lifecycleScope.launch {
                try {
                    val route = withContext(Dispatchers.IO) {
                        routingRepo.fetchRoute(userLoc, institutionLocation)
                    }

                    if (!isAdded || _binding == null) return@launch

                    if (route != null && route.isNotEmpty()) {
                        viewModel.routePolyline?.let { binding.mapView.overlays.remove(it) }

                        val polyline = Polyline().apply {
                            outlinePaint.color = Color.RED
                            outlinePaint.strokeWidth = 8f
                        }

                        route.forEach { point -> polyline.addPoint(point) }

                        viewModel.routePolyline = polyline
                        viewModel.routePoints = route
                        binding.mapView.overlays.add(polyline)
                        binding.mapView.invalidate()

                        NotificationHelper.showNavigationNotification(
                            requireContext(), institution, userLoc.latitude, userLoc.longitude
                        )

                    } else {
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
                        binding.mapView.overlays.add(polyline)
                        binding.mapView.invalidate()

                        NotificationHelper.showNavigationNotification(
                            requireContext(), institution, userLoc.latitude, userLoc.longitude
                        )
                    }
                } catch (e: Exception) {
                    Log.e("HomeFragment", "Error loading route", e)
                    if (isAdded && _binding != null) {
                        Toast.makeText(requireContext(), "Error loading route", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun handleSOSClick() {
        val userLoc = viewModel.userLocation
        val institutions = viewModel.institutions

        if (userLoc == null) {
            Toast.makeText(requireContext(), "Waiting for location...", Toast.LENGTH_SHORT).show()
            return
        }

        if (institutions.isNullOrEmpty()) {
            Toast.makeText(requireContext(), "Loading institutions...", Toast.LENGTH_SHORT).show()
            return
        }

        val hospitals = institutions.filter { it.tags?.amenity == "hospital" }

        if (hospitals.isEmpty()) {
            Toast.makeText(requireContext(), "There are no hospitals nearby", Toast.LENGTH_SHORT).show()
            return
        }

        val nearest = hospitals.minByOrNull { hospital ->
            val hospLat = hospital.lat ?: hospital.center?.lat ?: return@minByOrNull Double.MAX_VALUE
            val hospLon = hospital.lon ?: hospital.center?.lon ?: return@minByOrNull Double.MAX_VALUE
            GeoUtils.calculateDistance(userLoc, GeoPoint(hospLat, hospLon))
        }

        if (nearest != null) {
            viewModel.nearestHospital = nearest
            val hospLat = nearest.lat ?: nearest.center?.lat!!
            val hospLon = nearest.lon ?: nearest.center?.lon!!
            val distance = GeoUtils.calculateDistance(userLoc, GeoPoint(hospLat, hospLon))

            Toast.makeText(
                requireContext(),
                "Nearest: ${nearest.tags?.name ?: "Hospital"} (${String.format("%.1f", distance / 1000)}km)",
                Toast.LENGTH_LONG
            ).show()

            drawRouteToHospital(userLoc, GeoPoint(hospLat, hospLon))
            binding.mapView.controller.animateTo(GeoPoint(hospLat, hospLon), 17.0, 1500L)
        }
    }

    private fun drawRouteToHospital(from: GeoPoint, to: GeoPoint) {
        lifecycleScope.launch {
            val route = withContext(Dispatchers.IO) {
                routingRepo.fetchRoute(from, to)
            }

            if (!isAdded || _binding == null) return@launch

            if (route != null) {
                viewModel.routePolyline?.let { binding.mapView.overlays.remove(it) }

                val polyline = Polyline().apply {
                    outlinePaint.color = Color.RED
                    outlinePaint.strokeWidth = 8f
                }

                route.forEach { point -> polyline.addPoint(point) }

                viewModel.routePolyline = polyline
                viewModel.routePoints = route
                viewModel.destinationPoint = to

                binding.mapView.overlays.add(polyline)
                binding.mapView.invalidate()

                viewModel.nearestHospital?.let { hospital ->
                    val institutionObj = elementToInstitution(hospital)
                    NotificationHelper.showNavigationNotification(
                        requireContext(),
                        institutionObj,
                        from.latitude,
                        from.longitude,
                        isSOS = true
                    )
                }
            } else {
                drawDirectLine(from, to)

                viewModel.nearestHospital?.let { hospital ->
                    val institutionObj = elementToInstitution(hospital)
                    NotificationHelper.showNavigationNotification(
                        requireContext(),
                        institutionObj,
                        from.latitude,
                        from.longitude,
                        isSOS = true
                    )
                }
            }
        }
    }

    private fun drawDirectLine(from: GeoPoint, to: GeoPoint) {
        viewModel.routePolyline?.let { binding.mapView.overlays.remove(it) }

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

        binding.mapView.overlays.add(polyline)
        binding.mapView.invalidate()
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
    }

    private fun stopLocationUpdates() {
        locationManager.removeUpdates(locationListener)
    }

    private fun addUserMarker(point: GeoPoint) {
        // Odstrani samo user marker, ne vseh markerjev
        binding.mapView.overlays.removeAll {
            it is Marker && it.title == context?.getString(R.string.my_location)
        }

        val marker = MapUtils.createUserMarker(requireContext(), binding.mapView, point)
        marker.title = context?.getString(R.string.my_location)

        marker.setOnMarkerClickListener { clickedMarker, _ ->
            clickedMarker.showInfoWindow()

            val infoWindowView = clickedMarker.infoWindow?.view
            infoWindowView?.post {
                infoWindowView.background = ContextCompat.getDrawable(
                    requireContext(),
                    R.drawable.custom_bubble_background
                )
                infoWindowView.setPadding(32, 20, 32, 20)
            }
            true
        }

        // Dodaj na začetek, da je pod ostalimi markerji
        binding.mapView.overlays.add(0, marker)
        binding.mapView.invalidate()
    }

    private fun updateUserMarker(point: GeoPoint) {
        binding.mapView.overlays.removeAll {
            it is Marker && it.title == context?.getString(R.string.my_location)
        }

        addUserMarker(point)
        if (viewModel.institutions != null) {
            val hasInstitutionMarkers = binding.mapView.overlays.any {
                it is Marker && it.title != context?.getString(R.string.my_location)
            }

            if (!hasInstitutionMarkers) {
                Log.w("HomeFragment", "Institution markers missing, re-adding from cache")
                addInstitutionMarkersFromCache(viewModel.institutions!!)
            }
        }

        // Obdrži route če obstaja
        if (viewModel.routePolyline != null && !binding.mapView.overlays.contains(viewModel.routePolyline)) {
            binding.mapView.overlays.add(viewModel.routePolyline)
        }

        binding.mapView.invalidate()
    }

    private fun addInstitutionMarkers(institutions: List<Element>) {
        Log.d("HomeFragment", "Adding ${institutions.size} institution markers")

        var addedCount = 0
        institutions.forEach { inst ->
            val marker = MapUtils.createInstitutionMarker(
                requireContext(),
                binding.mapView,
                inst,
                viewModel.userLocation,
                onNavigateClick = { position ->
                    viewModel.userLocation?.let { userLoc ->
                        val institution = elementToInstitution(inst)
                        NotificationHelper.showNavigationNotification(
                            requireContext(),
                            institution,
                            userLoc.latitude,
                            userLoc.longitude,
                            isSOS = false
                        )

                        drawRouteToHospital(userLoc, position)
                        binding.mapView.controller.animateTo(position, 18.0, 1500L)
                    }
                },
                onInfoClick = { element ->
                    val institution = elementToInstitution(element)
                    openInstituteFragment(institution)
                }
            )

            marker?.let {
                binding.mapView.overlays.add(it)
                addedCount++
            }
        }

        Log.d("HomeFragment", "Successfully added $addedCount markers")
        binding.mapView.invalidate()
    }

    private fun addInstitutionMarkersFromCache(institutions: List<Element>) {
        addInstitutionMarkers(institutions)
    }

    private fun elementToInstitution(element: Element): Institution {
        val tags = element.tags
        val instLat = element.lat ?: element.center?.lat ?: 0.0
        val instLon = element.lon ?: element.center?.lon ?: 0.0

        val address = buildAddress(tags)

        val phones = mutableListOf<String>()
        tags?.phone?.let { phones.add(it) }
        tags?.contactPhone?.let { if (!phones.contains(it)) phones.add(it) }

        val institutionId = "${element.id}_${tags?.name?.hashCode() ?: 0}"

        return Institution(
            id = institutionId,
            name = tags?.name ?: "Neznana ustanova",
            address = address,
            latitude = instLat,
            longitude = instLon,
            amenity = tags?.amenity,
            phones = phones,
            email = tags?.contactEmail ?: tags?.email,
            website = tags?.contactWebsite ?: tags?.website,
            openingHours = tags?.opening_hours,
            emergency = tags?.emergency,
            healthcare = tags?.healthcare,
            speciality = tags?.speciality,
            contacts = tags?.amenity
        )
    }

    private fun buildAddress(tags: Tags?): String {
        if (tags == null) return getString(R.string.address_not_available)

        val parts = mutableListOf<String>()

        tags.street?.let { street ->
            val address = if (tags.houseNumber != null) "$street ${tags.houseNumber}" else street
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
            tags.name ?: getString(R.string.address_not_available)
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
        findNavController().navigate(R.id.action_homeFragment_to_instituteFragment, bundle)
    }

    private fun loadHealthInstitutions(lat: Double, lon: Double, radius: Double) {
        // Preveri če že poteka nalaganje
        if (isLoadingInstitutions) {
            Log.d("HomeFragment", "Already loading institutions, skipping...")
            return
        }

        Log.d("HomeFragment", "Loading institutions for location: $lat, $lon")

        // Preveri cache
        val shouldUseCache = cacheManager.isCacheValid(lat, lon)

        if (shouldUseCache) {
            val cachedInstitutions = cacheManager.loadFromCache()
            if (cachedInstitutions != null && cachedInstitutions.isNotEmpty()) {
                Log.d("HomeFragment", "Using cache with ${cachedInstitutions.size} institutions")
                val elements = institutionsToElements(cachedInstitutions)
                viewModel.institutions = elements

                binding.mapView.post {
                    val userMarker = binding.mapView.overlays.find {
                        it is Marker && it.title == context?.getString(R.string.my_location)
                    }

                    // Odstrani samo institution markerje
                    binding.mapView.overlays.removeAll {
                        it is Marker && it.title != context?.getString(R.string.my_location)
                    }

                    addInstitutionMarkersFromCache(elements)

                    if (viewModel.routePolyline != null && !binding.mapView.overlays.contains(viewModel.routePolyline)) {
                        binding.mapView.overlays.add(viewModel.routePolyline)
                    }
                }
                return
            }
        }

        isLoadingInstitutions = true

        lifecycleScope.launch {
            try {
                Log.d("HomeFragment", "Fetching institutions from API...")
                val elements = withContext(Dispatchers.IO) {
                    healthRepo.fetchInstitutionsNearby(lat, lon, radius)
                }

                if (!isAdded || _binding == null) {
                    isLoadingInstitutions = false
                    return@launch
                }

                Log.d("HomeFragment", "Received ${elements.size} institutions from API")
                viewModel.institutions = elements

                val institutionsList = elements.map { elementToInstitution(it) }
                cacheManager.saveToCache(lat, lon, institutionsList)

                binding.mapView.post {
                    // Ohrani user marker in route
                    val userMarker = binding.mapView.overlays.find {
                        it is Marker && it.title == context?.getString(R.string.my_location)
                    }
                    val currentRoute = viewModel.routePolyline

                    binding.mapView.overlays.removeAll {
                        it is Marker && it.title != context?.getString(R.string.my_location)
                    }

                    if (userMarker == null && viewModel.userLocation != null) {
                        addUserMarker(viewModel.userLocation!!)
                    }

                    addInstitutionMarkers(elements)

                    if (currentRoute != null && !binding.mapView.overlays.contains(currentRoute)) {
                        binding.mapView.overlays.add(currentRoute)
                    }

                    binding.mapView.invalidate()
                }
            } catch (e: Exception) {
                Log.e("HomeFragment", "Error loading institutions", e)
                if (isAdded && _binding != null) {
                    Toast.makeText(requireContext(), "Error loading institutions", Toast.LENGTH_SHORT).show()
                }
            } finally {
                isLoadingInstitutions = false
            }
        }
    }

    private fun institutionsToElements(institutions: List<Institution>): List<Element> {
        return institutions.map { inst ->
            Element(
                id = inst.id.hashCode().toLong(),
                lat = inst.latitude,
                lon = inst.longitude,
                center = null,
                tags = Tags(
                    name = inst.name,
                    amenity = inst.amenity,
                    street = null,
                    houseNumber = null,
                    city = null,
                    postcode = null,
                    phone = inst.getPrimaryPhone(),
                    email = inst.email,
                    website = inst.website,
                    contactPhone = null,
                    contactEmail = null,
                    contactWebsite = null,
                    opening_hours = inst.openingHours,
                    emergency = inst.emergency,
                    healthcare = inst.healthcare,
                    speciality = inst.speciality
                )
            )
        }
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
        if (viewModel.userLocation != null) {
            startLocationUpdates()
        }
    }

    override fun onPause() {
        stopLocationUpdates()
        loadingJob?.cancel() // Prekliči API klic ko se fragment pausira
        binding.mapView.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        stopLocationUpdates()
        loadingJob?.cancel()
        binding.mapView.overlays.clear()
        viewModel.routePolyline = null
        binding.mapView.onDetach()
        _binding = null
        super.onDestroyView()
    }
}