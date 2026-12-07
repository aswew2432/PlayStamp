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
