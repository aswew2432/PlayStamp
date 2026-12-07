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
import androidx.compose.foundation.layout.weight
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
