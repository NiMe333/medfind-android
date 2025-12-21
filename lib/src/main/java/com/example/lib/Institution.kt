package com.example.lib

import java.io.Serializable

data class Institution(
    val id: String = "",
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val amenity: String? = null,
    val phones: List<String> = emptyList(),
    val email: String? = null,
    val website: String? = null,
    val openingHours: String? = null,
    val emergency: String? = null,
    val healthcare: String? = null,
    val speciality: String? = null,
    val contacts: String? = null,

    val isDeleted: Boolean = false,
    val isEdited: Boolean = false,
    val description: String? = null
) : Serializable {

    fun isHospital(): Boolean = amenity == "hospital"
    fun isPharmacy(): Boolean = amenity == "pharmacy"
    fun isClinic(): Boolean = amenity == "clinic" || amenity == "doctors"

    fun hasEmergency(): Boolean = emergency?.equals("yes", ignoreCase = true) == true

    fun getPrimaryPhone(): String? = phones.firstOrNull()

    fun getTypeLabel(): String {
        return when {
            isHospital() -> "Bolnišnica"
            isPharmacy() -> "Lekarna"
            isClinic() -> "Ambulanta"
            else -> "Zdravstvena ustanova"
        }
    }

    fun hasContactInfo(): Boolean {
        return phones.isNotEmpty() || email != null || website != null
    }
}