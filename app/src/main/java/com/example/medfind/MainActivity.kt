package com.example.medfind

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.lib.Institution
import com.example.medfind.databinding.ActivityMainBinding
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    companion object {
        private const val NOTIFICATION_PERMISSION_CODE = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Zahtevaj dovoljenja za obvestila (Android 13+)
        requestNotificationPermission()

        val navHostFragment =
            supportFragmentManager.findFragmentById(binding.navHostFragment.id) as NavHostFragment
        val navController = navHostFragment.navController

        binding.bottomNavigation.setupWithNavController(navController)
        binding.bottomNavigation.setOnItemReselectedListener { }

        // Obravnava notification click
        handleNotificationIntent(intent)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Log.d("MainActivity", "📢 Zahtevam dovoljenje za obvestila")
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    NOTIFICATION_PERMISSION_CODE
                )
            } else {
                Log.d("MainActivity", "✅ Dovoljenje za obvestila že odobreno")
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            NOTIFICATION_PERMISSION_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    Log.d("MainActivity", "✅ Uporabnik je odobril obvestila")
                } else {
                    Log.d("MainActivity", "❌ Uporabnik je zavrnil obvestila")
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        intent?.apply {
            val shouldOpenInstitute = getBooleanExtra(NotificationHelper.EXTRA_OPEN_INSTITUTE, false)

            if (shouldOpenInstitute) {
                val institution = getSerializableExtra(NotificationHelper.EXTRA_INSTITUTION) as? Institution
                val userLat = getDoubleExtra(NotificationHelper.EXTRA_USER_LAT, -1.0)
                val userLon = getDoubleExtra(NotificationHelper.EXTRA_USER_LON, -1.0)
                val action = getStringExtra(NotificationHelper.EXTRA_ACTION)

                institution?.let { inst ->
                    Log.d("MainActivity", "📱 Odpiram InstituteFragment za: ${inst.name}")

                    when (action) {
                        NotificationHelper.ACTION_CANCEL_ROUTE -> {
                            Log.d("MainActivity", "❌ Preklicujem pot")
                            // Tukaj lahko dodaš logiko za preklic poti
                            return
                        }
                    }

                    val bundle = Bundle().apply {
                        putSerializable("institution", inst)
                        if (userLat != -1.0 && userLon != -1.0) {
                            putDouble("userLat", userLat)
                            putDouble("userLon", userLon)
                        }
                    }

                    val navHostFragment = supportFragmentManager
                        .findFragmentById(binding.navHostFragment.id) as? NavHostFragment

                    // Počakaj, da se navigation inicializira
                    binding.root.postDelayed({
                        navHostFragment?.navController?.navigate(R.id.instituteFragment, bundle)
                    }, 100)
                }
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(MyApplication.PREFS_NAME, Context.MODE_PRIVATE)
        val languageCode = prefs.getString(MyApplication.KEY_LANGUAGE, "en") ?: "en"

        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val config = newBase.resources.configuration
        config.setLocale(locale)

        val context = newBase.createConfigurationContext(config)
        super.attachBaseContext(context)
    }
}