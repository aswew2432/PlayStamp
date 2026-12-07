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
