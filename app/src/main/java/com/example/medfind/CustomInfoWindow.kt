package com.example.medfind

import android.content.Context
import android.view.View
import com.example.medfind.databinding.CustomMarkerInfoBinding
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.infowindow.InfoWindow

class CustomInfoWindow(
    mapView: MapView,
    private val context: Context,
    private val onNavigateClick: (GeoPoint) -> Unit,
    private val onInfoClick: (Element) -> Unit
) : InfoWindow(R.layout.custom_marker_info, mapView) {

    private lateinit var binding: CustomMarkerInfoBinding
    private var currentElement: Element? = null

    override fun onOpen(item: Any?) {
        val marker = item as? Marker ?: return

        // Init binding
        binding = CustomMarkerInfoBinding.bind(mView)

        binding.infoTitle.text = marker.title ?: "Neznana ustanova"

        val amenity = marker.snippet ?: ""
        when (amenity) {
            "hospital" -> {
                binding.infoIcon.setImageResource(R.drawable.ic_hospital)
                binding.infoType.text = "BOLNIŠNICA"
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.holo_red_light)
                )
            }

            "pharmacy" -> {
                binding.infoIcon.setImageResource(R.drawable.ic_pharmacy)
                binding.infoType.text = "LEKARNA"
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.holo_green_light)
                )
            }

            "clinic" -> {
                binding.infoIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                binding.infoType.text = "AMBULANTA"
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.holo_blue_light)
                )
            }

            else -> {
                binding.infoIcon.setImageResource(android.R.drawable.ic_menu_mylocation)
                binding.infoType.text = "ZDRAVSTVENA USTANOVA"
                binding.infoIcon.setColorFilter(
                    context.getColor(android.R.color.darker_gray)
                )
            }
        }

        // Razdalja
        val subDescription = marker.subDescription
        if (subDescription != null) {
            binding.infoDistance.text = subDescription
            binding.infoDistance.visibility = View.VISIBLE
        } else {
            binding.infoDistance.visibility = View.GONE
        }

        // Element iz markerja
        currentElement = marker.relatedObject as? Element

        binding.btnNavigate.setOnClickListener {
            onNavigateClick(marker.position)
            close()
        }

        binding.btnInfo.setOnClickListener {
            currentElement?.let(onInfoClick)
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
