package com.example.medfind

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.example.medfind.databinding.FragmentSettingsBinding
import androidx.core.content.edit
import androidx.core.content.ContextCompat

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences(
            MyApplication.PREFS_NAME,
            Context.MODE_PRIVATE
        )

        val notificationsEnabled = prefs.getBoolean(MyApplication.KEY_NOTIFICATIONS, false)
        binding.switchNotifications.isChecked = notificationsEnabled
        MyApplication.notificationsEnabled = notificationsEnabled

        val darkModeEnabled = prefs.getBoolean(MyApplication.KEY_DARK_MODE, false)
        binding.switchDarkMode.isChecked = darkModeEnabled
        MyApplication.darkModeEnabled = darkModeEnabled

        val currentLanguage = prefs.getString(MyApplication.KEY_LANGUAGE, "en") ?: "en"
        updateLanguageButtons(currentLanguage)

        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(MyApplication.KEY_NOTIFICATIONS, isChecked) }
            MyApplication.notificationsEnabled = isChecked
        }

        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit { putBoolean(MyApplication.KEY_DARK_MODE, isChecked) }
            MyApplication.darkModeEnabled = isChecked
            applyDarkMode(isChecked)
        }

        binding.btnEnglish.setOnClickListener {
            changeLanguage("en", prefs)
        }

        binding.btnSlovenian.setOnClickListener {
            changeLanguage("sl", prefs)
        }
        binding.btnResetDeleted.setOnClickListener {
            val editedRepo = EditedInstitutionsRepository(requireContext())
            val cacheManager = InstitutionCacheManager(requireContext())

            editedRepo.clearDeletedInstitutions()
            cacheManager.clearCache() // 🔥 Počisti tudi cache

            // Sproži event za osvežitev
            AppEvents.refreshNearby.postValue(true)

            Toast.makeText(
                requireContext(),
                "Izbrisane ustanove so bile obnovljene",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun updateLanguageButtons(currentLanguage: String) {
        when (currentLanguage) {
            "en" -> {
                binding.btnEnglish.apply {
                    strokeWidth = 4
                    setTextColor(ContextCompat.getColor(requireContext(), com.google.android.material.R.color.material_dynamic_primary50))
                }
                binding.btnSlovenian.apply {
                    strokeWidth = 2
                    setTextColor(ContextCompat.getColor(requireContext(), com.google.android.material.R.color.material_dynamic_neutral50))
                }
            }
            "sl" -> {
                binding.btnSlovenian.apply {
                    strokeWidth = 4
                    setTextColor(ContextCompat.getColor(requireContext(), com.google.android.material.R.color.material_dynamic_primary50))
                }
                binding.btnEnglish.apply {
                    strokeWidth = 2
                    setTextColor(ContextCompat.getColor(requireContext(), com.google.android.material.R.color.material_dynamic_neutral50))
                }
            }
        }
    }

    private fun changeLanguage(languageCode: String, prefs: android.content.SharedPreferences) {
        val currentLanguage = prefs.getString(MyApplication.KEY_LANGUAGE, "en") ?: "en"

        if (languageCode != currentLanguage) {
            prefs.edit {
                putString(MyApplication.KEY_LANGUAGE, languageCode)
                apply()
            }

            requireActivity().recreate()
        }
    }

    private fun applyDarkMode(enabled: Boolean) {
        AppCompatDelegate.setDefaultNightMode(
            if (enabled) AppCompatDelegate.MODE_NIGHT_YES
            else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}