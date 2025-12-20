package com.example.medfind

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.content.ContextCompat
object MapUtils {

    fun createUserMarker(context: Context, mapView: MapView, point: GeoPoint): Marker {
        val marker = Marker(mapView)
        marker.position = point
        marker.title = "Tvoja lokacija"
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.setInfoWindowAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_TOP)

        val size = 45
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            color = Color.BLUE
            isAntiAlias = true
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
        marker.icon = bitmap.toDrawable(context.resources)

        return marker
    }

    @SuppressLint("DefaultLocale")
    fun createInstitutionMarker(
        context: Context,
        mapView: MapView,
        institution: Element,
        userLocation: GeoPoint?,
        onNavigateClick: (GeoPoint) -> Unit,
        onInfoClick: (Element) -> Unit
    ): Marker? {
        val instLat = institution.lat ?: institution.center?.lat ?: return null
        val instLon = institution.lon ?: institution.center?.lon ?: return null

        val marker = Marker(mapView)
        marker.position = GeoPoint(instLat, instLon)
        marker.title = institution.tags?.name ?: "Zdravstvena ustanova"
        marker.snippet = institution.tags?.amenity
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        marker.relatedObject = institution

        userLocation?.let { userLoc ->
            val distance = GeoUtils.calculateDistance(userLoc, marker.position)
            marker.subDescription = String.format("%.1f km stran", distance / 1000)
        }

        when (institution.tags?.amenity) {
            "hospital" -> {
                val drawable = ContextCompat.getDrawable(context, R.drawable.ic_hospital)
                drawable?.let {
                    val wrapped = DrawableCompat.wrap(it)
                    DrawableCompat.setTint(wrapped, ContextCompat.getColor(context, android.R.color.holo_red_dark))
                    marker.icon = wrapped
                }
            }

            "pharmacy" -> {
                val drawable = ContextCompat.getDrawable(context, R.drawable.ic_pharmacy)
                drawable?.let {
                    val wrapped = DrawableCompat.wrap(it)
                    DrawableCompat.setTint(wrapped, ContextCompat.getColor(context, android.R.color.holo_green_dark))
                    marker.icon = wrapped
                }
            }

            else -> {
                val drawable = ContextCompat.getDrawable(
                    context,
                    android.R.drawable.ic_menu_mylocation
                )

                drawable?.let {
                    val wrapped = DrawableCompat.wrap(it)
                    DrawableCompat.setTint(
                        wrapped,
                        ContextCompat.getColor(context, android.R.color.black)
                    )
                    marker.icon = wrapped
                }
            }

        }

        marker.infoWindow = CustomInfoWindow(mapView, context, onNavigateClick, onInfoClick)

        return marker
    }
}