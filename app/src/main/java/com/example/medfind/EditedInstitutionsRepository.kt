package com.example.medfind

import android.content.Context
import android.util.Log
import com.example.lib.Institution
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File

/**
 * Repository za upravljanje urejenih in izbrisanih ustanov
 * Shranjuje spremembe lokalno v JSON datoteko
 */
class EditedInstitutionsRepository(private val context: Context) {

    private val editedFile = File(context.filesDir, "edited_institutions.json")
    private val deletedFile = File(context.filesDir, "deleted_institutions.json")

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, Institution::class.java)
    private val adapter = moshi.adapter<List<Institution>>(listType)

    /**
     * Shrani urejeno ustanovo
     */
    fun saveEditedInstitution(institution: Institution) {
        val allEdited = getEditedInstitutions().toMutableList()

        // Odstrani staro verzijo če obstaja
        allEdited.removeIf { it.id == institution.id }

        // Dodaj novo verzijo z edited flag
        val editedInstitution = institution.copy(isEdited = true)
        allEdited.add(editedInstitution)

        saveEditedToFile(allEdited)

        Log.d("EditedRepo", "✅ Shranjena urejena ustanova: ${institution.name}")
    }

    /**
     * Označi ustanovo kot izbrisano
     */
    fun markAsDeleted(institutionId: String) {
        val allDeleted = getDeletedIds().toMutableSet()
        allDeleted.add(institutionId)
        saveDeletedToFile(allDeleted.toList())

        Log.d("EditedRepo", "✅ Označena kot izbrisana: $institutionId")
    }

    /**
     * Odstrani iz izbrisanih (undo)
     */
    fun removeFromDeleted(institutionId: String) {
        val allDeleted = getDeletedIds().toMutableSet()
        allDeleted.remove(institutionId)
        saveDeletedToFile(allDeleted.toList())
    }

    /**
     * Pridobi vse urejene ustanove
     */
    fun getEditedInstitutions(): List<Institution> {
        if (!editedFile.exists()) {
            return emptyList()
        }

        return try {
            val json = editedFile.readText()
            adapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            Log.e("EditedRepo", "Napaka pri branju urejenih ustanov", e)
            emptyList()
        }
    }

    /**
     * Pridobi ID-je izbrisanih ustanov
     */
    fun getDeletedIds(): Set<String> {
        if (!deletedFile.exists()) {
            return emptySet()
        }

        return try {
            val json = deletedFile.readText()
            val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
            val stringAdapter = moshi.adapter<List<String>>(stringListType)
            stringAdapter.fromJson(json)?.toSet() ?: emptySet()
        } catch (e: Exception) {
            Log.e("EditedRepo", "Napaka pri branju izbrisanih", e)
            emptySet()
        }
    }

    fun clearDeletedInstitutions() {
        if (deletedFile.exists()) {
            deletedFile.delete()
        }
        Log.d("EditedRepo", "🔄 Obnovljene izbrisane ustanove")
    }

    /**
     * Preveri ali je ustanova izbrisana
     */
    fun isDeleted(institutionId: String): Boolean {
        return getDeletedIds().contains(institutionId)
    }

    /**
     * Poišči urejeno verzijo ustanove
     */
    fun getEditedVersion(institutionId: String): Institution? {
        return getEditedInstitutions().find { it.id == institutionId }
    }

    /**
     * Združi API podatke s shranjenimi spremembami
     */
    fun mergeWithEdits(apiInstitutions: List<Institution>): List<Institution> {
        val deletedIds = getDeletedIds()
        val editedMap = getEditedInstitutions().associateBy { it.id }

        return apiInstitutions
            .filter { !deletedIds.contains(it.id) }  // Odstrani izbrisane
            .map { institution ->
                // Uporabi urejeno verzijo če obstaja
                editedMap[institution.id] ?: institution
            }
    }


    /**
     * Shrani urejene ustanove
     */
    private fun saveEditedToFile(institutions: List<Institution>) {
        try {
            val json = adapter.toJson(institutions)
            editedFile.writeText(json)
        } catch (e: Exception) {
            Log.e("EditedRepo", "Napaka pri shranjevanju urejenih", e)
        }
    }

    /**
     * Shrani izbrisane ID-je
     */
    private fun saveDeletedToFile(ids: List<String>) {
        try {
            val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
            val stringAdapter = moshi.adapter<List<String>>(stringListType)
            val json = stringAdapter.toJson(ids)
            deletedFile.writeText(json)
        } catch (e: Exception) {
            Log.e("EditedRepo", "Napaka pri shranjevanju izbrisanih", e)
        }
    }

    /**
     * Izbriši vse shranjene spremembe
     */
    fun clearAll() {
        if (editedFile.exists()) editedFile.delete()
        if (deletedFile.exists()) deletedFile.delete()
        Log.d("EditedRepo", "🗑️ Izbrisane vse spremembe")
    }
}