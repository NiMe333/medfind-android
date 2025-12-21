package com.example.medfind

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.Request
import org.osmdroid.util.GeoPoint

// Repozitiorij za pridobivanje poti med dvema lokacijama preko OSRM
class RoutingRepository(private val client: OkHttpClient) {

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val osrmAdapter = moshi.adapter(OSRMResponse::class.java)

    suspend fun fetchRoute(from: GeoPoint, to: GeoPoint): List<GeoPoint>? {
        var attempts = 0
        val maxAttempts = 3

        while (attempts < maxAttempts) {
            try {
                val url = "https://router.project-osrm.org/route/v1/driving/" +
                        "${from.longitude},${from.latitude};${to.longitude},${to.latitude}" +
                        "?overview=full&geometries=polyline"

                val request = Request.Builder()
                    .url(url)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.code == 504 && attempts < maxAttempts - 1) {
                        attempts++
                        Log.w("RoutingRepository", "OSRM timeout, test number ${attempts + 1}/$maxAttempts")
                        Thread.sleep(2000)
                        return@use
                    }

                    if (!response.isSuccessful) {
                        Log.e("RoutingRepository", "OSRM call failed: ${response.code}")
                        if (attempts < maxAttempts - 1) {
                            attempts++
                            Thread.sleep(2000)
                            return@use
                        }
                        return null
                    }

                    val json = response.body?.string() ?: return null
                    val osrmResponse = osrmAdapter.fromJson(json)
                    val geometry = osrmResponse?.routes?.firstOrNull()?.geometry

                    if (geometry != null) {
                        return GeoUtils.decodePolyline(geometry)
                    }

                    return null
                }
            } catch (e: Exception) {
                Log.e("RoutingRepository", "Error in OSMR call (test number ${attempts + 1})", e)
                if (attempts >= maxAttempts - 1) {
                    return null
                }
                attempts++
                Thread.sleep(2000)
            }
        }
        return null
    }
}