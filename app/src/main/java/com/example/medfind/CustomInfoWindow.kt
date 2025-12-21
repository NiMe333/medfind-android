package com.example.medfind

import android.content.Context
import android.view.View
import com.example.medfind.databinding.CustomMarkerInfoBinding
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.infowindow.InfoWindow

// Odgovoren za custom InfoWindow
class CustomInfoWindow(
    mapView: MapView,
    private val context: Context,
    private val onNavigateClick: (GeoPoint) -> Unit,
    private val onInfoClick: (Element) -> Unit
) : InfoWindow(R.layout.custom_marker_info, mapView) {

    private lateinit var binding: CustomMarkerInfoBinding
    private var currentElement: Element? = null

    override fun onOpen(item: Any?) {
        if (item !is Marker) return // Če ni marker, exit


        binding = CustomMarkerInfoBinding.bind(mView) // Povežemo binding z layout

        binding.infoTitle.text = item.title ?: context.getString(R.string.unknown_facility)

        val amenity = item.snippet ?: "" // Dobimo tip ustanove

        when (amenity) {
            "hospital" -> {
                binding.infoIcon.setImageResource(R.drawable.ic_hospital)
                binding.infoType.text =
                    context.getString(R.string.type_hospital)
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.holo_red_light)
                )
            }

            "pharmacy" -> {
                binding.infoIcon.setImageResource(R.drawable.ic_pharmacy)
                binding.infoType.text =
                    context.getString(R.string.type_pharmacy)
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.holo_green_light)
                )
            }

            "clinic" -> {
                binding.infoIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                binding.infoType.text =
                    context.getString(R.string.type_clinic)
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.holo_blue_light)
                )
            }

            else -> {
                binding.infoIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                binding.infoType.text =
                    context.getString(R.string.type_healthcare)
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.darker_gray)
                )
            }
        }

        // Razdalja
        val subDescription = item.subDescription
        if (subDescription != null) {
            binding.infoDistance.text = subDescription
            binding.infoDistance.visibility = View.VISIBLE
        } else {
            binding.infoDistance.visibility = View.GONE
        }

        currentElement = item.relatedObject as? Element // Trenutni element

        binding.btnNavigate.setOnClickListener {
            onNavigateClick(item.position) // callback
            close()
        }

        binding.btnInfo.setOnClickListener {
            currentElement?.let(onInfoClick) // callback
            close()
        }

        binding.btnClose.setOnClickListener {
            close()
        }
    }

    override fun onClose() {
        currentElement = null
    }
}
