package com.example.lib

import java.util.UUID
import java.io.Serializable

data class Institution(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val amenity: String? = null,
    val phones: MutableList<String> = mutableListOf(),
    val email: String? = null,
    val website: String? = null,
    val openingHours: String? = null,
    val emergency: String? = null,
    val healthcare: String? = null,
    val speciality: String? = null,
    val services: MutableList<Service> = mutableListOf(),
    val contacts: String? = null,
) : Serializable {

    // ----- Phones -----
    fun addPhone(phone: String) = phones.add(phone)
    fun removePhone(phone: String) = phones.remove(phone)
    fun getAllPhones(): List<String> = phones.toList()

    // ----- Services -----
    fun addService(service: Service) = services.add(service)
    fun removeService(service: Service) = services.remove(service)
    fun getAllServices(): List<Service> = services.toList()

    // ----- Helper funkcije -----

    /**
     * Ali je to bolnišnica?
     */
    fun isHospital(): Boolean = amenity == "hospital"

    /**
     * Ali je to lekarna?
     */
    fun isPharmacy(): Boolean = amenity == "pharmacy"

    /**
     * Ali je to ambulanta/klinika?
     */
    fun isClinic(): Boolean = amenity == "clinic"

    /**
     * Ali ima urgenco?
     */
    fun hasEmergency(): Boolean = emergency?.lowercase() == "yes"

    /**
     * Ali je trenutno odprto (24/7 preverjanje)
     */
    fun isOpen24_7(): Boolean = openingHours == "24/7"

    /**
     * Pridobi formatiran prikaz tipa ustanove
     */
    fun getTypeLabel(): String = when (amenity) {
        "hospital" -> "Bolnišnica"
        "pharmacy" -> "Lekarna"
        "clinic" -> "Ambulanta"
        else -> "Zdravstvena ustanova"
    }

    /**
     * Pridobi glavni telefon (prvi v seznamu)
     */
    fun getPrimaryPhone(): String? = phones.firstOrNull()

    override fun toString(): String {
        return "Institution(id='$id', name='$name', address='$address', " +
                "latitude=$latitude, longitude=$longitude, amenity=$amenity, " +
                "phones=$phones, email=$email, website=$website, " +
                "openingHours=$openingHours, emergency=$emergency, " +
                "healthcare=$healthcare, speciality=$speciality, " +
                "services=$services, contacts=$contacts)"
    }
}