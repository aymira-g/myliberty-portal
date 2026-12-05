package com.myliberty.portal

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.initialize

/**
 * Initializes Firebase and Firebase App Check at app startup.
 * - Debug builds (emulator & pilot testing) use the Debug App Check provider.
 * - Release builds (real production phones) use Google Play Integrity automatically.
 */
class MyLibertyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(this)
        val appCheck = Firebase.appCheck
        if (BuildConfig.DEBUG) {
            // Load DebugAppCheckProviderFactory reflectively so release builds compile cleanly without debugImplementation
            runCatching {
                val clazz = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                val factory = clazz.getMethod("getInstance").invoke(null) as com.google.firebase.appcheck.AppCheckProviderFactory
                appCheck.installAppCheckProviderFactory(factory)
            }.onFailure {
                appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
            }
        } else {
            appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
        }
    }
}
