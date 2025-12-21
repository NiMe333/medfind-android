package com.example.medfind

import android.content.Context
import android.util.Log
import com.example.lib.Institution
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.osmdroid.util.GeoPoint
import java.io.File

// Data class za shranjevanje podatkov v cache
data class CachedData(
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val institutions: List<Institution>
)

// Upravljalec cache-a
class InstitutionCacheManager(private val context: Context) {

    private val cacheFile = File(context.filesDir, "institutions_cache.json")
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(CachedData::class.java)

    private val LOCATION_THRESHOLD = 500.0 // 500 metrov
    private val CACHE_EXPIRY_TIME = 60 * 60 * 1000L // 1 ura

    fun saveToCache(lat: Double, lon: Double, institutions: List<Institution>) {
        try {
            val cachedData = CachedData(
                latitude = lat,
                longitude = lon,
                timestamp = System.currentTimeMillis(),
                institutions = institutions
            )

            val json = adapter.toJson(cachedData)
            cacheFile.writeText(json)
        } catch (e: Exception) {
            Log.e("CacheManager", "Error saving to cache", e)
        }
    }

    fun isCacheValid(currentLat: Double, currentLon: Double): Boolean {
        if (!cacheFile.exists()) {
            return false
        }

        try {
            val json = cacheFile.readText()
            val cachedData = adapter.fromJson(json) ?: return false

            val age = System.currentTimeMillis() - cachedData.timestamp
            if (age > CACHE_EXPIRY_TIME) {
                return false
            }

            val cachedLocation = GeoPoint(cachedData.latitude, cachedData.longitude)
            val currentLocation = GeoPoint(currentLat, currentLon)
            val distance = GeoUtils.calculateDistance(cachedLocation, currentLocation)

            if (distance > LOCATION_THRESHOLD) {
                return false
            }
            return true

        } catch (e: Exception) {
            Log.e("CacheManager", "Error checking cache validity", e)
            return false
        }
    }
    fun loadFromCache(): List<Institution>? {
        if (!cacheFile.exists()) return null

        try {
            val json = cacheFile.readText()
            val cachedData = adapter.fromJson(json)
            return cachedData?.institutions
        } catch (e: Exception) {
            Log.e("CacheManager", "Error loading from cache", e)
            return null
        }
    }
    fun clearCache() {
        if (cacheFile.exists()) {
            cacheFile.delete()
        }
    }
}