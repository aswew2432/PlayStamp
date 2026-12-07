package com.playstamp.rootinstaller

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.playstamp.rootinstaller.data.AppSettings
import com.playstamp.rootinstaller.ui.navigation.RootInstallerNavHost
import com.playstamp.rootinstaller.ui.theme.RootInstallerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val container = appContainer()
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            RootInstallerTheme(
                themeMode = settings.themeMode,
                amoled = settings.amoled,
                dynamicColor = settings.dynamicColor,
            ) {
                RootInstallerNavHost()
            }
        }
    }
}
