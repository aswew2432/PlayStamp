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
