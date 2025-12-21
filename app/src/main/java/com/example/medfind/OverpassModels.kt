package com.example.medfind

import com.squareup.moshi.Json

// Modelni razredi za delo z Overpass API
data class OverpassResponse(val elements: List<Element>)

data class Element(
    val id: Long,
    val lat: Double?,
    val lon: Double?,
    val center: Center?,
    val tags: Tags?
)

data class Center(val lat: Double, val lon: Double)

data class Tags(
    val name: String?,
    val amenity: String?,
    @Json(name = "addr:street") val street: String?,
    @Json(name = "addr:housenumber") val houseNumber: String?,
    @Json(name = "addr:city") val city: String?,
    @Json(name = "addr:postcode") val postcode: String?,
    val phone: String?,
    val email: String?,
    val website: String?,
    @Json(name = "contact:phone") val contactPhone: String?,
    @Json(name = "contact:email") val contactEmail: String?,
    @Json(name = "contact:website") val contactWebsite: String?,
    val opening_hours: String?,
    val emergency: String?,
    val healthcare: String?,
    @Json(name = "healthcare:speciality") val speciality: String?
)
data class OSRMResponse(val routes: List<Route>?)

data class Route(
    val geometry: String?,
    val distance: Double?,
    val duration: Double?
)