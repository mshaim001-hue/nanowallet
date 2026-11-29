package com.nanowallet.app

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * DEBUG builds: Firebase AI Logic requires App Check; the debug provider bypasses attestation.
 *
 * If `nanowallet.appCheckDebugToken` is set in local.properties, that fixed token is seeded into the
 * debug provider's store, so one token registered in the console works for every install.
 * Otherwise the SDK generates a random token and logs:
 *   DebugAppCheckProvider: Enter this debug secret into the allow list in the Firebase Console ...
 * Register it in Firebase console > App Check > Apps > (your app) > Manage debug tokens.
 * NEVER commit the token.
 */
object AppCheckSetup {
    fun install(context: Context) {
        val fixed = BuildConfig.APP_CHECK_DEBUG_TOKEN
        if (fixed.isNotBlank()) {
            val key = FirebaseApp.getInstance().persistenceKey
            context.getSharedPreferences("com.google.firebase.appcheck.debug.store.$key", Context.MODE_PRIVATE)
                .edit().putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", fixed).apply()
        }
        Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
