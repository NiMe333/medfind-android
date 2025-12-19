package com.example.medfind

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.lib.Institution
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

class HomeFragment : Fragment() {

    private lateinit var mapView: MapView
    private lateinit var locationOverlay: MyLocationNewOverlay

    private val LOCATION_PERMISSION_REQUEST = 1001

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View? {
        val view = inflater.inflate(R.layout.fragment_home, container, false)
        mapView = view.findViewById(R.id.map)

        // Konfiguracija zemljevida
        mapView.setTileSource(TileSourceFactory.MAPNIK)
        mapView.setMultiTouchControls(true)
        mapView.controller.setZoom(12.0)
        mapView.controller.setCenter(GeoPoint(46.0569, 14.5058)) // center na Ljubljano

        setupLocationOverlay()
        displayHospitals()

        return view
    }

    private fun setupLocationOverlay() {
        val context = requireContext()
        locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), mapView)

        // Preveri dovoljenja
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationOverlay.enableMyLocation()
        } else {
            ActivityCompat.requestPermissions(requireActivity(),
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST)
        }

        mapView.overlays.add(locationOverlay)
    }

    private fun displayHospitals() {
        val hospitals: List<Institution> = listOf(
            Institution(
                name = "General Hospital",
                address = "Main Street 1",
                latitude = 46.05,
                longitude = 14.51,
                contacts = "Reception"
            ),
            Institution(
                name = "City Clinic",
                address = "Health Ave 12",
                latitude = 46.06,
                longitude = 14.52,
                contacts = "Info desk"
            )
        )

        hospitals.forEach { hospital ->
            val marker = Marker(mapView)
            marker.position = GeoPoint(hospital.latitude, hospital.longitude)
            marker.title = hospital.name
            marker.subDescription = hospital.address
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            mapView.overlays.add(marker)
        }
    }


    // --- Lifecycle metode MapView ---
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { mapView.onPause(); super.onPause() }
    override fun onDestroyView() { mapView.onDetach(); super.onDestroyView() }
}
