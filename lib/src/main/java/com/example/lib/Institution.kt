package com.example.lib

import java.util.UUID

data class Institution(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val phones: MutableList<String> = mutableListOf(),
    val email: String? = null,
    val website: String? = null,
    val services: MutableList<Service> = mutableListOf(),
    val contacts: String? = null,
    val reviews: MutableList<Review> = mutableListOf()
) {

    // ----- Phones -----
    fun addPhone(phone: String) = phones.add(phone)
    fun removePhone(phone: String) = phones.remove(phone)
    fun getAllPhones(): List<String> = phones.toList()

    // ----- Services -----
    fun addService(service: Service) = services.add(service)
    fun removeService(service: Service) = services.remove(service)
    fun getAllServices(): List<Service> = services.toList()

    // ----- Reviews -----
    fun addReview(review: Review) = reviews.add(review)
    fun removeReview(review: Review) = reviews.remove(review)
    fun getAllReviews(): List<Review> = reviews.toList()
    fun getAverageRating(): Float {
        if (reviews.isEmpty()) return 0f
        return reviews.map { it.rating }.average().toFloat()
    }
    fun getHighestRatedReview(): Review? = reviews.maxByOrNull { it.rating }
    fun getLowestRatedReview(): Review? = reviews.minByOrNull { it.rating }

    override fun toString(): String {
        return "Facility(id='$id', name='$name', address='$address', latitude=$latitude, longitude=$longitude, " +
                "phones=$phones, email=$email, website=$website, " +
                "services=$services, contacts=$contacts, reviews=$reviews)"
    }
}
