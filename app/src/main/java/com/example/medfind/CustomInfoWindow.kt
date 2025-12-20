package com.example.medfind

import android.content.Context
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.infowindow.InfoWindow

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