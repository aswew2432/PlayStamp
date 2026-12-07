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
