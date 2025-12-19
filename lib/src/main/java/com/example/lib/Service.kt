package com.example.lib

data class Service(
    val id: Int,
    val name: String,
    val description: String? = null,
    val category: ServiceCategory = ServiceCategory.OTHER,
    val price: Double? = null
) {
    override fun toString(): String {
        return "Service(id=$id, name='$name', description=$description, category=$category, price=$price)"
    }
}
