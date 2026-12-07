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
