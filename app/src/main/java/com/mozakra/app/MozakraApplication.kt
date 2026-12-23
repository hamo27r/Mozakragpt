package com.mozakra.app

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class MozakraApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Firebase/App Check must never prevent the local study app from opening.
        // If configuration or a device-specific provider is unavailable, keep the
        // offline experience available and report the setup problem for diagnosis.
        try {
            val firebaseApp = FirebaseApp.initializeApp(this) ?: return
            val appCheck = FirebaseAppCheck.getInstance(firebaseApp)
            if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                val factoryClass = Class.forName(
                    "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
                )
                val factory = factoryClass.getMethod("getInstance").invoke(null)
                    as com.google.firebase.appcheck.AppCheckProviderFactory
                appCheck.installAppCheckProviderFactory(factory)
            } else {
                appCheck.installAppCheckProviderFactory(
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                )
            }
        } catch (error: Exception) {
            Log.e("MozakraStartup", "Firebase/App Check initialization failed; continuing offline.", error)
        }
    }
}
