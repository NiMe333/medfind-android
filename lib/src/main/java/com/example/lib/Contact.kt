package com.example.lib

data class Contact(
    val name: String,
    val phone: String,
    val email: String? = null
) {
    override fun toString(): String {
        return "Contact(name='$name', phone='$phone', email=$email)"
    }
}
