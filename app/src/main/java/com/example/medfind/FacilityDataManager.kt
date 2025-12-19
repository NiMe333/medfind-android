import android.content.Context
import com.example.lib.Facility
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

object FacilityDataManager {
    private const val FILE_NAME = "facilities.json"
    private val gson = Gson()

    private fun getFile(context: Context): File {
        return File(context.filesDir, FILE_NAME)
    }

    fun loadFacilities(context: Context): MutableList<Facility> {
        val file = getFile(context)
        if (!file.exists()) return mutableListOf()
        val json = file.readText()
        val type = object : TypeToken<MutableList<Facility>>() {}.type
        return gson.fromJson<MutableList<Facility>>(json, type) ?: mutableListOf()
    }

    fun saveFacilities(context: Context, facilities: List<Facility>) {
        val file = getFile(context)
        val json = gson.toJson(facilities)
        file.writeText(json)
    }

    fun addFacility(context: Context, facility: Facility) {
        val facilities = loadFacilities(context)
        facilities.add(facility)
        saveFacilities(context, facilities)
    }

    fun removeFacility(context: Context, facility: Facility) {
        val facilities = loadFacilities(context)
        facilities.removeIf { it.id == facility.id }
        saveFacilities(context, facilities)
    }

    fun updateFacility(context: Context, updatedFacility: Facility) {
        val facilities = loadFacilities(context)
        val index = facilities.indexOfFirst { it.id == updatedFacility.id }
        if (index != -1) {
            facilities[index] = updatedFacility
            saveFacilities(context, facilities)
        }
    }
}
