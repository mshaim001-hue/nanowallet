package com.nanowallet.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.nanowallet.app.ui.NanoWalletTheme
import com.nanowallet.app.ui.WalletScreen
import com.nanowallet.app.ui.WalletViewModel

class MainActivity : ComponentActivity() {
    private val vm: WalletViewModel by viewModels()
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NanoWalletTheme {
                WalletScreen(vm, requestPostNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
        }
    }

    override fun onStart() {
        super.onStart()
        NanoWalletApp.repository(this).inForeground.set(true)
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    override fun onStop() {
        NanoWalletApp.repository(this).inForeground.set(false)
        super.onStop()
    }
}
