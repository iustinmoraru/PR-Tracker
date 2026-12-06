package com.iustinmoraru.prtracker

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds (run from Android Studio): App Check uses a debug token. On the first run the
 * token is printed in Logcat ("DebugAppCheckProvider: Enter this debug secret ..."); add it
 * in Firebase console → App Check → Apps → ⋮ → Manage debug tokens. The debug library is
 * not part of release builds.
 */
object AppCheckInstaller {
    fun install(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) return // built without google-services.json
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
