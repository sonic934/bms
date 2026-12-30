package com.sonic934.jbdbms

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonic934.jbdbms.ble.BlePermissions
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.MainScreen
import com.sonic934.jbdbms.ui.theme.JbdBmsTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BmsViewModel by viewModels()
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshPermissions()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        permissionLauncher.launch(BlePermissions.startup())
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            LaunchedEffect(state.keepScreenOn, state.driveMode, state.trip.running) {
                if (state.keepScreenOn && state.driveMode && state.trip.running) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            JbdBmsTheme(darkTheme = state.darkThemeOverride ?: true) {
                MainScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
        viewModel.onResumeFromInstaller()
    }
}
