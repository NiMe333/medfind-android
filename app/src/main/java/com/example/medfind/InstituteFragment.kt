package com.example.medfind

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.lib.Institution
import com.example.medfind.databinding.FragmentInstituteBinding
import org.osmdroid.util.GeoPoint
import androidx.core.net.toUri

class InstituteFragment : Fragment() {

    private var _binding: FragmentInstituteBinding? = null
    private val binding get() = _binding!!

    private var institution: Institution? = null
    private var userLocation: GeoPoint? = null

    // Pridobi podatke iz argumentov
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        institution = arguments?.getSerializable("institution", Institution::class.java)

        val userLat = arguments?.getDouble("userLat", -1.0) ?: -1.0
        val userLon = arguments?.getDouble("userLon", -1.0) ?: -1.0

        if (userLat != -1.0 && userLon != -1.0) {
            userLocation = GeoPoint(userLat, userLon)
        }
    }

    // Layout fragment-a
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInstituteBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Nastavi UI in click listenerje
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        institution?.let { inst ->
            setupUI(inst)
            setupClickListeners(inst)
        } ?: run {
            Toast.makeText(requireContext(), "Error loading data", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
        }
    }

    // Prikaže podatke o instituciji
    private fun setupUI(inst: Institution) {
        binding.apply {
            tvName.text = inst.name
            chipType.text = inst.getTypeLabel().uppercase()
            when {
                inst.isHospital() -> {
                    ivIcon.setImageResource(R.drawable.ic_hospital)
                    ivIcon.setColorFilter(
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark)
                    )
                }
                inst.isPharmacy() -> {
                    ivIcon.setImageResource(R.drawable.ic_pharmacy)
                    ivIcon.setColorFilter(
                        ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark)
                    )
                }
                inst.isClinic() -> {
                    ivIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                    ivIcon.setColorFilter(
                        ContextCompat.getColor(requireContext(), android.R.color.holo_blue_dark)
                    )
                }
                else -> {
                    ivIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                }
            }

            tvAddress.text = inst.address

            userLocation?.let { userLoc ->
                val instLoc = GeoPoint(inst.latitude, inst.longitude)
                val distance = GeoUtils.calculateDistance(userLoc, instLoc)
                tvDistance.text = String.format("%.1f km stran", distance / 1000)
                tvDistance.visibility = View.VISIBLE
            } ?: run {
                tvDistance.visibility = View.GONE
            }

            val phone = inst.getPrimaryPhone()
            if (phone != null) {
                tvPhone.text = phone
                phoneContainer.visibility = View.VISIBLE
            } else {
                phoneContainer.visibility = View.GONE
            }

            if (inst.email != null) {
                tvEmail.text = inst.email
                emailContainer.visibility = View.VISIBLE
            } else {
                emailContainer.visibility = View.GONE
            }

            if (inst.website != null) {
                tvWebsite.text = inst.website
                websiteContainer.visibility = View.VISIBLE
            } else {
                websiteContainer.visibility = View.GONE
            }

            if (inst.openingHours != null) {
                tvOpeningHours.text = inst.openingHours
                hoursContainer.visibility = View.VISIBLE
            } else {
                hoursContainer.visibility = View.GONE
            }

            if (inst.hasEmergency()) {
                chipEmergency.visibility = View.VISIBLE
            } else {
                chipEmergency.visibility = View.GONE
            }

            if (inst.speciality != null) {
                tvSpeciality.text = "Specializacija: ${inst.speciality}"
                tvSpeciality.visibility = View.VISIBLE
            } else {
                tvSpeciality.visibility = View.GONE
            }

            if (inst.healthcare != null) {
                tvHealthcare.text = "Tip oskrbe: ${inst.healthcare}"
                tvHealthcare.visibility = View.VISIBLE
            } else {
                tvHealthcare.visibility = View.GONE
            }

            if (phone == null && inst.email == null && inst.website == null && inst.openingHours == null) {
                contactCard.visibility = View.GONE
            }

            if (!inst.hasEmergency() && inst.speciality == null && inst.healthcare == null) {
                infoCard.visibility = View.GONE
            }

        }
    }

    private fun setupClickListeners(inst: Institution) {
        binding.apply {
            btnBack.setOnClickListener {
                findNavController().navigateUp()
            }

            btnCall.setOnClickListener {
                val phone = inst.getPrimaryPhone()
                if (phone != null) {
                    val intent = Intent(Intent.ACTION_DIAL).apply {
                        data = "tel:$phone".toUri()
                    }
                    startActivity(intent)
                } else {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.phone_not_available),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            btnNavigate.setOnClickListener {
                val bundle = Bundle().apply {
                    putSerializable("institution", inst)
                    putBoolean("navigateToInstitution", true)
                }

                findNavController().navigate(R.id.homeFragment, bundle)
            }

            phoneContainer.setOnClickListener {
                btnCall.performClick()
            }

        }
    }

    // Počisti binding, da prepreči memory leak.
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}