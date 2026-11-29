package com.nanowallet.app

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** RELEASE builds: production attestation via Play Integrity (the debug provider is not shipped). */
object AppCheckSetup {
    fun install(@Suppress("UNUSED_PARAMETER") context: android.content.Context) {
        Firebase.appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
    }
}
