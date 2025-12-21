package com.example.medfind

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.core.content.ContextCompat
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable

// Ustvari in konfigurira markerje na zemljevidu
object MapUtils {

    private fun createBlueCircleIcon(context: Context): BitmapDrawable {
        val size = 48
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)

        val paint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }

        paint.color = 0xFF2196F3.toInt()
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)

        paint.color = 0xFF64B5F6.toInt()
        canvas.drawCircle(size / 2f, size / 2f, size / 2.8f, paint)

        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawCircle(size / 2f, size / 2f, size / 6f, paint)

        return bitmap.toDrawable(context.resources)
    }

    fun createUserMarker(context: Context, mapView: MapView, position: GeoPoint): Marker {
        return Marker(mapView).apply {
            this.position = position
            title = context.getString(R.string.my_location)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = createBlueCircleIcon(context)
        }
    }

    fun createInstitutionMarker(
        context: Context,
        mapView: MapView,
        element: Element,
        userLocation: GeoPoint?,
        onNavigateClick: (GeoPoint) -> Unit,
        onInfoClick: (Element) -> Unit
    ): Marker? {
        val lat = element.lat ?: element.center?.lat ?: return null
        val lon = element.lon ?: element.center?.lon ?: return null
        val position = GeoPoint(lat, lon)

        val marker = Marker(mapView).apply {
            this.position = position
            title = element.tags?.name ?: "Ustanova"
            snippet = element.tags?.amenity ?: ""

            if (userLocation != null) {
                val distance = GeoUtils.calculateDistance(userLocation, position)
                val distanceText = String.format("%.1f km", distance / 1000)
                subDescription = distanceText
            }

            relatedObject = element

            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)

            icon = when (element.tags?.amenity) {
                "hospital" -> ContextCompat.getDrawable(context, R.drawable.ic_hospital)?.apply {
                    setTint(ContextCompat.getColor(context, android.R.color.holo_red_dark))
                }
                "pharmacy" -> ContextCompat.getDrawable(context, R.drawable.ic_pharmacy)?.apply {
                    setTint(ContextCompat.getColor(context, android.R.color.holo_green_dark))
                }
                "clinic", "doctors" -> ContextCompat.getDrawable(context, R.drawable.ic_ylocation)?.apply {
                    setTint(ContextCompat.getColor(context, android.R.color.black))
                }
                else -> ContextCompat.getDrawable(context, R.drawable.ic_ylocation)?.apply {
                    setTint(ContextCompat.getColor(context, android.R.color.black))
                }
            }

            setOnMarkerClickListener { clickedMarker, _ ->
                mapView.controller.animateTo(
                    clickedMarker.position,
                    18.0,
                    600L
                )

                clickedMarker.showInfoWindow()
                true
            }
        }

        marker.infoWindow = CustomInfoWindow(
            mapView = mapView,
            context = context,
            onNavigateClick = onNavigateClick,
            onInfoClick = onInfoClick
        )

        return marker
    }
}