package com.playstamp.rootinstaller.data

import android.graphics.Bitmap
import java.io.File
import java.util.Locale

enum class InstallMethod { ROOT, SHIZUKU }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class RootState { CHECKING, AVAILABLE, NOT_AVAILABLE }

enum class ShizukuState { NOT_RUNNING, PERMISSION_NEEDED, RUNNING }

enum class PackageKind { APK, XAPK, APKS, APKM }

data class AppSettings(
    val method: InstallMethod = InstallMethod.ROOT,
    val installerPackage: String = DEFAULT_INSTALLER,
    val replaceExisting: Boolean = true,
    val allowDowngrade: Boolean = false,
    val grantAllPermissions: Boolean = true,
    val installForAllUsers: Boolean = false,
    val autoDeleteAfterInstall: Boolean = true,
    val uninstallFirst: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val dynamicColor: Boolean = true,
) {
    /** Null when the user chose "none": pm is then called without -i. */
    val installerOrNull: String?
        get() = installerPackage.trim().takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) }

    companion object {
        const val DEFAULT_INSTALLER = "com.android.vending"
        const val NONE_INSTALLER = "none"
    }
}

/** A file that is already on the device and can be passed to `pm install-write`. */
data class StagedFile(val name: String, val path: String, val size: Long)

data class SplitFile(val name: String, val file: File, val size: Long)

data class ObbFile(val name: String, val file: File, val size: Long)

data class ParsedPackage(
    val kind: PackageKind,
    val displayName: String,
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val icon: Bitmap?,
    val splits: List<SplitFile>,
    val obbs: List<ObbFile>,
    val stagingDir: File,
) {
    val totalSize: Long get() = splits.sumOf { it.size } + obbs.sumOf { it.size }
}

data class InstalledApp(val packageName: String, val installer: String?)

data class InstallResult(
    val success: Boolean,
    val message: String,
    val installerReported: String?,
    val installerMatches: Boolean,
)

fun Long.humanSize(): String {
    if (this < 1024) return "$this B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = this / 1024.0
    var idx = 0
    while (value >= 1024 && idx < units.lastIndex) {
        value /= 1024
        idx++
    }
    return String.format(Locale.US, "%.1f %s", value, units[idx])
}
