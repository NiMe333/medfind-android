package com.example.medfind

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class HealthInstitutionsRepository(private val client: OkHttpClient) {

    private val overpassServers = listOf(
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://overpass.openstreetmap.fr/api/interpreter"
    )

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(OverpassResponse::class.java)

    suspend fun fetchInstitutionsNearby(lat: Double, lon: Double, radius: Double): List<Element> {
        var attempts = 0
        val maxAttempts = 3
        var serverIndex = 0

        while (attempts < maxAttempts) {
            try {
                val query = """
                    [out:json][timeout:25];
                    (
                      node["amenity"="hospital"](around:$radius,$lat,$lon);
                      way["amenity"="hospital"](around:$radius,$lat,$lon);
                      node["amenity"="clinic"](around:$radius,$lat,$lon);
                      way["amenity"="clinic"](around:$radius,$lat,$lon);
                      node["amenity"="pharmacy"](around:$radius,$lat,$lon);
                      way["amenity"="pharmacy"](around:$radius,$lat,$lon);
                    );
                    out center;
                """.trimIndent()

                val body = query.toRequestBody("text/plain".toMediaType())
                val currentServer = overpassServers[serverIndex % overpassServers.size]

                Log.d("HealthInstitutionsRepo", "Poskus ${attempts + 1}/$maxAttempts z strežnikom: $currentServer")

                val request = Request.Builder()
                    .url(currentServer)
                    .post(body)
                    .build()

                val startTime = System.currentTimeMillis()
                client.newCall(request).execute().use { response ->
                    val duration = System.currentTimeMillis() - startTime

                    if (response.code == 504) {
                        Log.w("HealthInstitutionsRepo", "504 Timeout na $currentServer po ${duration}ms")
                        if (attempts < maxAttempts - 1) {
                            attempts++
                            serverIndex++
                            Thread.sleep(2000)
                            return@use
                        }
                        return emptyList()
                    }

                    if (!response.isSuccessful) {
                        Log.e("HealthInstitutionsRepo", "API klic ni uspel: ${response.code} na $currentServer")
                        if (attempts < maxAttempts - 1) {
                            attempts++
                            serverIndex++
                            Thread.sleep(2000)
                            return@use
                        }
                        return emptyList()
                    }

                    val json = response.body?.string() ?: return emptyList()
                    val result = adapter.fromJson(json)?.elements ?: emptyList()

                    Log.d("HealthInstitutionsRepo", "API vrnil ${result.size} ustanov v ${duration}ms z $currentServer")
                    return result
                }
            } catch (e: Exception) {
                Log.e("HealthInstitutionsRepo", "Napaka pri API klicu (poskus ${attempts + 1}/$maxAttempts)", e)
                if (attempts >= maxAttempts - 1) {
                    e.printStackTrace()
                    return emptyList()
                }
                attempts++
                serverIndex++
                Thread.sleep(2000)
            }
        }
        return emptyList()
    }
}