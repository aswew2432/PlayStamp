package com.playstamp.rootinstaller

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.playstamp.rootinstaller.core.InstallEngine
import com.playstamp.rootinstaller.core.PackageInspector
import com.playstamp.rootinstaller.core.RootBackend
import com.playstamp.rootinstaller.core.ShizukuBackend
import com.playstamp.rootinstaller.data.InstallMethod
import com.playstamp.rootinstaller.data.SettingsRepository

class RootInstallerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Manual dependency container. Created once per process by [RootInstallerApp]. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val settingsRepository = SettingsRepository(appContext)
    val rootBackend = RootBackend()
    val shizukuBackend = ShizukuBackend(appContext)
    val packageInspector = PackageInspector(appContext)
    val installEngine = InstallEngine { method ->
        if (method == InstallMethod.ROOT) rootBackend else shizukuBackend
    }
}

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as RootInstallerApp).container
