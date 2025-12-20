package com.example.medfind

data class OSRMResponse(val routes: List<Route>?)

data class Route(
    val geometry: String?,
    val distance: Double?,
    val duration: Double?
)