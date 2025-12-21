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
import kotlinx.coroutines.cancelChildren
import androidx.core.content.edit
class NearbyFragment : Fragment() {

    private var _binding: FragmentNearbyBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: InstitutionAdapter
    private lateinit var institutions: MutableList<Institution>
    private lateinit var repository: HealthInstitutionsRepository
    private lateinit var editedRepo: EditedInstitutionsRepository
    private lateinit var locationManager: LocationManager
    private lateinit var cacheManager: InstitutionCacheManager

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
        editedRepo = EditedInstitutionsRepository(requireContext())
        locationManager = requireContext().getSystemService(Context.LOCATION_SERVICE) as LocationManager
        cacheManager = InstitutionCacheManager(requireContext())

        adapter = InstitutionAdapter(
            institutions = institutions,
            userLocation = null,
            onClick = { institution ->
                openDetailFragment(institution)
            },
            onEdit = { institution ->
                openEditFragment(institution)
            },
            onDelete = { institution ->
                deleteInstitution(institution)
            }
        )

        binding.recyclerInstitutions.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerInstitutions.adapter = adapter

        // 🆕 NOVO: Observer za osvežitev
        AppEvents.refreshNearby.observe(viewLifecycleOwner) { shouldRefresh ->
            if (shouldRefresh == true) {
                Log.d("NearbyFragment", "🔄 Prejel event za osvežitev")

                currentUserLocation?.let { location ->
                    binding.progressBar.visibility = View.VISIBLE
                    loadInstitutions(location.latitude, location.longitude)
                } ?: run {
                    Log.d("NearbyFragment", "⚠️ Ni lokacije, fetcham na novo")
                    fetchNearbyInstitutions()
                }

                // Resetiraj vrednost
                AppEvents.refreshNearby.value = false
            }
        }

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

    // 🆕 NOVO: Odpri fragment za urejanje
    private fun openEditFragment(institution: Institution) {
        val bundle = Bundle().apply {
            putSerializable("institution", institution)
        }

        findNavController().navigate(
            R.id.action_nearbyFragment_to_editInstitutionFragment,
            bundle
        )
    }

    // 🆕 NOVO: Izbriši ustanovo
    private fun deleteInstitution(institution: Institution) {
        // Označi kot izbrisano
        editedRepo.markAsDeleted(institution.id)

        // Odstrani iz UI
        adapter.removeItem(institution)

        Toast.makeText(
            requireContext(),
            getString(R.string.institution_deleted),
            Toast.LENGTH_SHORT
        ).show()

        // Posodobi cache
        updateCache()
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
                        if (!isAdded || _binding == null) return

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
        val radius = 2000.0
        currentUserLocation = GeoPoint(lat, lon)

        if (cacheManager.isCacheValid(lat, lon)) {
            val cachedInstitutions = cacheManager.loadFromCache()
            if (cachedInstitutions != null) {
                // 🆕 NOVO: Združi z urejenimi in izbrisanimi
                val mergedInstitutions = editedRepo.mergeWithEdits(cachedInstitutions)
                displayInstitutions(mergedInstitutions)
                return
            }
        }

        lifecycleScope.launch {
            try {
                val elements = withContext(Dispatchers.IO) {
                    repository.fetchInstitutionsNearby(lat, lon, radius)
                }

                if (!isAdded || _binding == null) {
                    return@launch
                }

                val institutionsList = mutableListOf<Institution>()
                elements.forEach { element ->
                    val institution = elementToInstitution(element)
                    institutionsList.add(institution)
                }

                // 🆕 NOVO: Združi z urejenimi in izbrisanimi
                val mergedInstitutions = editedRepo.mergeWithEdits(institutionsList)

                cacheManager.saveToCache(lat, lon, mergedInstitutions)
                displayInstitutions(mergedInstitutions)

            } catch (e: Exception) {
                Log.e("NearbyFragment", "Napaka pri pridobivanju ustanov", e)

                if (!isAdded || _binding == null) return@launch

                binding.progressBar.visibility = View.GONE
                Toast.makeText(
                    requireContext(),
                    "Napaka pri nalaganju podatkov",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun displayInstitutions(institutionsList: List<Institution>) {
        if (!isAdded || _binding == null) return

        institutions.clear()
        institutions.addAll(institutionsList)

        institutions.sortWith(compareBy<Institution> { institution ->
            when {
                institution.isHospital() -> 0
                institution.isPharmacy() -> 1
                institution.isClinic() -> 2
                else -> 3
            }
        }.thenBy { institution ->
            currentUserLocation?.let { userLoc ->
                val instLoc = GeoPoint(institution.latitude, institution.longitude)
                GeoUtils.calculateDistance(userLoc, instLoc)
            } ?: Double.MAX_VALUE
        })

        adapter = InstitutionAdapter(
            institutions = institutions,
            userLocation = currentUserLocation,
            onClick = { institution ->
                openDetailFragment(institution)
            },
            onEdit = { institution ->
                openEditFragment(institution)
            },
            onDelete = { institution ->
                deleteInstitution(institution)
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

        // 🆕 NOVO: Generiraj unikaten ID
        val institutionId = "${element.id}_${tags?.name?.hashCode() ?: 0}"

        return Institution(
            id = institutionId,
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

    // 🆕 NOVO: Posodobi cache z trenutnimi podatki
    private fun updateCache() {
        currentUserLocation?.let { location ->
            cacheManager.saveToCache(
                location.latitude,
                location.longitude,
                institutions
            )
        }
    }

    override fun onResume() {
        super.onResume()

        // Samo običajna osvežitev
        currentUserLocation?.let { location ->
            val cachedInstitutions = cacheManager.loadFromCache()
            if (cachedInstitutions != null) {
                val mergedInstitutions = editedRepo.mergeWithEdits(cachedInstitutions)
                displayInstitutions(mergedInstitutions)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        lifecycleScope.coroutineContext.cancelChildren()
        _binding = null
    }
}