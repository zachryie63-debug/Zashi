package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ZashiPreferences
import com.example.data.configureAppCheck
import com.example.ui.navigation.ZashiApp
import com.example.ui.theme.ZashiTheme
import com.example.ui.viewmodel.ThemeViewModel
import com.example.util.NotificationHelper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent BEFORE any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        NotificationHelper.ensureChannel(this)
        enableEdgeToEdge()

        setContent {
            val themeViewModel: ThemeViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        ThemeViewModel(ZashiPreferences(app))
                    }
                }
            )
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val compactBubbles by themeViewModel.compactBubbles.collectAsStateWithLifecycle()

            ZashiTheme(themeMode = themeMode) {
                ZashiApp(
                    themeMode = themeMode,
                    compactBubbles = compactBubbles,
                    onSetThemeMode = themeViewModel::setThemeMode,
                    onSetCompactBubbles = themeViewModel::setCompactBubbles
                )
            }
        }
    }
}
