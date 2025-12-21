package com.example.medfind

import android.content.Context
import android.util.Log
import com.example.lib.Institution
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File

// Odgovoren za urejene in izbrisane ustanove
class EditedInstitutionsRepository(private val context: Context) {

    // Pridobimo datoteke za urejene in izbrisane ustanove
    private val editedFile = File(context.filesDir, "edited_institutions.json")
    private val deletedFile = File(context.filesDir, "deleted_institutions.json")

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build() // Moshi za JSON

    // Adapter za seznam institucij
    private val listType = Types.newParameterizedType(List::class.java, Institution::class.java)
    private val adapter = moshi.adapter<List<Institution>>(listType)

    fun saveEditedInstitution(institution: Institution) {
        val allEdited = getEditedInstitutions().toMutableList()

        // Odstrani staro verzijo če obstaja
        allEdited.removeIf {
            it.id == institution.id
        }

        // Doda novo verzijo z edited flag
        val editedInstitution = institution.copy(isEdited = true)
        allEdited.add(editedInstitution)
        saveEditedToFile(allEdited)
    }

    fun markAsDeleted(institutionId: String) {
        val allDeleted = getDeletedIds().toMutableSet()
        allDeleted.add(institutionId)
        saveDeletedToFile(allDeleted.toList())
    }

    fun getEditedInstitutions(): List<Institution> {
        if (!editedFile.exists()) {
            return emptyList()
        }

        return try {
            val json = editedFile.readText() // Spremeni v string
            adapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getDeletedIds(): Set<String> {
        if (!deletedFile.exists()) {
            return emptySet()
        }

        return try {
            val json = deletedFile.readText() // iz JSON dobimo seznam IDjev od institucij
            val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
            val stringAdapter = moshi.adapter<List<String>>(stringListType)
            stringAdapter.fromJson(json)?.toSet() ?: emptySet()
        } catch (e: Exception) {
            Log.e("EditedRepo", "Error with reading deleted IDs", e)
            emptySet()
        }
    }

    fun mergeWithEdits(apiInstitutions: List<Institution>): List<Institution> {
        val deletedIds = getDeletedIds()
        val editedMap = getEditedInstitutions().associateBy { it.id }

        return apiInstitutions
            .filter { !deletedIds.contains(it.id) }  // Odstrani izbrisane
            .map { institution ->
                // Uporabi urejeno verzijo
                editedMap[institution.id] ?: institution
            }
    }

    private fun saveEditedToFile(institutions: List<Institution>) {
        try {
            val json = adapter.toJson(institutions)
            editedFile.writeText(json)
        } catch (e: Exception) {
            Log.e("EditedRepo", "Error with saving edited IDs", e)
        }
    }

    private fun saveDeletedToFile(ids: List<String>) {
        try {
            val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
            val stringAdapter = moshi.adapter<List<String>>(stringListType)
            val json = stringAdapter.toJson(ids)
            deletedFile.writeText(json)
        } catch (e: Exception) {
            Log.e("EditedRepo", "Error with saving deleted IDs", e)
        }
    }

    // Reset seznama
    fun clearAll() {
        if (editedFile.exists()) {
            editedFile.delete()
        }
        if (deletedFile.exists()) {
            deletedFile.delete()
        }
    }
}