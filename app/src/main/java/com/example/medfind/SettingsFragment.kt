package com.example.medfind

import android.content.Context
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.medfind.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val PREFS_NAME = "app_settings"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        binding.switchNotifications.isChecked =
            prefs.getBoolean("notifications_enabled", false)
        MyApplication.notificationsEnabled = binding.switchNotifications.isChecked

        binding.switchDarkMode.isChecked =
            prefs.getBoolean("dark_mode_enabled", false)
        MyApplication.darkModeEnabled = binding.switchDarkMode.isChecked
        applyDarkMode(MyApplication.darkModeEnabled)

        binding.switchLocation.isChecked =
            prefs.getBoolean("location_enabled", false)
        MyApplication.locationEnabled = binding.switchLocation.isChecked

        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("notifications_enabled", isChecked).apply()
            MyApplication.notificationsEnabled = isChecked
        }

        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("dark_mode_enabled", isChecked).apply()
            MyApplication.darkModeEnabled = isChecked
            applyDarkMode(isChecked)
        }

        // Listener za Location
        binding.switchLocation.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("location_enabled", isChecked).apply()
            MyApplication.locationEnabled = isChecked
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
