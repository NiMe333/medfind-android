package com.example.medfind

import com.example.lib.Institution

object InstitutionRepository {

    fun getInstitutions(): MutableList<Institution> {
        val institutions = mutableListOf<Institution>()

        repeat(20) { i ->
            institutions.add(
                Institution(
                    name = "Clinic $i",
                    address = "Street $i",
                    latitude = 46.0 + i * 0.01,
                    longitude = 14.5 + i * 0.01,
                    contacts = "Info $i" // opcijsko, ker je nullable
                )
            )
        }

        return institutions
    }
}
