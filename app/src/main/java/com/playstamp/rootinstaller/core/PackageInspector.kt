package com.playstamp.rootinstaller.core

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.graphics.drawable.toBitmap
import com.playstamp.rootinstaller.data.ObbFile
import com.playstamp.rootinstaller.data.PackageKind
import com.playstamp.rootinstaller.data.ParsedPackage
import com.playstamp.rootinstaller.data.SplitFile
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Copies a picked file into the app cache and turns it into a [ParsedPackage]:
 * single APKs, or XAPK / APKS / APKM bundles that are unpacked into base + split APKs and OBB files.
 */
class PackageInspector(private val context: Context) {

    private val stagingRoot: File get() = File(context.cacheDir, "staging")

    fun clearStaging() {
        stagingRoot.deleteRecursively()
    }

    fun parse(uri: Uri, onStatus: (String) -> Unit): ParsedPackage {
        val displayName = queryDisplayName(uri)
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val kind = PackageKind.entries.firstOrNull { it.name.lowercase() == ext }
            ?: throw IllegalArgumentException("Unsupported file \"$displayName\". Use .apk, .xapk, .apks or .apkm")

        val staging = File(stagingRoot, UUID.randomUUID().toString()).apply { mkdirs() }
        try {
            val archive = File(staging, "source.$ext")
            onStatus("Copying $displayName to app cache…")
            context.contentResolver.openInputStream(uri)?.use { input ->
                archive.outputStream().use { output -> input.copyTo(output, 1 shl 16) }
            } ?: throw IllegalStateException("Cannot open the selected file")

            return if (kind == PackageKind.APK) {
                parseSingleApk(archive, staging, displayName)
            } else {
                parseBundle(archive, staging, kind, displayName, onStatus)
            }
        } catch (e: Throwable) {
            staging.deleteRecursively()
            throw e
        }
    }

    private fun parseSingleApk(archive: File, staging: File, displayName: String): ParsedPackage {
        val base = File(staging, "base.apk")
        archive.renameTo(base)
        val info = readApkInfo(base)
        return ParsedPackage(
            kind = PackageKind.APK,
            displayName = displayName,
            label = info.label,
            packageName = info.packageName,
            versionName = info.versionName,
            versionCode = info.versionCode,
            icon = info.icon,
            splits = listOf(SplitFile("base.apk", base, base.length())),
            obbs = emptyList(),
            stagingDir = staging,
        )
    }

    private fun parseBundle(
        archive: File,
        staging: File,
        kind: PackageKind,
        displayName: String,
        onStatus: (String) -> Unit,
    ): ParsedPackage {
        onStatus("Extracting ${kind.name} bundle…")
        val apkDir = File(staging, "apk").apply { mkdirs() }
        val obbDir = File(staging, "obb").apply { mkdirs() }

        val extracted = ZipFile(archive).use { zip ->
            val entries = java.util.Collections.list(zip.entries()).filter { !it.isDirectory }
            val meta = entries
                .firstOrNull { it.name.substringAfterLast('/').lowercase() in META_FILES }
                ?.let { runCatching { JSONObject(zip.readText(it)) }.getOrNull() }

            val apkEntries = entries.filter { it.name.endsWith(".apk", ignoreCase = true) }
            val declared = meta?.optJSONArray("split_apks")
            val fromManifest: List<Pair<ZipEntry, String?>> = if (declared != null && declared.length() > 0) {
                (0 until declared.length()).mapNotNull { i ->
                    val obj = declared.optJSONObject(i) ?: return@mapNotNull null
                    val wanted = obj.optString("file").substringAfterLast('/')
                    val entry = apkEntries.firstOrNull { it.name.substringAfterLast('/') == wanted }
                    entry?.let { it to obj.optString("id") }
                }
            } else {
                emptyList()
            }
            // Fall back to every APK in the archive when the manifest lists nothing usable.
            val chosen = fromManifest.ifEmpty { apkEntries.map { it to null } }

            if (chosen.isEmpty()) throw IllegalStateException("No .apk files found inside ${kind.name} archive")

            // Base APK first, so it is the first split written to the session.
            val ordered = chosen.sortedBy { (entry, id) ->
                val name = entry.name.substringAfterLast('/')
                if (id == "base" || name.startsWith("base", ignoreCase = true)) 0 else 1
            }

            val splits = ordered.map { (entry, _) ->
                val name = sanitize(entry.name.substringAfterLast('/'))
                val out = File(apkDir, name)
                zip.extractTo(entry, out)
                SplitFile(name, out, out.length())
            }

            val obbs = entries
                .filter { it.name.startsWith("Android/obb/", ignoreCase = true) && it.name.endsWith(".obb", true) }
                .map { entry ->
                    val name = sanitize(entry.name.substringAfterLast('/'))
                    val out = File(obbDir, name)
                    zip.extractTo(entry, out)
                    ObbFile(name, out, out.length())
                }

            Extracted(splits, obbs, meta)
        }

        onStatus("Reading base APK…")
        val info = readApkInfo(extracted.splits.first().file)
        val metaLabel = extracted.meta?.let { m ->
            listOf("name", "app_name").firstNotNullOfOrNull { key -> m.optString(key).takeIf { it.isNotBlank() } }
        }

        return ParsedPackage(
            kind = kind,
            displayName = displayName,
            label = metaLabel ?: info.label,
            packageName = info.packageName,
            versionName = info.versionName,
            versionCode = info.versionCode,
            icon = info.icon,
            splits = extracted.splits,
            obbs = extracted.obbs,
            stagingDir = staging,
        )
    }

    private data class Extracted(val splits: List<SplitFile>, val obbs: List<ObbFile>, val meta: JSONObject?)

    private data class ApkInfo(
        val packageName: String,
        val label: String,
        val versionName: String?,
        val versionCode: Long,
        val icon: Bitmap?,
    )

    private fun readApkInfo(apk: File): ApkInfo {
        val pm = context.packageManager
        val path = apk.absolutePath
        val pkg = pm.getPackageArchiveInfo(path, PackageManager.GET_META_DATA)
            ?: throw IllegalStateException("Cannot parse ${apk.name} as an Android package")
        val appInfo = pkg.applicationInfo ?: throw IllegalStateException("No application info in ${apk.name}")
        appInfo.sourceDir = path
        appInfo.publicSourceDir = path
        val label = pm.getApplicationLabel(appInfo).toString()
        val icon = runCatching { appInfo.loadIcon(pm).toBitmap(128, 128) }.getOrNull()
        return ApkInfo(
            packageName = pkg.packageName,
            label = label,
            versionName = pkg.versionName,
            versionCode = PackageInfoCompat.getLongVersionCode(pkg),
            icon = icon,
        )
    }

    private fun queryDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.let { return it }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "package.apk"
    }

    private fun ZipFile.readText(entry: ZipEntry): String =
        getInputStream(entry).bufferedReader().use { it.readText() }

    private fun ZipFile.extractTo(entry: ZipEntry, dest: File) {
        getInputStream(entry).use { input -> dest.outputStream().use { input.copyTo(it, 1 shl 16) } }
    }

    private fun sanitize(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private companion object {
        val META_FILES = setOf("manifest.json", "info.json")
    }
}
