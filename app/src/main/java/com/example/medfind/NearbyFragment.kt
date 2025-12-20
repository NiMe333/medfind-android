package com.example.medfind

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.medfind.databinding.FragmentNearbyBinding
import com.example.lib.Institution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.osmdroid.util.GeoPoint
import androidx.navigation.fragment.findNavController


class NearbyFragment : Fragment() {

    private var _binding: FragmentNearbyBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: InstitutionAdapter
    private lateinit var institutions: MutableList<Institution>
    private lateinit var repository: HealthInstitutionsRepository
    private lateinit var locationManager: LocationManager

    private var currentUserLocation: GeoPoint? = null

    private val LOCATION_PERMISSION_REQUEST_CODE = 1001

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNearbyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        institutions = mutableListOf()
        repository = HealthInstitutionsRepository(OkHttpClient())
        locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager

        adapter = InstitutionAdapter(
            institutions = institutions,
            userLocation = null,
            onClick = { institution ->
                openDetailFragment(institution)
            }
        )

        binding.recyclerInstitutions.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerInstitutions.adapter = adapter

        binding.progressBar.visibility = View.VISIBLE

        checkLocationPermissionAndFetch()
    }

    private fun openDetailFragment(institution: Institution) {
        val bundle = Bundle().apply {
            putSerializable("institution", institution)
            currentUserLocation?.let {
                putDouble("userLat", it.latitude)
                putDouble("userLon", it.longitude)
            }
        }

        findNavController().navigate(
            R.id.action_nearbyFragment_to_instituteFragment,
            bundle
        )
    }

    private fun checkLocationPermissionAndFetch() {
        if (ActivityCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE
            )
        } else {
            fetchNearbyInstitutions()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                fetchNearbyInstitutions()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Dovoljenje za lokacijo je potrebno",
                    Toast.LENGTH_LONG
                ).show()
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun fetchNearbyInstitutions() {
        if (ActivityCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

        if (lastKnownLocation != null) {
            loadInstitutions(lastKnownLocation.latitude, lastKnownLocation.longitude)
        } else {
            locationManager.requestSingleUpdate(
                LocationManager.GPS_PROVIDER,
                object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        loadInstitutions(location.latitude, location.longitude)
                    }

                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {
                        binding.progressBar.visibility = View.GONE
                        Toast.makeText(
                            requireContext(),
                            "GPS je onemogočen",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                null
            )
        }
    }

    private fun loadInstitutions(lat: Double, lon: Double) {
        val radius = 5000.0
        currentUserLocation = GeoPoint(lat, lon)

        lifecycleScope.launch {
            try {
                val elements = withContext(Dispatchers.IO) {
                    repository.fetchInstitutionsNearby(lat, lon, radius)
                }

                institutions.clear()
                elements.forEach { element ->
                    val institution = elementToInstitution(element)
                    institutions.add(institution)
                }

                // Sortiraj institucije: najprej bolnišnice, nato lekarne, nato ostalo
                institutions.sortWith(compareBy<Institution> { institution ->
                    when {
                        institution.isHospital() -> 0  // Bolnišnice najprej
                        institution.isPharmacy() -> 1  // Lekarne druge
                        institution.isClinic() -> 2    // Klinike/ambulante tretje
                        else -> 3                      // Ostalo nazadnje
                    }
                }.thenBy { institution ->
                    // Znotraj vsake kategorije sortiraj po razdalji
                    currentUserLocation?.let { userLoc ->
                        val instLoc = GeoPoint(institution.latitude, institution.longitude)
                        GeoUtils.calculateDistance(userLoc, instLoc)
                    } ?: Double.MAX_VALUE
                })

                // Posodobi adapter z lokacijo
                adapter = InstitutionAdapter(
                    institutions = institutions,
                    userLocation = currentUserLocation,
                    onClick = { institution ->
                        openDetailFragment(institution)
                    }
                )
                binding.recyclerInstitutions.adapter = adapter

                binding.progressBar.visibility = View.GONE

                if (institutions.isEmpty()) {
                    Toast.makeText(
                        requireContext(),
                        "Ni najdenih ustanov v bližini",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Log.d("NearbyFragment", "Prikazanih ${institutions.size} ustanov")
                }

            } catch (e: Exception) {
                Log.e("NearbyFragment", "Napaka pri pridobivanju ustanov", e)
                binding.progressBar.visibility = View.GONE
                Toast.makeText(
                    requireContext(),
                    "Napaka pri nalaganju podatkov",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}