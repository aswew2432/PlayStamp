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
import androidx.compose.foundation.layout.weight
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
