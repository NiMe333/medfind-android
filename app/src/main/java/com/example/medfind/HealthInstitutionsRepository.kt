package com.example.medfind

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.SocketTimeoutException

class HealthInstitutionsRepository(private val client: OkHttpClient) {

    private val overpassServers = listOf(
        "https://overpass.kumi.systems/api/interpreter",
        "https://overpass-api.de/api/interpreter",
        "https://overpass.openstreetmap.fr/api/interpreter"
    )

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(OverpassResponse::class.java)

    fun fetchInstitutionsNearby(lat: Double, lon: Double, radius: Double): List<Element> {
        var attempts = 0
        val maxAttempts = overpassServers.size * 2 // 6 poskusov skupaj (2x vsak strežnik)
        var serverIndex = 0

        while (attempts < maxAttempts) {
            val currentServer = overpassServers[serverIndex % overpassServers.size]

            try {
                val query = """
                    [out:json][timeout:30];
                    (
                      node["amenity"="hospital"](around:$radius,$lat,$lon);
                      way["amenity"="hospital"](around:$radius,$lat,$lon);
                      relation["amenity"="hospital"](around:$radius,$lat,$lon);
                      
                      node["amenity"="clinic"](around:$radius,$lat,$lon);
                      way["amenity"="clinic"](around:$radius,$lat,$lon);
                      relation["amenity"="clinic"](around:$radius,$lat,$lon);
                      
                      node["amenity"="pharmacy"](around:$radius,$lat,$lon);
                      way["amenity"="pharmacy"](around:$radius,$lat,$lon);
                      relation["amenity"="pharmacy"](around:$radius,$lat,$lon);
                      
                      node["amenity"="doctors"](around:$radius,$lat,$lon);
                      way["amenity"="doctors"](around:$radius,$lat,$lon);
                      
                      node["amenity"="dentist"](around:$radius,$lat,$lon);
                      way["amenity"="dentist"](around:$radius,$lat,$lon);
                    );
                    out center;
                """.trimIndent()

                val body = query.toRequestBody("text/plain".toMediaType())

                Log.d("HealthRepo", "Poskus ${attempts + 1}/$maxAttempts - strežnik: $currentServer")

                val request = Request.Builder()
                    .url(currentServer)
                    .post(body)
                    .build()

                val startTime = System.currentTimeMillis()

                client.newCall(request).execute().use { response ->
                    val duration = System.currentTimeMillis() - startTime

                    // Posebno ravnanje z različnimi napakami
                    when {
                        response.code == 504 || response.code == 503 -> {
                            Log.w("HealthRepo", "Strežnik preobremenjen (${response.code}) na $currentServer po ${duration}ms")
                            attempts++
                            serverIndex++
                            if (attempts < maxAttempts) {
                                Thread.sleep(3000) // Dlje počakaj pri 504/503
                            }
                            return@use
                        }

                        response.code == 429 -> {
                            Log.w("HealthRepo", "Too many requests (429) na $currentServer")
                            attempts++
                            serverIndex++
                            if (attempts < maxAttempts) {
                                Thread.sleep(5000) // Še dlje počakaj pri rate limiting
                            }
                            return@use
                        }

                        !response.isSuccessful -> {
                            Log.e("HealthRepo", "API napaka: ${response.code} ${response.message} na $currentServer")
                            attempts++
                            serverIndex++
                            if (attempts < maxAttempts) {
                                Thread.sleep(2000)
                            }
                            return@use
                        }
                    }

                    val json = response.body?.string()
                    if (json.isNullOrEmpty()) {
                        Log.w("HealthRepo", "Prazen odgovor z $currentServer")
                        attempts++
                        serverIndex++
                        if (attempts < maxAttempts) {
                            Thread.sleep(2000)
                        }
                        return@use
                    }

                    val result = adapter.fromJson(json)
                    if (result == null) {
                        Log.e("HealthRepo", "Napaka pri parsanju JSON z $currentServer")
                        attempts++
                        serverIndex++
                        if (attempts < maxAttempts) {
                            Thread.sleep(2000)
                        }
                        return@use
                    }

                    Log.d("HealthRepo", "✓ Uspešno: ${result.elements.size} ustanov v ${duration}ms z $currentServer")
                    return result.elements
                }

            } catch (e: SocketTimeoutException) {
                Log.e("HealthRepo", "Timeout na $currentServer (poskus ${attempts + 1}/$maxAttempts)")
                attempts++
                serverIndex++
                if (attempts < maxAttempts) {
                    Thread.sleep(2000)
                }

            } catch (e: Exception) {
                Log.e("HealthRepo", "Napaka na $currentServer (poskus ${attempts + 1}/$maxAttempts): ${e.message}")
                attempts++
                serverIndex++
                if (attempts < maxAttempts) {
                    Thread.sleep(2000)
                } else {
                    e.printStackTrace()
                }
            }
        }

        Log.e("HealthRepo", "✗ Vsi $maxAttempts poskusi spodleteli")
        return emptyList()
    }
}