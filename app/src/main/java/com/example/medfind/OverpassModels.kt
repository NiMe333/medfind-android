package com.example.medfind

data class OverpassResponse(val elements: List<Element>)

data class Element(
    val id: Long,
    val lat: Double?,
    val lon: Double?,
    val center: Center?,
    val tags: Tags?
)

data class Center(val lat: Double, val lon: Double)

data class Tags(val name: String?, val amenity: String?)