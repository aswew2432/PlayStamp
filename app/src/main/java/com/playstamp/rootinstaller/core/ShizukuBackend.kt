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
