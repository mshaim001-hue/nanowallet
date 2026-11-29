package com.nanowallet.app

import android.app.Application
import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.nanowallet.app.data.WalletRepository

class NanoWalletApp : Application() {
    lateinit var repository: WalletRepository
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        // Firebase AI Logic requires App Check. Debug provider in debug builds, Play Integrity in release.
        AppCheckSetup.install(this)
        repository = WalletRepository(this)
        Log.i("NanoWallet", "Firebase + App Check initialised")
    }

    companion object {
        fun repository(context: Context): WalletRepository =
            (context.applicationContext as NanoWalletApp).repository
    }
}
