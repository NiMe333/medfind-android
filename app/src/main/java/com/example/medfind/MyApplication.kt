package com.example.medfind

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.MutableLiveData
import androidx.preference.PreferenceManager
import org.osmdroid.config.Configuration
import java.util.Locale

// Inicializacija globalnih nastavitev
class MyApplication : Application() {

    companion object {
        var notificationsEnabled: Boolean = false
        var darkModeEnabled: Boolean = false

        const val PREFS_NAME = "app_settings"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_DARK_MODE = "dark_mode_enabled"
        const val KEY_LANGUAGE = "app_language"
    }

    override fun onCreate() {
        super.onCreate()

        loadLanguagePreference()
        loadAllSettings()

        NotificationHelper.createNotificationChannel(this)

        Configuration.getInstance().load(
            applicationContext,
            PreferenceManager.getDefaultSharedPreferences(applicationContext)
        )
    }

    private fun loadAllSettings() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, false)

        darkModeEnabled = prefs.getBoolean(KEY_DARK_MODE, false)

        if (darkModeEnabled) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
    }

    private fun loadLanguagePreference() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val languageCode = prefs.getString(KEY_LANGUAGE, "en") ?: "en"

        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val config = resources.configuration
        config.setLocale(locale)

        createConfigurationContext(config)
        resources.updateConfiguration(config, resources.displayMetrics)
    }

    override fun attachBaseContext(base: Context) {
        val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val languageCode = prefs.getString(KEY_LANGUAGE, "en") ?: "en"

        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val config = base.resources.configuration
        config.setLocale(locale)

        super.attachBaseContext(base.createConfigurationContext(config))
    }
}

// Event sistem za komunikacijo med fragmenti
object AppEvents {
    val refreshNearby = MutableLiveData<Boolean>()
}