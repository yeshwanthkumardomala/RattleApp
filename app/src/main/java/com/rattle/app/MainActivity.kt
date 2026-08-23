package com.rattle.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.rattle.app.service.ShakeService
import com.rattle.app.ui.screens.MainScreen
import com.rattle.app.ui.screens.SplashScreen
import com.rattle.app.ui.theme.RattleTheme

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Permission handled
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request POST_NOTIFICATIONS permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Start universal triple-shake background service
        ShakeService.start(this)

        setContent {
            RattleTheme {
                var isShowingSplash by remember { mutableStateOf(true) }

                Crossfade(
                    targetState = isShowingSplash,
                    animationSpec = tween(400),
                    label = "splash_transition"
                ) { showSplash ->
                    if (showSplash) {
                        SplashScreen(
                            onAnimationFinished = {
                                isShowingSplash = false
                            }
                        )
                    } else {
                        // Directly opens clean main ledger overview without auto-opening add dialog
                        MainScreen()
                    }
                }
            }
        }
    }
}
