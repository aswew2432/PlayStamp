# RootInstaller — full source listing

Every file in the project, in full. Generated from the committed tree.

## File tree
```
.github/workflows/build.yml
.gitignore
README.md
app/build.gradle.kts
app/proguard-rules.pro
app/src/main/AndroidManifest.xml
app/src/main/aidl/com/playstamp/rootinstaller/shizuku/IShellService.aidl
app/src/main/java/com/playstamp/rootinstaller/MainActivity.kt
app/src/main/java/com/playstamp/rootinstaller/RootInstallerApp.kt
app/src/main/java/com/playstamp/rootinstaller/core/InstallEngine.kt
app/src/main/java/com/playstamp/rootinstaller/core/PackageInspector.kt
app/src/main/java/com/playstamp/rootinstaller/core/RootBackend.kt
app/src/main/java/com/playstamp/rootinstaller/core/ShellBackend.kt
app/src/main/java/com/playstamp/rootinstaller/core/ShizukuBackend.kt
app/src/main/java/com/playstamp/rootinstaller/core/ShizukuShellService.kt
app/src/main/java/com/playstamp/rootinstaller/data/Models.kt
app/src/main/java/com/playstamp/rootinstaller/data/SettingsRepository.kt
app/src/main/java/com/playstamp/rootinstaller/ui/components/Components.kt
app/src/main/java/com/playstamp/rootinstaller/ui/history/HistoryScreen.kt
app/src/main/java/com/playstamp/rootinstaller/ui/history/HistoryViewModel.kt
app/src/main/java/com/playstamp/rootinstaller/ui/install/InstallScreen.kt
app/src/main/java/com/playstamp/rootinstaller/ui/install/InstallViewModel.kt
app/src/main/java/com/playstamp/rootinstaller/ui/navigation/AppNavigation.kt
app/src/main/java/com/playstamp/rootinstaller/ui/settings/SettingsScreen.kt
app/src/main/java/com/playstamp/rootinstaller/ui/settings/SettingsViewModel.kt
app/src/main/java/com/playstamp/rootinstaller/ui/theme/Theme.kt
app/src/main/res/drawable/ic_launcher_foreground.xml
app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml
app/src/main/res/values-night/themes.xml
app/src/main/res/values/colors.xml
app/src/main/res/values/strings.xml
app/src/main/res/values/themes.xml
build.gradle.kts
gradle.properties
gradle/libs.versions.toml
settings.gradle.kts
```

## `.github/workflows/build.yml`

```yaml
name: Build debug APK

on:
  push:
  pull_request:
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build:
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - name: Checkout
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.11.1'

      - name: Build debug APK
        run: |
          set +e
          # Maven Central sometimes answers HTTP 429 on the runner; retry with backoff.
          code=1
          for attempt in 1 2 3 4; do
            gradle --no-daemon --stacktrace :app:assembleDebug > build.log 2>&1
            code=$?
            [ "$code" -eq 0 ] && break
            if grep -q "Too Many Requests\|status code 429\|Connection timed out\|Could not resolve" build.log && [ "$attempt" -lt 4 ]; then
              echo "Attempt $attempt hit a transient network error; retrying in 90s"
              sleep 90
            else
              break
            fi
          done
          if [ "$code" -ne 0 ]; then
          python3 - "$code" <<'PY'
          import re, sys
          code = sys.argv[1]
          lines = open('build.log', encoding='utf-8', errors='replace').read().splitlines()
          errs = []
          for l in lines:
              m = re.match(r'^e: (?:file://)?(.*?):(\d+):(\d+) (.*)$', l)
              if m:
                  path = m.group(1)
                  if '/app/' in path:
                      path = 'app/' + path.split('/app/', 1)[1]
                  print(f"::error file={path},line={m.group(2)},col={m.group(3)}::{m.group(4)}")
                  errs.append(l)
              elif l.startswith('e: '):
                  errs.append(l)
          summary = errs[:200]
          for i, l in enumerate(lines):
              if 'What went wrong' in l or 'Caused by' in l or l.startswith('> Task') or l.startswith('FAILURE') or 'Could not' in l:
                  summary += lines[i:i + 4]
          text = '\n'.join(summary[:300]) or '\n'.join(lines[-60:])
          text = text.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')
          print(f"::error title=Build failed (exit {code})::{text}")
          PY
          fi
          exit "$code"

      - name: Upload build log
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: build-log
          path: build.log
          if-no-files-found: ignore

      - name: Upload APK
        if: success()
        uses: actions/upload-artifact@v4
        with:
          name: RootInstaller-debug
          path: app/build/outputs/apk/debug/*.apk
          if-no-files-found: error
          retention-days: 14

```

## `.gitignore`

```text
# Gradle / Android build output
.gradle/
build/
app/build/
*.apk
*.aab
local.properties
.idea/
*.iml
.DS_Store
.kotlin/

```

## `README.md`

```markdown
# RootInstaller

Android app (Kotlin, Jetpack Compose, Material 3) that installs `.apk`, `.xapk`, `.apks` and `.apkm`
files through **Root (su)** or **Shizuku**, with a configurable installer package name
(default `com.android.vending`). No ads, no internet permission.

## Build without a PC (GitHub Actions)

1. Create a new repository on GitHub and push this project:
   ```bash
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin HEAD:main
   ```
2. Open the **Actions** tab. The *Build debug APK* workflow runs on every push.
   You can also start it manually with **Run workflow**.
3. When the run finishes, open it and download the **RootInstaller-debug** artifact (a zip containing the APK).
4. Copy the APK to your phone and install it (allow "Install unknown apps" for your file manager).

## Requirements on the device

- **Root mode:** a rooted device with a superuser manager (Magisk, KernelSU, …) that grants `su` to this app.
- **Shizuku mode:** Shizuku installed and running (wireless debugging or adb). Grant the permission when the app asks.

## Notes

- The installer name is only the value recorded by `pm install -i`. Apps that verify
  Google Play itself (for example via Play Integrity) can still detect that they were not installed by Play.
- Split APKs are installed as one session: `install-create` → `install-write` per split → `install-commit`.
  Failures run `install-abandon` and show the error.
- OBB files from XAPK bundles are copied to `/sdcard/Android/obb/<package>/`.

```

## `app/build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.playstamp.rootinstaller"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.playstamp.rootinstaller"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.libsu.core)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    debugImplementation(libs.androidx.compose.ui.tooling.preview)
}

```

## `app/proguard-rules.pro`

```text
# Shizuku UserService and generated AIDL stubs are loaded by the shell process by class name.
-keep class com.playstamp.rootinstaller.core.ShizukuShellService { *; }
-keep class com.playstamp.rootinstaller.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }

# Keep Shizuku's AIDL-generated binder classes intact.
-keepclassmembers class * implements android.os.IInterface {
    public *;
}

```

## `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
    <uses-permission android:name="android.permission.QUERY_ALL_PACKAGES" />
    <uses-permission android:name="moe.shizuku.manager.permission.API_V23" />

    <queries>
        <package android:name="moe.shizuku.privileged.api" />
    </queries>

    <application
        android:name=".RootInstallerApp"
        android:allowBackup="false"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.RootInstaller">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <provider
            android:name="rikka.shizuku.ShizukuProvider"
            android:authorities="${applicationId}.shizuku"
            android:enabled="true"
            android:exported="true"
            android:multiprocess="false"
            android:permission="android.permission.INTERACT_ACROSS_USERS_FULL" />
    </application>
</manifest>

```

## `app/src/main/aidl/com/playstamp/rootinstaller/shizuku/IShellService.aidl`

```xml
package com.playstamp.rootinstaller.shizuku;

import android.os.ParcelFileDescriptor;

/**
 * Interface exposed by the Shizuku UserService. It runs inside the shell (adb) process,
 * so commands executed through it run with shell privileges.
 */
interface IShellService {
    /** Reserved transaction code used by Shizuku to destroy the service. */
    void destroy() = 16777114;

    /** Runs `sh -c command`. Returns "<exitCode>\n<combined output>". */
    String exec(String command) = 1;

    /** Streams [source] into [destPath]. Returns "<exitCode>\n<message>". */
    String copyToDevice(in ParcelFileDescriptor source, String destPath) = 2;
}

```

## `app/src/main/java/com/playstamp/rootinstaller/MainActivity.kt`

```kotlin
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

```

## `app/src/main/java/com/playstamp/rootinstaller/RootInstallerApp.kt`

```kotlin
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

```

## `app/src/main/java/com/playstamp/rootinstaller/core/InstallEngine.kt`

```kotlin
package com.playstamp.rootinstaller.core

import com.playstamp.rootinstaller.data.AppSettings
import com.playstamp.rootinstaller.data.InstallMethod
import com.playstamp.rootinstaller.data.InstallResult
import com.playstamp.rootinstaller.data.InstalledApp
import com.playstamp.rootinstaller.data.ParsedPackage
import com.playstamp.rootinstaller.data.StagedFile
import com.playstamp.rootinstaller.data.humanSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

typealias Logger = (String) -> Unit

/**
 * Session-based installer: install-create -> install-write (per split) -> install-commit,
 * with install-abandon on failure, then verifies the installer with `pm list packages -i`.
 */
class InstallEngine(private val backendFor: (InstallMethod) -> ShellBackend) {

    private val remoteRoot = "/data/local/tmp/rootinstaller"

    suspend fun install(pkg: ParsedPackage, settings: AppSettings, log: Logger): InstallResult =
        withContext(Dispatchers.IO) {
            val backend = backendFor(settings.method)
            val remoteDir = "$remoteRoot/${UUID.randomUUID()}"
            try {
                log("Method: ${settings.method.name.lowercase()} · staging in $remoteDir")
                backend.must("mkdir -p ${shellQuote(remoteDir)}", "create staging directory")

                val staged = pkg.splits.map { split ->
                    val dest = "$remoteDir/${split.name}"
                    log("Staging ${split.name} (${split.size.humanSize()})")
                    val r = backend.copyToDevice(split.file, dest)
                    if (!r.success) throw InstallFailure("copy ${split.name} failed: ${r.output}")
                    StagedFile(split.name, dest, split.size)
                }
                val stagedObbs = pkg.obbs.map { obb ->
                    val dest = "$remoteDir/obb/${obb.name}"
                    log("Staging OBB ${obb.name}")
                    val r = backend.copyToDevice(obb.file, dest)
                    if (!r.success) throw InstallFailure("copy ${obb.name} failed: ${r.output}")
                    StagedFile(obb.name, dest, obb.size)
                }

                if (settings.uninstallFirst) {
                    log("Uninstalling ${pkg.packageName} first…")
                    val r = backend.exec("pm uninstall ${shellQuote(pkg.packageName)}")
                    log(if (r.output.isBlank()) "pm uninstall exit ${r.code}" else r.output)
                }

                val result = commitSession(backend, pkg.packageName, staged, settings, forceReplace = false, log = log)
                if (result.success && stagedObbs.isNotEmpty()) copyObbs(backend, pkg.packageName, stagedObbs, log)
                result
            } catch (e: InstallFailure) {
                log("Error: ${e.message}")
                InstallResult(false, e.message.orEmpty(), null, false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Error: ${e.message}")
                InstallResult(false, e.message ?: e.javaClass.simpleName, null, false)
            } finally {
                runCatching { backend.exec("rm -rf ${shellQuote(remoteDir)}") }
            }
        }

    /** Re-installs the app currently on the device through the configured installer. */
    suspend fun reinstall(packageName: String, settings: AppSettings, log: Logger): InstallResult =
        withContext(Dispatchers.IO) {
            val backend = backendFor(settings.method)
            try {
                val paths = backend.exec("pm path ${shellQuote(packageName)}").output.lines()
                    .filter { it.startsWith("package:") }
                    .map { it.removePrefix("package:").trim() }
                if (paths.isEmpty()) throw InstallFailure("pm path returned no APKs for $packageName")
                log("Found ${paths.size} APK(s) on device")
                val files = paths.map { path ->
                    val size = backend.exec("wc -c < ${shellQuote(path)}").output.trim().toLongOrNull()
                        ?: throw InstallFailure("cannot read size of $path")
                    StagedFile(path.substringAfterLast('/'), path, size)
                }
                commitSession(backend, packageName, files, settings, forceReplace = true, log = log)
            } catch (e: InstallFailure) {
                log("Error: ${e.message}")
                InstallResult(false, e.message.orEmpty(), null, false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("Error: ${e.message}")
                InstallResult(false, e.message ?: e.javaClass.simpleName, null, false)
            }
        }

    suspend fun uninstall(packageName: String, method: InstallMethod, log: Logger): InstallResult =
        withContext(Dispatchers.IO) {
            val backend = backendFor(method)
            log("pm uninstall $packageName")
            val r = backend.exec("pm uninstall ${shellQuote(packageName)}")
            val ok = r.output.contains("Success")
            log(r.output.ifBlank { "exit ${r.code}" })
            InstallResult(
                success = ok,
                message = if (ok) "Uninstalled $packageName" else "Uninstall failed: ${r.output}",
                installerReported = null,
                installerMatches = false,
            )
        }

    /** Lists third-party packages with their recorded installer. */
    suspend fun listThirdParty(method: InstallMethod): List<InstalledApp> = withContext(Dispatchers.IO) {
        val r = backendFor(method).exec("pm list packages -3 -i")
        if (!r.success) throw IllegalStateException("pm list packages failed: ${r.output}")
        parsePackageLines(r.output).map { (pkg, installer) -> InstalledApp(pkg, installer) }
    }

    private suspend fun commitSession(
        backend: ShellBackend,
        packageName: String,
        files: List<StagedFile>,
        settings: AppSettings,
        forceReplace: Boolean,
        log: Logger,
    ): InstallResult {
        val installer = settings.installerOrNull
        val flags = buildList {
            if (settings.replaceExisting || forceReplace) add("-r")
            if (settings.allowDowngrade) add("-d")
            if (settings.grantAllPermissions) add("-g")
        }
        val installerArg = installer?.let { " -i ${shellQuote(it)}" } ?: ""
        val userArg = if (settings.installForAllUsers) " --user all" else ""
        val createCmd = "pm install-create$installerArg$userArg ${flags.joinToString(" ")}".trimEnd()

        log("Creating session with installer=${installer ?: "none"}")
        val create = backend.exec(createCmd)
        val sessionId = SESSION_ID.find(create.output)?.groupValues?.get(1)
            ?: throw InstallFailure("install-create failed: ${create.output.ifBlank { "exit ${create.code}" }}")
        log("Session $sessionId created")

        try {
            for (file in files) {
                log("pm install-write ${file.name}")
                val r = backend.exec(
                    "pm install-write -S ${file.size} $sessionId ${shellQuote(file.name)} ${shellQuote(file.path)}"
                )
                if (!r.output.contains("Success")) {
                    throw InstallFailure("install-write ${file.name} failed: ${r.output.ifBlank { "exit ${r.code}" }}")
                }
            }
            log("Committing session $sessionId")
            val commit = backend.exec("pm install-commit $sessionId")
            if (!commit.output.contains("Success")) {
                throw InstallFailure("install-commit failed: ${commit.output.ifBlank { "exit ${commit.code}" }}")
            }
            log("Commit succeeded")
        } catch (e: InstallFailure) {
            log("Abandoning session $sessionId")
            val ab = backend.exec("pm install-abandon $sessionId")
            if (ab.output.isNotBlank()) log(ab.output)
            throw e
        }

        log("Verifying installer with pm list packages -i")
        val verify = backend.exec("pm list packages -i ${shellQuote(packageName)}")
        val reported = parsePackageLines(verify.output).firstOrNull { it.first == packageName }?.second
        val matches = reported == installer
        log("installer=${reported ?: "null"} (expected ${installer ?: "null"})")
        val message = if (matches) {
            "Installed $packageName via ${installer ?: "no installer"}"
        } else {
            "Installed $packageName, but installer is ${reported ?: "null"} instead of ${installer ?: "null"}"
        }
        return InstallResult(true, message, reported, matches)
    }

    private suspend fun copyObbs(backend: ShellBackend, packageName: String, obbs: List<StagedFile>, log: Logger) {
        val target = "/sdcard/Android/obb/$packageName"
        for (obb in obbs) {
            log("Copying ${obb.name} → $target/")
            val r = backend.exec(
                "mkdir -p ${shellQuote(target)} && cp ${shellQuote(obb.path)} ${shellQuote("$target/${obb.name}")} " +
                    "&& chmod 644 ${shellQuote("$target/${obb.name}")}"
            )
            if (!r.success) log("Warning: OBB copy failed: ${r.output}")
        }
    }

    private suspend fun ShellBackend.must(command: String, what: String): ExecResult {
        val r = exec(command)
        if (!r.success) throw InstallFailure("$what failed: ${r.output.ifBlank { "exit ${r.code}" }}")
        return r
    }

    private class InstallFailure(message: String) : Exception(message)

    private companion object {
        val SESSION_ID = Regex("""\[(\d+)\]""")
        val PACKAGE_LINE = Regex("""package:(\S+)(?:\s+installer=(\S+))?""")

        /** Parses `pm list packages -i` output into (package, installer?) pairs. "null" maps to null. */
        fun parsePackageLines(output: String): List<Pair<String, String?>> =
            PACKAGE_LINE.findAll(output).map { m ->
                val installer = m.groupValues[2].takeIf { it.isNotEmpty() && it != "null" }
                m.groupValues[1] to installer
            }.toList()
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/core/PackageInspector.kt`

```kotlin
package com.playstamp.rootinstaller.core

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import com.playstamp.rootinstaller.data.ObbFile
import com.playstamp.rootinstaller.data.PackageKind
import com.playstamp.rootinstaller.data.ParsedPackage
import com.playstamp.rootinstaller.data.SplitFile
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Copies a picked file into the app cache and turns it into a [ParsedPackage]:
 * single APKs, or XAPK / APKS / APKM bundles that are unpacked into base + split APKs and OBB files.
 */
class PackageInspector(private val context: Context) {

    private val stagingRoot: File get() = File(context.cacheDir, "staging")

    fun clearStaging() {
        stagingRoot.deleteRecursively()
    }

    fun parse(uri: Uri, onStatus: (String) -> Unit): ParsedPackage {
        val displayName = queryDisplayName(uri)
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val kind = PackageKind.entries.firstOrNull { it.name.lowercase() == ext }
            ?: throw IllegalArgumentException("Unsupported file \"$displayName\". Use .apk, .xapk, .apks or .apkm")

        val staging = File(stagingRoot, UUID.randomUUID().toString()).apply { mkdirs() }
        try {
            val archive = File(staging, "source.$ext")
            onStatus("Copying $displayName to app cache…")
            context.contentResolver.openInputStream(uri)?.use { input ->
                archive.outputStream().use { output -> input.copyTo(output, 1 shl 16) }
            } ?: throw IllegalStateException("Cannot open the selected file")

            return if (kind == PackageKind.APK) {
                parseSingleApk(archive, staging, displayName)
            } else {
                parseBundle(archive, staging, kind, displayName, onStatus)
            }
        } catch (e: Throwable) {
            staging.deleteRecursively()
            throw e
        }
    }

    private fun parseSingleApk(archive: File, staging: File, displayName: String): ParsedPackage {
        val base = File(staging, "base.apk")
        archive.renameTo(base)
        val info = readApkInfo(base)
        return ParsedPackage(
            kind = PackageKind.APK,
            displayName = displayName,
            label = info.label,
            packageName = info.packageName,
            versionName = info.versionName,
            versionCode = info.versionCode,
            icon = info.icon,
            splits = listOf(SplitFile("base.apk", base, base.length())),
            obbs = emptyList(),
            stagingDir = staging,
        )
    }

    private fun parseBundle(
        archive: File,
        staging: File,
        kind: PackageKind,
        displayName: String,
        onStatus: (String) -> Unit,
    ): ParsedPackage {
        onStatus("Extracting ${kind.name} bundle…")
        val apkDir = File(staging, "apk").apply { mkdirs() }
        val obbDir = File(staging, "obb").apply { mkdirs() }

        val extracted = ZipFile(archive).use { zip ->
            val entries = java.util.Collections.list(zip.entries()).filter { !it.isDirectory }
            val meta = entries
                .firstOrNull { it.name.substringAfterLast('/').lowercase() in META_FILES }
                ?.let { runCatching { JSONObject(zip.readText(it)) }.getOrNull() }

            val apkEntries = entries.filter { it.name.endsWith(".apk", ignoreCase = true) }
            val declared = meta?.optJSONArray("split_apks")
            val fromManifest: List<Pair<ZipEntry, String?>> = if (declared != null && declared.length() > 0) {
                (0 until declared.length()).mapNotNull { i ->
                    val obj = declared.optJSONObject(i) ?: return@mapNotNull null
                    val wanted = obj.optString("file").substringAfterLast('/')
                    val entry = apkEntries.firstOrNull { it.name.substringAfterLast('/') == wanted }
                    entry?.let { it to obj.optString("id") }
                }
            } else {
                emptyList()
            }
            // Fall back to every APK in the archive when the manifest lists nothing usable.
            val chosen = fromManifest.ifEmpty { apkEntries.map { it to null } }

            if (chosen.isEmpty()) throw IllegalStateException("No .apk files found inside ${kind.name} archive")

            // Base APK first, so it is the first split written to the session.
            val ordered = chosen.sortedBy { (entry, id) ->
                val name = entry.name.substringAfterLast('/')
                if (id == "base" || name.startsWith("base", ignoreCase = true)) 0 else 1
            }

            val splits = ordered.map { (entry, _) ->
                val name = sanitize(entry.name.substringAfterLast('/'))
                val out = File(apkDir, name)
                zip.extractTo(entry, out)
                SplitFile(name, out, out.length())
            }

            val obbs = entries
                .filter { it.name.startsWith("Android/obb/", ignoreCase = true) && it.name.endsWith(".obb", true) }
                .map { entry ->
                    val name = sanitize(entry.name.substringAfterLast('/'))
                    val out = File(obbDir, name)
                    zip.extractTo(entry, out)
                    ObbFile(name, out, out.length())
                }

            Extracted(splits, obbs, meta)
        }

        onStatus("Reading base APK…")
        val info = readApkInfo(extracted.splits.first().file)
        val metaLabel = extracted.meta?.let { m ->
            listOf("name", "app_name").firstNotNullOfOrNull { key -> m.optString(key).takeIf { it.isNotBlank() } }
        }

        return ParsedPackage(
            kind = kind,
            displayName = displayName,
            label = metaLabel ?: info.label,
            packageName = info.packageName,
            versionName = info.versionName,
            versionCode = info.versionCode,
            icon = info.icon,
            splits = extracted.splits,
            obbs = extracted.obbs,
            stagingDir = staging,
        )
    }

    private data class Extracted(val splits: List<SplitFile>, val obbs: List<ObbFile>, val meta: JSONObject?)

    private data class ApkInfo(
        val packageName: String,
        val label: String,
        val versionName: String?,
        val versionCode: Long,
        val icon: Bitmap?,
    )

    private fun readApkInfo(apk: File): ApkInfo {
        val pm = context.packageManager
        val path = apk.absolutePath
        val pkg = pm.getPackageArchiveInfo(path, PackageManager.GET_META_DATA)
            ?: throw IllegalStateException("Cannot parse ${apk.name} as an Android package")
        val appInfo = pkg.applicationInfo ?: throw IllegalStateException("No application info in ${apk.name}")
        appInfo.sourceDir = path
        appInfo.publicSourceDir = path
        val label = pm.getApplicationLabel(appInfo).toString()
        val icon = runCatching { appInfo.loadIcon(pm).toBitmap(128, 128) }.getOrNull()
        return ApkInfo(
            packageName = pkg.packageName,
            label = label,
            versionName = pkg.versionName,
            versionCode = PackageInfoCompat.getLongVersionCode(pkg),
            icon = icon,
        )
    }

    private fun queryDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.let { return it }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "package.apk"
    }

    private fun ZipFile.readText(entry: ZipEntry): String =
        getInputStream(entry).bufferedReader().use { it.readText() }

    private fun ZipFile.extractTo(entry: ZipEntry, dest: File) {
        getInputStream(entry).use { input -> dest.outputStream().use { input.copyTo(it, 1 shl 16) } }
    }

    private fun sanitize(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private companion object {
        val META_FILES = setOf("manifest.json", "info.json")
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/core/RootBackend.kt`

```kotlin
package com.playstamp.rootinstaller.core

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class RootBackend : ShellBackend {

    /** Returns true if `su` grants root. Triggers the superuser prompt the first time. */
    suspend fun checkAvailable(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            // libsu caches a shell; drop a cached non-root shell so a newly granted su is picked up.
            Shell.getCachedShell()?.takeIf { !it.isRoot }?.close()
            Shell.getShell().isRoot
        }.getOrDefault(false)
    }

    override suspend fun exec(command: String): ExecResult = withContext(Dispatchers.IO) {
        val result = Shell.cmd(command).exec()
        ExecResult(result.code, (result.out + result.err).joinToString("\n").trim())
    }

    override suspend fun copyToDevice(source: File, destPath: String): ExecResult {
        val dir = File(destPath).parent ?: "/"
        return exec(
            "mkdir -p ${shellQuote(dir)} && cp ${shellQuote(source.absolutePath)} ${shellQuote(destPath)} " +
                "&& chmod 644 ${shellQuote(destPath)}"
        )
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/core/ShellBackend.kt`

```kotlin
package com.playstamp.rootinstaller.core

import java.io.File

data class ExecResult(val code: Int, val output: String) {
    val success: Boolean get() = code == 0
}

/**
 * A way to run shell commands with elevated privileges (root `su` or Shizuku's shell).
 */
interface ShellBackend {
    /** Runs a command through `sh -c` with the elevated identity. */
    suspend fun exec(command: String): ExecResult

    /**
     * Copies [source] (a file in this app's cache) to [destPath] on the device so that
     * the elevated shell user can read it. Parent directories are created.
     */
    suspend fun copyToDevice(source: File, destPath: String): ExecResult
}

fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

```

## `app/src/main/java/com/playstamp/rootinstaller/core/ShizukuBackend.kt`

```kotlin
package com.playstamp.rootinstaller.core

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.playstamp.rootinstaller.BuildConfig
import com.playstamp.rootinstaller.data.ShizukuState
import com.playstamp.rootinstaller.shizuku.IShellService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ShizukuBackend(private val context: Context) : ShellBackend {

    companion object {
        const val PERMISSION_REQUEST_CODE = 4217
        private const val BIND_TIMEOUT_MS = 20_000L
    }

    private val _state = MutableStateFlow(ShizukuState.NOT_RUNNING)
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val mutex = Mutex()

    @Volatile
    private var service: IShellService? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refresh() }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        service = null
        refresh()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == PERMISSION_REQUEST_CODE) refresh()
    }

    init {
        // Sticky: the callback fires immediately if Shizuku is already running.
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)
    }

    fun currentState(): ShizukuState = when {
        !Shizuku.pingBinder() -> ShizukuState.NOT_RUNNING
        isGranted() -> ShizukuState.RUNNING
        else -> ShizukuState.PERMISSION_NEEDED
    }

    fun refresh() {
        _state.value = currentState()
    }

    /** Shows Shizuku's permission dialog. Result arrives through the permission listener. */
    fun requestPermission() {
        if (currentState() == ShizukuState.PERMISSION_NEEDED) {
            runCatching { Shizuku.requestPermission(PERMISSION_REQUEST_CODE) }
        }
        refresh()
    }

    private fun isGranted(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (e: Throwable) {
        false
    }

    private suspend fun shellService(): IShellService = mutex.withLock {
        check(Shizuku.pingBinder()) { "Shizuku is not running" }
        check(isGranted()) { "Shizuku permission has not been granted" }
        service?.takeIf { it.asBinder().pingBinder() }
            ?: withTimeout(BIND_TIMEOUT_MS) { bindUserService() }
    }

    private suspend fun bindUserService(): IShellService = suspendCancellableCoroutine { cont ->
        val component = ComponentName(context.packageName, ShizukuShellService::class.java.name)
        val args = Shizuku.UserServiceArgs(component)
            .processNameSuffix("installer")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                if (binder == null) {
                    if (cont.isActive) cont.resumeWithException(IllegalStateException("Shizuku returned no binder"))
                    return
                }
                val svc = IShellService.Stub.asInterface(binder)
                service = svc
                if (cont.isActive) cont.resume(svc)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                service = null
            }
        }

        try {
            Shizuku.bindUserService(args, connection)
        } catch (e: Throwable) {
            if (cont.isActive) cont.resumeWithException(e)
            return@suspendCancellableCoroutine
        }

        cont.invokeOnCancellation {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
        }
    }

    override suspend fun exec(command: String): ExecResult = withContext(Dispatchers.IO) {
        parseResponse(shellService().exec(command))
    }

    override suspend fun copyToDevice(source: File, destPath: String): ExecResult = withContext(Dispatchers.IO) {
        val svc = shellService()
        ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            parseResponse(svc.copyToDevice(pfd, destPath))
        }
    }

    private fun parseResponse(raw: String): ExecResult {
        val idx = raw.indexOf('\n')
        return if (idx >= 0) {
            ExecResult(raw.substring(0, idx).trim().toIntOrNull() ?: -1, raw.substring(idx + 1).trim())
        } else {
            ExecResult(raw.trim().toIntOrNull() ?: -1, "")
        }
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/core/ShizukuShellService.kt`

```kotlin
package com.playstamp.rootinstaller.core

import android.os.ParcelFileDescriptor
import com.playstamp.rootinstaller.shizuku.IShellService
import java.io.File
import java.io.FileOutputStream

/**
 * Started by Shizuku in the shell process (uid 2000). Keep it free of Android Context usage.
 */
class ShizukuShellService : IShellService.Stub() {

    override fun destroy() {
        System.exit(0)
    }

    override fun exec(command: String): String = try {
        val process = ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        "${process.waitFor()}\n$output"
    } catch (e: Exception) {
        "-1\n${e.message}"
    }

    override fun copyToDevice(source: ParcelFileDescriptor, destPath: String): String = try {
        val dest = File(destPath)
        dest.parentFile?.mkdirs()
        ParcelFileDescriptor.AutoCloseInputStream(source).use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        }
        dest.setReadable(true, false)
        "0\nOK"
    } catch (e: Exception) {
        "1\n${e.message}"
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/data/Models.kt`

```kotlin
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

```

## `app/src/main/java/com/playstamp/rootinstaller/data/SettingsRepository.kt`

```kotlin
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

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/components/Components.kt`

```kotlin
package com.playstamp.rootinstaller.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Card at the top of the Install screen: a title line, a status line and an optional action. */
@Composable
fun StatusCard(
    icon: ImageVector,
    title: String,
    ok: Boolean,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ok) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(icon, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.padding(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.FilledTonalButton(onClick = onAction) { Text(actionLabel) }
                    if (secondaryLabel != null && onSecondary != null) {
                        androidx.compose.material3.OutlinedButton(onClick = onSecondary) { Text(secondaryLabel) }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingSwitch(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(96.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/history/HistoryScreen.kt`

```kotlin
package com.playstamp.rootinstaller.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playstamp.rootinstaller.appContainer

@Composable
fun HistoryScreen() {
    val container = appContainer()
    val vm: HistoryViewModel = viewModel(factory = viewModelFactory { initializer { HistoryViewModel(container) } })
    val ui by vm.ui.collectAsStateWithLifecycle()
    var pendingUninstall by remember { mutableStateOf<HistoryItem?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("History", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.refresh() }, enabled = !ui.loading && !ui.busy) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                }
            }
            Text(
                "Third-party apps and the installer package recorded for each.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (ui.loading) {
            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
        }

        ui.error?.let { err ->
            item { Text(err, color = MaterialTheme.colorScheme.error) }
        }

        if (!ui.loading && ui.error == null && ui.items.isEmpty()) {
            item { Text("No third-party apps found.", style = MaterialTheme.typography.bodyLarge) }
        }

        items(ui.items, key = { it.packageName }) { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(item.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        item.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Installer: ${item.installer ?: "none"}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Row(
                        modifier = Modifier.padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { vm.reinstall(item) },
                            enabled = !ui.busy,
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Reinstall")
                        }
                        OutlinedButton(
                            onClick = { pendingUninstall = item },
                            enabled = !ui.busy,
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Uninstall")
                        }
                    }
                }
            }
        }
    }

    pendingUninstall?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingUninstall = null },
            title = { Text("Uninstall ${item.label}?") },
            text = { Text("This removes ${item.packageName} and its data from the device.") },
            confirmButton = {
                Button(onClick = {
                    pendingUninstall = null
                    vm.uninstall(item)
                }) { Text("Uninstall") }
            },
            dismissButton = { TextButton(onClick = { pendingUninstall = null }) { Text("Cancel") } },
        )
    }

    if (ui.operationTitle != null) {
        AlertDialog(
            onDismissRequest = { if (!ui.busy) vm.dismissOperation() },
            title = { Text(ui.operationTitle.orEmpty()) },
            text = {
                Column {
                    if (ui.busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    ui.operationResult?.let { res ->
                        Text(
                            res.message,
                            color = if (res.success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        ui.operationLog.joinToString("\n").ifEmpty { "Working…" },
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            },
            confirmButton = {
                if (!ui.busy) TextButton(onClick = { vm.dismissOperation() }) { Text("Close") }
            },
        )
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/history/HistoryViewModel.kt`

```kotlin
package com.playstamp.rootinstaller.ui.history

import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.playstamp.rootinstaller.AppContainer
import com.playstamp.rootinstaller.core.Logger
import com.playstamp.rootinstaller.data.AppSettings
import com.playstamp.rootinstaller.data.InstallResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryItem(val packageName: String, val label: String, val installer: String?)

data class HistoryUiState(
    val loading: Boolean = false,
    val items: List<HistoryItem> = emptyList(),
    val error: String? = null,
    val busy: Boolean = false,
    val operationTitle: String? = null,
    val operationLog: List<String> = emptyList(),
    val operationResult: InstallResult? = null,
)

class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(HistoryUiState())
    val ui: StateFlow<HistoryUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            try {
                val method = currentSettings().method
                val apps = container.installEngine.listThirdParty(method)
                val items = withContext(Dispatchers.IO) {
                    apps.map { HistoryItem(it.packageName, labelOf(it.packageName), it.installer) }
                        .sortedBy { it.label.lowercase() }
                }
                _ui.update { it.copy(loading = false, items = items) }
            } catch (e: IllegalStateException) {
                _ui.update { it.copy(loading = false, error = e.message ?: "Failed to list packages") }
            }
        }
    }

    fun reinstall(item: HistoryItem) {
        viewModelScope.launch {
            val settings = currentSettings()
            runOperation("Reinstall ${item.packageName}") { log ->
                container.installEngine.reinstall(item.packageName, settings, log)
            }
        }
    }

    fun uninstall(item: HistoryItem) {
        viewModelScope.launch {
            val method = currentSettings().method
            runOperation("Uninstall ${item.packageName}") { log ->
                container.installEngine.uninstall(item.packageName, method, log)
            }
        }
    }

    fun dismissOperation() {
        _ui.update { it.copy(operationTitle = null, operationLog = emptyList(), operationResult = null) }
    }

    private suspend fun runOperation(title: String, block: suspend (Logger) -> InstallResult) {
        _ui.update {
            it.copy(busy = true, operationTitle = title, operationLog = emptyList(), operationResult = null)
        }
        val result = block { line ->
            _ui.update { s -> s.copy(operationLog = s.operationLog + line) }
        }
        _ui.update { it.copy(busy = false, operationResult = result) }
        refresh()
    }

    private suspend fun currentSettings(): AppSettings = container.settingsRepository.settings.first()

    private fun labelOf(packageName: String): String {
        val pm = container.appContext.packageManager
        return try {
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/install/InstallScreen.kt`

```kotlin
package com.playstamp.rootinstaller.ui.install

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playstamp.rootinstaller.appContainer
import com.playstamp.rootinstaller.data.InstallMethod
import com.playstamp.rootinstaller.data.ParsedPackage
import com.playstamp.rootinstaller.data.RootState
import com.playstamp.rootinstaller.data.ShizukuState
import com.playstamp.rootinstaller.data.humanSize
import com.playstamp.rootinstaller.ui.components.InfoRow
import com.playstamp.rootinstaller.ui.components.StatusCard

@Composable
fun InstallScreen() {
    val container = appContainer()
    val vm: InstallViewModel = viewModel(factory = viewModelFactory { initializer { InstallViewModel(container) } })
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val shizuku by vm.shizukuState.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.onFilePicked(uri)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Install", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Method: ${settings.method.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                    "installer: ${settings.installerOrNull ?: "none"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            val rootOk = ui.rootState == RootState.AVAILABLE
            StatusCard(
                icon = Icons.Filled.Security,
                title = "Root: " + when (ui.rootState) {
                    RootState.CHECKING -> "checking…"
                    RootState.AVAILABLE -> "available"
                    RootState.NOT_AVAILABLE -> "not available"
                },
                ok = rootOk || ui.rootState == RootState.CHECKING,
                actionLabel = if (rootOk) null else "Request root",
                onAction = if (rootOk) null else ({ vm.refreshRoot() }),
            )
        }

        item {
            val title = when (shizuku) {
                ShizukuState.RUNNING -> "Shizuku: running"
                ShizukuState.NOT_RUNNING -> "Shizuku: not running"
                ShizukuState.PERMISSION_NEEDED -> "Shizuku: permission needed"
            }
            StatusCard(
                icon = Icons.Filled.Terminal,
                title = title,
                ok = shizuku == ShizukuState.RUNNING,
                actionLabel = when (shizuku) {
                    ShizukuState.RUNNING -> null
                    ShizukuState.PERMISSION_NEEDED -> "Request permission"
                    ShizukuState.NOT_RUNNING -> "Check again"
                },
                onAction = when (shizuku) {
                    ShizukuState.RUNNING -> null
                    ShizukuState.PERMISSION_NEEDED -> ({ vm.requestShizukuPermission() })
                    ShizukuState.NOT_RUNNING -> ({ vm.refreshShizuku() })
                },
            )
        }

        item {
            Button(
                onClick = { picker.launch(arrayOf("*/*")) },
                enabled = !ui.installing && !ui.parsing,
                modifier = Modifier.fillMaxWidth().height(72.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text("Select file", style = MaterialTheme.typography.titleLarge)
            }
            Text(
                "Supports .apk, .xapk, .apks, .apkm",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (ui.parsing) {
            item {
                Column {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(ui.status ?: "Reading file…", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        ui.error?.let { err ->
            item { MessageCard(err, isError = true) }
        }

        ui.pkg?.let { pkg ->
            item { PackageCard(pkg) }
            item {
                Button(
                    onClick = { vm.install() },
                    enabled = !ui.installing,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    if (ui.installing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Installing…")
                    } else {
                        Text("Install", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (ui.installing) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                }
            }
        }

        ui.result?.let { res ->
            item {
                MessageCard(
                    text = buildString {
                        append(res.message)
                        if (res.success) {
                            append("\nInstaller check: ")
                            append(
                                if (res.installerMatches) "installer=${res.installerReported ?: "null"} ✓ verified"
                                else "installer=${res.installerReported ?: "null"} ✗ mismatch"
                            )
                        }
                    },
                    isError = !res.success || !res.installerMatches,
                )
            }
        }

        item {
            Text("Live log", style = MaterialTheme.typography.titleSmall)
            LogBox(ui.log)
        }
    }
}

@Composable
private fun PackageCard(pkg: ParsedPackage) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                pkg.icon?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(pkg.label, style = MaterialTheme.typography.titleLarge)
                    Text(
                        pkg.packageName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            InfoRow("Format", pkg.kind.name)
            InfoRow("Version", "${pkg.versionName ?: "?"} (${pkg.versionCode})")
            InfoRow("Size", pkg.totalSize.humanSize())
            InfoRow("Splits", pkg.splits.size.toString())
            pkg.splits.forEach { split ->
                Text(
                    "• ${split.name}  ·  ${split.size.humanSize()}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            if (pkg.obbs.isNotEmpty()) {
                InfoRow("OBB files", pkg.obbs.size.toString())
                pkg.obbs.forEach { obb ->
                    Text(
                        "• ${obb.name}  ·  ${obb.size.humanSize()}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageCard(text: String, isError: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Icon(
                if (isError) Icons.Filled.Error else Icons.Filled.CheckCircle,
                contentDescription = null,
            )
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun LogBox(lines: List<String>) {
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }
    Card(
        modifier = Modifier.fillMaxWidth().height(220.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(12.dp),
        ) {
            if (lines.isEmpty()) {
                item {
                    Text(
                        "Output of pm commands will appear here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(lines) { line ->
                Text(
                    line,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/install/InstallViewModel.kt`

```kotlin
package com.playstamp.rootinstaller.ui.install

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.playstamp.rootinstaller.AppContainer
import com.playstamp.rootinstaller.data.AppSettings
import com.playstamp.rootinstaller.data.InstallMethod
import com.playstamp.rootinstaller.data.InstallResult
import com.playstamp.rootinstaller.data.ParsedPackage
import com.playstamp.rootinstaller.data.RootState
import com.playstamp.rootinstaller.data.ShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstallUiState(
    val rootState: RootState = RootState.CHECKING,
    val pkg: ParsedPackage? = null,
    val status: String? = null,
    val error: String? = null,
    val parsing: Boolean = false,
    val installing: Boolean = false,
    val log: List<String> = emptyList(),
    val result: InstallResult? = null,
)

class InstallViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(InstallUiState())
    val ui: StateFlow<InstallUiState> = _ui.asStateFlow()

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val shizukuState: StateFlow<ShizukuState> = container.shizukuBackend.state

    init {
        refreshRoot()
        container.shizukuBackend.refresh()
    }

    fun refreshRoot() {
        _ui.update { it.copy(rootState = RootState.CHECKING) }
        viewModelScope.launch {
            val ok = container.rootBackend.checkAvailable()
            _ui.update { it.copy(rootState = if (ok) RootState.AVAILABLE else RootState.NOT_AVAILABLE) }
        }
    }

    fun refreshShizuku() = container.shizukuBackend.refresh()

    fun requestShizukuPermission() = container.shizukuBackend.requestPermission()

    fun onFilePicked(uri: Uri) {
        if (_ui.value.installing) return
        viewModelScope.launch {
            _ui.update {
                it.copy(parsing = true, pkg = null, error = null, result = null, log = emptyList(), status = null)
            }
            try {
                val parsed = withContext(Dispatchers.IO) {
                    container.packageInspector.clearStaging()
                    container.packageInspector.parse(uri) { msg -> _ui.update { s -> s.copy(status = msg) } }
                }
                _ui.update { it.copy(pkg = parsed, parsing = false, status = null) }
            } catch (e: Exception) {
                _ui.update { it.copy(parsing = false, status = null, error = e.message ?: "Failed to read file") }
            }
        }
    }

    fun methodReady(method: InstallMethod): Boolean = when (method) {
        InstallMethod.ROOT -> _ui.value.rootState == RootState.AVAILABLE
        InstallMethod.SHIZUKU -> container.shizukuBackend.state.value == ShizukuState.RUNNING
    }

    fun install() {
        val pkg = _ui.value.pkg ?: return
        if (_ui.value.installing) return
        val s = settings.value
        if (!methodReady(s.method)) {
            _ui.update {
                it.copy(error = if (s.method == InstallMethod.ROOT) "Root is not available" else "Shizuku is not running or permission is missing")
            }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(installing = true, error = null, log = emptyList(), result = null) }
            val result = container.installEngine.install(pkg, s) { line ->
                _ui.update { st -> st.copy(log = st.log + line) }
            }
            if (result.success && s.autoDeleteAfterInstall) {
                withContext(Dispatchers.IO) { pkg.stagingDir.deleteRecursively() }
            }
            _ui.update {
                it.copy(
                    installing = false,
                    result = result,
                    pkg = if (result.success && s.autoDeleteAfterInstall) null else it.pkg,
                )
            }
        }
    }

    fun dismissResult() {
        _ui.update { it.copy(result = null) }
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/navigation/AppNavigation.kt`

```kotlin
package com.playstamp.rootinstaller.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.playstamp.rootinstaller.ui.history.HistoryScreen
import com.playstamp.rootinstaller.ui.install.InstallScreen
import com.playstamp.rootinstaller.ui.settings.SettingsScreen

enum class Screen(val route: String, val label: String, val icon: ImageVector) {
    Install("install", "Install", Icons.Filled.Download),
    History("history", "History", Icons.Filled.History),
    Settings("settings", "Settings", Icons.Filled.Settings),
}

@Composable
fun RootInstallerNavHost() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                Screen.entries.forEach { screen ->
                    NavigationBarItem(
                        selected = currentRoute == screen.route,
                        onClick = {
                            nav.navigate(screen.route) {
                                popUpTo(nav.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Screen.Install.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(Screen.Install.route) { InstallScreen() }
            composable(Screen.History.route) { HistoryScreen() }
            composable(Screen.Settings.route) { SettingsScreen() }
        }
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/settings/SettingsScreen.kt`

```kotlin
package com.playstamp.rootinstaller.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.playstamp.rootinstaller.appContainer
import com.playstamp.rootinstaller.data.AppSettings
import com.playstamp.rootinstaller.data.InstallMethod
import com.playstamp.rootinstaller.data.ThemeMode
import com.playstamp.rootinstaller.ui.components.SettingSwitch

private val INSTALLER_CHIPS = listOf(
    AppSettings.DEFAULT_INSTALLER,
    "com.google.android.packageinstaller",
    AppSettings.NONE_INSTALLER,
)

@Composable
fun SettingsScreen() {
    val container = appContainer()
    val vm: SettingsViewModel = viewModel(factory = viewModelFactory { initializer { SettingsViewModel(container) } })
    val s by vm.settings.collectAsStateWithLifecycle()

    var installerText by remember(s.installerPackage) { mutableStateOf(s.installerPackage) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium) }

        item { SectionTitle("Install method") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InstallMethod.entries.forEach { method ->
                    FilterChip(
                        selected = s.method == method,
                        onClick = { vm.update { it.copy(method = method) } },
                        label = { Text(if (method == InstallMethod.ROOT) "Root (su)" else "Shizuku") },
                    )
                }
            }
        }

        item { SectionTitle("Installer package name") }
        item {
            Text(
                "Recorded as the installer of installed apps (pm install -i). Use \"none\" to omit it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = installerText,
                onValueChange = {
                    installerText = it
                    vm.update { current -> current.copy(installerPackage = it) }
                },
                label = { Text("Installer package") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                INSTALLER_CHIPS.forEach { chip ->
                    FilterChip(
                        selected = s.installerPackage == chip,
                        onClick = {
                            installerText = chip
                            vm.update { it.copy(installerPackage = chip) }
                        },
                        label = { Text(chip) },
                    )
                }
            }
        }

        item { SectionTitle("Install options") }
        item {
            SettingSwitch(
                title = "Replace existing (-r)",
                subtitle = "Keep the app data and replace the installed version.",
                checked = s.replaceExisting,
                onCheckedChange = { v -> vm.update { it.copy(replaceExisting = v) } },
            )
        }
        item {
            SettingSwitch(
                title = "Allow downgrade (-d)",
                checked = s.allowDowngrade,
                onCheckedChange = { v -> vm.update { it.copy(allowDowngrade = v) } },
            )
        }
        item {
            SettingSwitch(
                title = "Grant all permissions (-g)",
                checked = s.grantAllPermissions,
                onCheckedChange = { v -> vm.update { it.copy(grantAllPermissions = v) } },
            )
        }
        item {
            SettingSwitch(
                title = "Install for all users",
                subtitle = "Adds --user all to install-create.",
                checked = s.installForAllUsers,
                onCheckedChange = { v -> vm.update { it.copy(installForAllUsers = v) } },
            )
        }
        item {
            SettingSwitch(
                title = "Uninstall first",
                subtitle = "Runs pm uninstall before install so the installer is set fresh. Removes app data.",
                checked = s.uninstallFirst,
                onCheckedChange = { v -> vm.update { it.copy(uninstallFirst = v) } },
            )
        }
        item {
            SettingSwitch(
                title = "Auto-delete APK after install",
                subtitle = "Removes the local copy and the device staging files after a successful install.",
                checked = s.autoDeleteAfterInstall,
                onCheckedChange = { v -> vm.update { it.copy(autoDeleteAfterInstall = v) } },
            )
        }

        item { SectionTitle("Appearance") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = s.themeMode == mode,
                        onClick = { vm.update { it.copy(themeMode = mode) } },
                        label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
        }
        item {
            SettingSwitch(
                title = "AMOLED black",
                subtitle = "Pure black backgrounds in dark theme.",
                checked = s.amoled,
                onCheckedChange = { v -> vm.update { it.copy(amoled = v) } },
            )
        }
        item {
            SettingSwitch(
                title = "Dynamic color",
                subtitle = "Material You wallpaper colors on Android 12+. Otherwise a fallback palette is used.",
                checked = s.dynamicColor,
                onCheckedChange = { v -> vm.update { it.copy(dynamicColor = v) } },
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column(Modifier.padding(top = 16.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/settings/SettingsViewModel.kt`

```kotlin
package com.playstamp.rootinstaller.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.playstamp.rootinstaller.AppContainer
import com.playstamp.rootinstaller.data.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { container.settingsRepository.update(transform) }
    }
}

```

## `app/src/main/java/com/playstamp/rootinstaller/ui/theme/Theme.kt`

```kotlin
package com.playstamp.rootinstaller.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.playstamp.rootinstaller.data.ThemeMode

// Fallback palette used on Android 11 and below, or when dynamic color is turned off.
private val FallbackLight = lightColorScheme(
    primary = Color(0xFF3F6A4E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC1EED2),
    onPrimaryContainer = Color(0xFF0C2415),
    secondary = Color(0xFF4F6354),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E8D5),
    onSecondaryContainer = Color(0xFF0D1F12),
    tertiary = Color(0xFF3A6473),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFBEEAFB),
    onTertiaryContainer = Color(0xFF001F29),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FBF3),
    onBackground = Color(0xFF171D19),
    surface = Color(0xFFF5FBF3),
    onSurface = Color(0xFF171D19),
    surfaceVariant = Color(0xFFDCE5DB),
    onSurfaceVariant = Color(0xFF414941),
    outline = Color(0xFF717971),
)

private val FallbackDark = darkColorScheme(
    primary = Color(0xFFA5D2B6),
    onPrimary = Color(0xFF113723),
    primaryContainer = Color(0xFF284E38),
    onPrimaryContainer = Color(0xFFC1EED2),
    secondary = Color(0xFFB6CCBA),
    onSecondary = Color(0xFF223527),
    secondaryContainer = Color(0xFF384B3D),
    onSecondaryContainer = Color(0xFFD2E8D5),
    tertiary = Color(0xFFA2CEDF),
    onTertiary = Color(0xFF033547),
    tertiaryContainer = Color(0xFF1B4C5C),
    onTertiaryContainer = Color(0xFFBEEAFB),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1511),
    onBackground = Color(0xFFDEE4DC),
    surface = Color(0xFF0F1511),
    onSurface = Color(0xFFDEE4DC),
    surfaceVariant = Color(0xFF414941),
    onSurfaceVariant = Color(0xFFC1C9BF),
    outline = Color(0xFF8B938A),
)

@Composable
fun RootInstallerTheme(
    themeMode: ThemeMode,
    amoled: Boolean,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current

    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> FallbackDark
        else -> FallbackLight
    }

    val colorScheme = if (darkTheme && amoled) {
        base.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceDim = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
        )
    } else {
        base
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}

```

## `app/src/main/res/drawable/ic_launcher_foreground.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M48,24h12v30h10l-16,20l-16,-20h10z" />
    <path
        android:fillColor="#7FD1AE"
        android:pathData="M34,74h40v6h-40z" />
</vector>

```

## `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>

```

## `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>

```

## `app/src/main/res/values-night/themes.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.RootInstaller" parent="android:Theme.Material.NoActionBar" />
</resources>

```

## `app/src/main/res/values/colors.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#1B2A4A</color>
</resources>

```

## `app/src/main/res/values/strings.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">RootInstaller</string>
</resources>

```

## `app/src/main/res/values/themes.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.RootInstaller" parent="android:Theme.Material.Light.NoActionBar" />
</resources>

```

## `build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

```

## `gradle.properties`

```text
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official

```

## `gradle/libs.versions.toml`

```toml
[versions]
agp = "8.7.3"
kotlin = "2.0.21"
coreKtx = "1.15.0"
activityCompose = "1.9.3"
lifecycle = "2.8.7"
composeBom = "2024.12.01"
navigationCompose = "2.8.5"
datastore = "1.1.1"
coroutines = "1.9.0"
libsu = "6.0.0"
shizuku = "13.1.5"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
libsu-core = { group = "com.github.topjohnwu.libsu", name = "core", version.ref = "libsu" }
shizuku-api = { group = "dev.rikka.shizuku", name = "api", version.ref = "shizuku" }
shizuku-provider = { group = "dev.rikka.shizuku", name = "provider", version.ref = "shizuku" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }

```

## `settings.gradle.kts`

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // libsu is published under com.github.topjohnwu.libsu via JitPack.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "RootInstaller"
include(":app")

```

