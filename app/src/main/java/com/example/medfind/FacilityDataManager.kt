import android.content.Context
import com.example.lib.Institution
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

object InstitutionDataManager {
    private const val FILE_NAME = "facilities.json"
    private val gson = Gson()

    private fun getFile(context: Context): File {
        return File(context.filesDir, FILE_NAME)
    }

    fun loadFacilities(context: Context): MutableList<Institution> {
        val file = getFile(context)
        if (!file.exists()) return mutableListOf()
        val json = file.readText()
        val type = object : TypeToken<MutableList<Institution>>() {}.type
        return gson.fromJson<MutableList<Institution>>(json, type) ?: mutableListOf()
    }

    fun saveFacilities(context: Context, facilities: List<Institution>) {
        val file = getFile(context)
        val json = gson.toJson(facilities)
        file.writeText(json)
    }

    fun addInstitution(context: Context, Institution: Institution) {
        val facilities = loadFacilities(context)
        facilities.add(Institution)
        saveFacilities(context, facilities)
    }

    fun removeInstitution(context: Context, Institution: Institution) {
        val facilities = loadFacilities(context)
        facilities.removeIf { it.id == Institution.id }
        saveFacilities(context, facilities)
    }

    fun updateInstitution(context: Context, updatedInstitution: Institution) {
        val facilities = loadFacilities(context)
        val index = facilities.indexOfFirst { it.id == updatedInstitution.id }
        if (index != -1) {
            facilities[index] = updatedInstitution
            saveFacilities(context, facilities)
        }
    }
}
