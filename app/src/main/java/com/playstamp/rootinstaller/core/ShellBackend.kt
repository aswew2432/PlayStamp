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
