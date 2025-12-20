package com.example.lib

import java.io.Serializable

data class Service(
    val name: String,
    val description: String? = null
) : Serializable
