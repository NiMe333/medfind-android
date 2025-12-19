package com.example.lib

data class Review(
    val user: String,
    val rating: Float, // 0.0 - 5.0
    val comment: String? = null,
    val date: String? = null
) {
    override fun toString(): String {
        return "Review(user='$user', rating=$rating, comment=$comment, date=$date)"
    }
}
