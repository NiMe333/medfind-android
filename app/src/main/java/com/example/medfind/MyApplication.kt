package com.example.medfind

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import com.example.lib.Institution

class MyApplication : Application() {

    companion object {
        var notificationsEnabled: Boolean = false
        var darkModeEnabled: Boolean = false
        var locationEnabled: Boolean = false
    }

    override fun onCreate() {
        super.onCreate()

    }

}