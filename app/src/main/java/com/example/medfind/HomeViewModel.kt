package com.example.medfind

import androidx.lifecycle.ViewModel
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Polyline

// Podatki v ViewModel ostanejo med rotacijami zaslona ali ponovnim ustvarjanjem fragmenta
// Ločeni podatki od logike
class HomeViewModel : ViewModel() {
    var userLocation: GeoPoint? = null
    var zoomLevel: Double = 18.0
    var institutions: List<Element>? = null
    var nearestHospital: Element? = null
    var routePolyline: Polyline? = null
    var routePoints: List<GeoPoint>? = null
    var destinationPoint: GeoPoint? = null
}