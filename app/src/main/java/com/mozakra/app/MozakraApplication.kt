package com.mozakra.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class MozakraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase options are supplied by app/google-services.json. Until the
        // publisher adds that project file, the app remains fully offline-capable.
        val firebaseApp = FirebaseApp.initializeApp(this) ?: return
        val appCheck = FirebaseAppCheck.getInstance(firebaseApp)
        if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            val factoryClass = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
            val factory = factoryClass.getMethod("getInstance").invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
            appCheck.installAppCheckProviderFactory(factory)
        } else {
            appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        }
    }
}
