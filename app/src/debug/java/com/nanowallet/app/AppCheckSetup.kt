package com.nanowallet.app

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * DEBUG builds: Firebase AI Logic requires App Check. The debug provider bypasses attestation.
 *
 * On first run, look in logcat for:
 *   DebugAppCheckProvider: Enter this debug secret into the allow list in the Firebase Console ...
 * Register that token in Firebase console > App Check > Apps > (your app) > Manage debug tokens.
 * NEVER commit the token or ship a debug build.
 */
object AppCheckSetup {
    fun install() {
        Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
    }
}
