package com.playstamp.rootinstaller.core

import com.github.topjohnwu.superuser.Shell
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
