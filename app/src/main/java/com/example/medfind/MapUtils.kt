package com.example.medfind

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

object MapUtils {

    fun createUserMarker(context: Context, mapView: MapView, point: GeoPoint): Marker {
        val marker = Marker(mapView)
        marker.position = point
        marker.title = "Tvoja lokacija"
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.setInfoWindowAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)

        val size = 50
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            color = Color.BLUE
            isAntiAlias = true
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        marker.icon = BitmapDrawable(context.resources, bitmap)

        return marker
    }

    fun createInstitutionMarker(
        context: Context,
        mapView: MapView,
        institution: Element,
        userLocation: GeoPoint?,
        onNavigateClick: (GeoPoint) -> Unit
    ): Marker? {
        val instLat = institution.lat ?: institution.center?.lat ?: return null
        val instLon = institution.lon ?: institution.center?.lon ?: return null

        val marker = Marker(mapView)
        marker.position = GeoPoint(instLat, instLon)
        marker.title = institution.tags?.name ?: "Zdravstvena ustanova"
        marker.snippet = institution.tags?.amenity
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)

        // Izračunaj razdaljo če imamo user location
        userLocation?.let { userLoc ->
            val distance = GeoUtils.calculateDistance(userLoc, marker.position)
            marker.subDescription = String.format("%.1f km stran", distance / 1000)
        }

        // Različne ikone za različne tipe
        when (institution.tags?.amenity) {
            "hospital" -> {
                marker.icon = context.resources.getDrawable(R.drawable.ic_hospital, null)
            }
            "pharmacy" -> {
                marker.icon = context.resources.getDrawable(R.drawable.ic_pharmacy, null)
            }
            else -> {
                marker.icon = context.resources.getDrawable(android.R.drawable.ic_menu_mylocation, null)
            }
        }

        // Nastavi custom InfoWindow
        marker.infoWindow = CustomInfoWindow(mapView, context, onNavigateClick)

        return marker
    }
}