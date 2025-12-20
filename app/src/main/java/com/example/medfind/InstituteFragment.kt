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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Preberi argumente
        institution = arguments?.getSerializable("institution") as? Institution

        val userLat = arguments?.getDouble("userLat", -1.0) ?: -1.0
        val userLon = arguments?.getDouble("userLon", -1.0) ?: -1.0

        if (userLat != -1.0 && userLon != -1.0) {
            userLocation = GeoPoint(userLat, userLon)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInstituteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        institution?.let { inst ->
            setupUI(inst)
            setupClickListeners(inst)
        } ?: run {
            Toast.makeText(requireContext(), "Napaka pri nalaganju podatkov", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp()
        }
    }

    private fun setupUI(inst: Institution) {
        binding.apply {
            // Ime in tip
            tvName.text = inst.name
            chipType.text = inst.getTypeLabel().uppercase()

            // Ikona glede na tip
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

            // Naslov
            tvAddress.text = inst.address

            // Razdalja (če imamo lokacijo uporabnika)
            userLocation?.let { userLoc ->
                val instLoc = GeoPoint(inst.latitude, inst.longitude)
                val distance = GeoUtils.calculateDistance(userLoc, instLoc)
                tvDistance.text = String.format("%.1f km stran", distance / 1000)
                tvDistance.visibility = View.VISIBLE
            } ?: run {
                tvDistance.visibility = View.GONE
            }

            // Telefon
            val phone = inst.getPrimaryPhone()
            if (phone != null) {
                tvPhone.text = phone
                phoneContainer.visibility = View.VISIBLE
            } else {
                phoneContainer.visibility = View.GONE
            }

            // Email
            if (inst.email != null) {
                tvEmail.text = inst.email
                emailContainer.visibility = View.VISIBLE
            } else {
                emailContainer.visibility = View.GONE
            }

            // Website
            if (inst.website != null) {
                tvWebsite.text = inst.website
                websiteContainer.visibility = View.VISIBLE
            } else {
                websiteContainer.visibility = View.GONE
            }

            // Delovni čas
            if (inst.openingHours != null) {
                tvOpeningHours.text = inst.openingHours
                hoursContainer.visibility = View.VISIBLE
            } else {
                hoursContainer.visibility = View.GONE
            }

            // Urgenca
            if (inst.hasEmergency()) {
                chipEmergency.visibility = View.VISIBLE
            } else {
                chipEmergency.visibility = View.GONE
            }

            // Specializacija
            if (inst.speciality != null) {
                tvSpeciality.text = "Specializacija: ${inst.speciality}"
                tvSpeciality.visibility = View.VISIBLE
            } else {
                tvSpeciality.visibility = View.GONE
            }

            // Healthcare
            if (inst.healthcare != null) {
                tvHealthcare.text = "Tip oskrbe: ${inst.healthcare}"
                tvHealthcare.visibility = View.VISIBLE
            } else {
                tvHealthcare.visibility = View.GONE
            }

            // Kontakt card - skrij če ni nobenih kontaktov
            if (phone == null && inst.email == null && inst.website == null && inst.openingHours == null) {
                contactCard.visibility = View.GONE
            }

            // Če ni nobenih dodatnih info, skrij cel card
            if (!inst.hasEmergency() && inst.speciality == null && inst.healthcare == null) {
                infoCard.visibility = View.GONE
            }

        }
    }

    private fun setupClickListeners(inst: Institution) {
        binding.apply {
            // Gumb nazaj - uporabi Navigation Controller
            btnBack.setOnClickListener {
                findNavController().navigateUp()
            }

            // Gumb za klic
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
                        "Telefonska številka ni na voljo",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            // Gumb za navigacijo
            btnNavigate.setOnClickListener {
                // Pripravi bundle z institucijo za HomeFragment
                val bundle = Bundle().apply {
                    putSerializable("institution", inst)
                    putBoolean("navigateToInstitution", true)
                }

                // Navigiraj na HomeFragment
                findNavController().navigate(R.id.homeFragment, bundle)
            }

            // Klik na telefon container
            phoneContainer.setOnClickListener {
                btnCall.performClick()
            }

        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}