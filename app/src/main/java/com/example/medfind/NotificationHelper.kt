package com.example.medfind

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.lib.Institution

object NotificationHelper {

    const val CHANNEL_ID = "com.example.medfind.navigation_channel"
    const val EXTRA_INSTITUTION = "extra_institution"
    const val EXTRA_USER_LAT = "extra_user_lat"
    const val EXTRA_USER_LON = "extra_user_lon"
    const val EXTRA_OPEN_INSTITUTE = "extra_open_institute"
    const val EXTRA_ACTION = "extra_action"

    const val ACTION_VIEW_DETAILS = "action_view_details"
    const val ACTION_CANCEL_ROUTE = "action_cancel_route"

    private var notificationId = 1000

    private fun getNotificationUniqueID(): Int {
        return notificationId++
    }

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "MedFind Navigation"
            val descriptionText = "Notifications for navigation to health institutions"
            val importance = NotificationManager.IMPORTANCE_HIGH

            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableLights(true)
                enableVibration(true)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun showNavigationNotification(
        context: Context,
        institution: Institution,
        userLat: Double,
        userLon: Double,
        isSOS: Boolean = false
    ) {
        if (!MyApplication.notificationsEnabled) {
            return
        }


        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_INSTITUTION, institution)
            putExtra(EXTRA_USER_LAT, userLat)
            putExtra(EXTRA_USER_LON, userLon)
            putExtra(EXTRA_OPEN_INSTITUTE, true)
            putExtra(EXTRA_ACTION, ACTION_VIEW_DETAILS)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val openPendingIntent = PendingIntent.getActivity(
            context,
            getNotificationUniqueID(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val infoIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_INSTITUTION, institution)
            putExtra(EXTRA_USER_LAT, userLat)
            putExtra(EXTRA_USER_LON, userLon)
            putExtra(EXTRA_OPEN_INSTITUTE, true)
            putExtra(EXTRA_ACTION, ACTION_VIEW_DETAILS)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val infoPendingIntent = PendingIntent.getActivity(
            context,
            getNotificationUniqueID(),
            infoIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val icon = when {
            institution.isHospital() -> R.drawable.ic_hospital
            institution.isPharmacy() -> R.drawable.ic_pharmacy
            else -> android.R.drawable.ic_menu_mylocation
        }

        val distance = GeoUtils.calculateDistance(
            org.osmdroid.util.GeoPoint(userLat, userLon),
            org.osmdroid.util.GeoPoint(institution.latitude, institution.longitude)
        )
        val distanceText = String.format("%.1f km", distance / 1000)

        val title = if (isSOS) {
            context.getString(R.string.notification_sos_title)
        } else {
            context.getString(R.string.notification_title)
        }

        val content = if (isSOS) {
            context.getString(R.string.notification_sos_route, institution.name, distanceText)
        } else {
            context.getString(R.string.notification_route_created, institution.name, distanceText)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            // Samo INFO gumb
            .addAction(
                android.R.drawable.ic_menu_info_details,
                context.getString(R.string.notification_action_view_details),
                infoPendingIntent
            )

        if (isSOS) {
            builder.setVibrate(longArrayOf(0, 500, 250, 500))
                .setColor(context.getColor(android.R.color.holo_red_dark))
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (!notificationManager.areNotificationsEnabled()) {
                return
            }
        }

        val uniqueId = getNotificationUniqueID()
        notificationManager.notify(uniqueId, builder.build())
    }

}