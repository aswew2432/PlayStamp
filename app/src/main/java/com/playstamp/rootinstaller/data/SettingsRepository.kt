package com.playstamp.rootinstaller.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val method = stringPreferencesKey("install_method")
        val installer = stringPreferencesKey("installer_package")
        val replace = booleanPreferencesKey("replace_existing")
        val downgrade = booleanPreferencesKey("allow_downgrade")
        val grantAll = booleanPreferencesKey("grant_all_permissions")
        val allUsers = booleanPreferencesKey("install_for_all_users")
        val autoDelete = booleanPreferencesKey("auto_delete_after_install")
        val uninstallFirst = booleanPreferencesKey("uninstall_first")
        val theme = stringPreferencesKey("theme_mode")
        val amoled = booleanPreferencesKey("amoled")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { prefs ->
            val s = transform(prefs.toSettings())
            prefs[Keys.method] = s.method.name
            prefs[Keys.installer] = s.installerPackage
            prefs[Keys.replace] = s.replaceExisting
            prefs[Keys.downgrade] = s.allowDowngrade
            prefs[Keys.grantAll] = s.grantAllPermissions
            prefs[Keys.allUsers] = s.installForAllUsers
            prefs[Keys.autoDelete] = s.autoDeleteAfterInstall
            prefs[Keys.uninstallFirst] = s.uninstallFirst
            prefs[Keys.theme] = s.themeMode.name
            prefs[Keys.amoled] = s.amoled
            prefs[Keys.dynamicColor] = s.dynamicColor
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            method = this[Keys.method].toEnum(d.method),
            installerPackage = this[Keys.installer] ?: d.installerPackage,
            replaceExisting = this[Keys.replace] ?: d.replaceExisting,
            allowDowngrade = this[Keys.downgrade] ?: d.allowDowngrade,
            grantAllPermissions = this[Keys.grantAll] ?: d.grantAllPermissions,
            installForAllUsers = this[Keys.allUsers] ?: d.installForAllUsers,
            autoDeleteAfterInstall = this[Keys.autoDelete] ?: d.autoDeleteAfterInstall,
            uninstallFirst = this[Keys.uninstallFirst] ?: d.uninstallFirst,
            themeMode = this[Keys.theme].toEnum(d.themeMode),
            amoled = this[Keys.amoled] ?: d.amoled,
            dynamicColor = this[Keys.dynamicColor] ?: d.dynamicColor,
        )
    }

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
        this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default
}
