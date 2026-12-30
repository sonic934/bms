package com.sonic934.jbdbms

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonic934.jbdbms.ui.BmsViewModel
import com.sonic934.jbdbms.ui.MainScreen
import com.sonic934.jbdbms.ui.theme.JbdBmsTheme

class MainActivity : ComponentActivity() {
    private val viewModel: BmsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val dark = state.darkThemeOverride ?: isSystemInDarkTheme()
            JbdBmsTheme(darkTheme = dark) {
                MainScreen(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
    }
}
