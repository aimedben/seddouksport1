package com.vivid.feature.streaming.storage

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Creates, verifies, and safely restores portable SeddoukSports ZIP backups containing
 * `manifest.json`, SHA-256 checksums, team logos, custom animations, scoreboard templates,
 * match configurations, match history, and graphics settings.
 *
 * Security invariants:
 * - Never archives OAuth tokens, refresh tokens, stream keys, passwords, or API secrets.
 * - Rejects zip-slip path traversal entries (`..`, leading `/`, backslashes, or canonical escapes).
 * - Enforces entry count and total uncompressed size bounds.
 * - Verifies SHA-256 checksums before declaring a backup intact or restoring.
 */
@Singleton
class BackupManager private constructor(
    private val assetRepository: AssetRepository,
    private val context: Context?,
    @Suppress("UNUSED_PARAMETER") marker: Unit,
) {
    @Inject
    constructor(
        assetRepository: AssetRepository,
        @ApplicationContext context: Context,
    ) : this(assetRepository, context = context, marker = Unit)

    constructor(assetRepository: AssetRepository) : this(assetRepository, context = null, marker = Unit)

    companion object {
        const val MANIFEST_NAME = "manifest.json"
        const val MAX_ZIP_ENTRIES = 1_000
        const val MAX_TOTAL_UNCOMPRESSED_BYTES = 512L * 1024L * 1024L
        const val MAX_SINGLE_ENTRY_BYTES = 128L * 1024L * 1024L
        private val STAMP_FORMAT = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

        /** Rejects absolute paths, parent traversal, backslashes, or empty names. */
        fun isSafeRelativeZipPath(entryName: String): Boolean {
            if (entryName.isBlank()) return false
            if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
            if (entryName.contains('\\') || entryName.contains('\u0000')) return false
            val parts = entryName.split('/')
            if (parts.any { it == ".." || it.isEmpty() || it.contains(':') }) return false
            return true
        }
    }

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Generates a portable backup ZIP inside `SeddoukSports/Backups/` and updates summary status. */
    suspend fun createBackup(
        includeRecordings: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
    ): Result<File> = withContext(Dispatchers.IO) {
        assetRepository.updateBackupStatus(BackupStatus.IN_PROGRESS)
        runCatching {
            val backupDir = assetRepository.folder(StorageFolder.BACKUPS)
            val stamp = STAMP_FORMAT.format(Date(nowMillis))
            val zipFile = File(backupDir, "SeddoukSports_backup_$stamp.zip")
            val entries = mutableListOf<BackupManifestEntry>()
            val indexedByPath = assetRepository.assets.value.associateBy { it.relativePath }

            val candidateFiles = StorageFolder.entries
                .filter { it != StorageFolder.BACKUPS && (includeRecordings || it != StorageFolder.RECORDINGS) }
                .flatMap { sf ->
                    assetRepository.folder(sf).walkTopDown()
                        .filter { it.isFile }
                        .map { sf to it }
                        .toList()
                }

            ZipOutputStream(FileOutputStream(zipFile).buffered()).use { zos ->
                candidateFiles.forEach { (sf, file) ->
                    val relPath = "${sf.dirName}/${file.relativeTo(assetRepository.folder(sf)).path.replace(File.separatorChar, '/')}"
                    if (!isSafeRelativeZipPath(relPath) || AssetRepository.isSecretPath(relPath)) {
                        Timber.w("Skipping unsafe or sensitive path during backup: %s", relPath)
                        return@forEach
                    }
                    val bytes = file.readBytes()
                    val checksum = AssetRepository.sha256Hex(bytes)
                    val meta = indexedByPath[relPath]
                    entries.add(
                        BackupManifestEntry(
                            id = meta?.id ?: relPath,
                            kind = meta?.kind ?: inferKind(sf, file.name),
                            relativePath = relPath,
                            mimeType = meta?.mimeType ?: inferMime(file.name),
                            sizeBytes = bytes.size.toLong(),
                            sha256 = checksum,
                        ),
                    )
                    zos.putNextEntry(ZipEntry(relPath))
                    zos.write(bytes)
                    zos.closeEntry()
                }

                val summary = assetRepository.summary.value
                val manifest = BackupManifest(
                    createdAtMs = nowMillis,
                    teamCount = summary.teamCount,
                    matchCount = summary.savedMatchCount,
                    animationCount = entries.count { it.kind == AssetKind.ANIMATION },
                    assets = entries,
                )
                val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry(MANIFEST_NAME))
                zos.write(manifestBytes)
                zos.closeEntry()
            }

            // Retain latest 10 automatic/manual backups so Backups/ never fills storage endlessly
            val backups = backupDir.listFiles { f -> f.isFile && f.extension.equals("zip", true) }
                .orEmpty()
                .sortedByDescending { it.lastModified() }
            backups.drop(10).forEach { it.delete() }

            assetRepository.updateBackupStatus(
                status = BackupStatus.OK,
                backupFileName = zipFile.name,
                backupAtMs = nowMillis,
                error = null,
            )
            zipFile
        }.onFailure { err ->
            assetRepository.updateBackupStatus(
                status = BackupStatus.ERROR,
                error = err.message ?: "Erreur lors de la sauvegarde",
            )
        }
    }

    /** Exports the generated backup ZIP to a user-selected SAF Uri. */
    suspend fun exportBackupToUri(destinationUri: Uri): Result<File> = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext Result.failure(IllegalStateException("Context unavailable"))
        createBackup().mapCatching { zipFile ->
            ctx.contentResolver.openOutputStream(destinationUri)?.use { out ->
                zipFile.inputStream().buffered().use { input -> input.copyTo(out) }
            } ?: error("Impossible d'écrire vers la destination sélectionnée")
            zipFile
        }
    }

    fun latestBackupFile(): File? = assetRepository.folder(StorageFolder.BACKUPS)
        .listFiles { f -> f.isFile && f.extension.equals("zip", true) }
        .orEmpty()
        .maxByOrNull { it.lastModified() }

    /** Validates ZIP structure, path safety, secret exclusion, and SHA-256 checksums without modifying data. */
    suspend fun verifyBackup(zipFile: File): BackupIntegrityReport = withContext(Dispatchers.IO) {
        if (!zipFile.isFile) {
            return@withContext BackupIntegrityReport(
                valid = false,
                checkedEntries = 0,
                message = "Fichier de sauvegarde introuvable.",
            )
        }
        runCatching {
            FileInputStream(zipFile).buffered().use(::verifyStream)
        }.getOrElse { err ->
            BackupIntegrityReport(
                valid = false,
                checkedEntries = 0,
                message = "Archive invalide : ${err.message}",
            )
        }
    }

    suspend fun verifyBackupUri(uri: Uri): BackupIntegrityReport = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext BackupIntegrityReport(false, 0, message = "Contexte indisponible.")
        runCatching {
            ctx.contentResolver.openInputStream(uri)?.buffered()?.use(::verifyStream)
                ?: error("Impossible d'ouvrir le fichier sélectionné")
        }.getOrElse { err ->
            BackupIntegrityReport(false, 0, message = "Archive invalide : ${err.message}")
        }
    }

    private fun verifyStream(input: InputStream): BackupIntegrityReport {
        val checksums = mutableMapOf<String, String>()
        val rejected = mutableListOf<String>()
        val skippedSecrets = mutableListOf<String>()
        var manifestRaw: String? = null
        var entryCount = 0
        var totalBytes = 0L

        ZipInputStream(input).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                entryCount++
                if (entryCount > MAX_ZIP_ENTRIES) {
                    return BackupIntegrityReport(
                        valid = false,
                        checkedEntries = entryCount,
                        message = "Trop de fichiers dans l'archive ($entryCount).",
                    )
                }
                val name = entry.name
                if (!isSafeRelativeZipPath(name)) {
                    rejected.add(name)
                    zis.closeEntry()
                    continue
                }
                if (AssetRepository.isSecretPath(name)) {
                    skippedSecrets.add(name)
                    zis.closeEntry()
                    continue
                }
                val bytes = readBoundedBytes(zis, MAX_SINGLE_ENTRY_BYTES)
                totalBytes += bytes.size
                if (totalBytes > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                    return BackupIntegrityReport(
                        valid = false,
                        checkedEntries = entryCount,
                        message = "Archive trop volumineuse.",
                    )
                }
                if (name == MANIFEST_NAME) {
                    manifestRaw = bytes.toString(Charsets.UTF_8)
                } else {
                    checksums[name] = AssetRepository.sha256Hex(bytes)
                }
                zis.closeEntry()
            }
        }

        val manifest = manifestRaw?.let {
            runCatching { json.decodeFromString<BackupManifest>(it) }.getOrNull()
        } ?: return BackupIntegrityReport(
            valid = false,
            checkedEntries = checksums.size,
            rejectedPaths = rejected,
            skippedSecrets = skippedSecrets,
            message = "manifest.json manquant ou invalide.",
        )

        val missing = mutableListOf<String>()
        val mismatches = mutableListOf<String>()
        manifest.assets.forEach { expected ->
            val actualHash = checksums[expected.relativePath]
            if (actualHash == null) {
                missing.add(expected.relativePath)
            } else if (actualHash != expected.sha256) {
                mismatches.add(expected.relativePath)
            }
        }

        val valid = rejected.isEmpty() && missing.isEmpty() && mismatches.isEmpty()
        val msg = when {
            rejected.isNotEmpty() -> "Chemins dangereux détectés (${rejected.size})."
            mismatches.isNotEmpty() -> "Fichiers altérés détectés (${mismatches.size})."
            missing.isNotEmpty() -> "Fichiers manquants dans la sauvegarde (${missing.size})."
            else -> "Sauvegarde valide (${manifest.assets.size} fichiers vérifiés)."
        }
        return BackupIntegrityReport(
            valid = valid,
            checkedEntries = manifest.assets.size,
            missingEntries = missing,
            checksumMismatches = mismatches,
            rejectedPaths = rejected,
            skippedSecrets = skippedSecrets,
            message = msg,
        )
    }

    /** Restores a backup ZIP safely with either [ImportMode.MERGE] or [ImportMode.REPLACE]. */
    suspend fun restoreBackup(
        zipFile: File,
        mode: ImportMode,
    ): RestoreResult = withContext(Dispatchers.IO) {
        if (!zipFile.isFile) {
            return@withContext RestoreResult(false, 0, 0, message = "Fichier introuvable.")
        }
        val report = verifyBackup(zipFile)
        if (report.rejectedPaths.isNotEmpty()) {
            return@withContext RestoreResult(false, 0, 0, report.rejectedPaths, report.message)
        }
        runCatching {
            FileInputStream(zipFile).buffered().use { restoreStream(it, mode) }
        }.getOrElse { err ->
            RestoreResult(false, 0, 0, message = "Restauration échouée : ${err.message}")
        }
    }

    suspend fun restoreBackupUri(uri: Uri, mode: ImportMode): RestoreResult = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext RestoreResult(false, 0, 0, message = "Contexte indisponible.")
        val report = verifyBackupUri(uri)
        if (report.rejectedPaths.isNotEmpty()) {
            return@withContext RestoreResult(false, 0, 0, report.rejectedPaths, report.message)
        }
        runCatching {
            ctx.contentResolver.openInputStream(uri)?.buffered()?.use { restoreStream(it, mode) }
                ?: error("Impossible d'ouvrir le fichier sélectionné")
        }.getOrElse { err ->
            RestoreResult(false, 0, 0, message = "Restauration échouée : ${err.message}")
        }
    }

    private fun restoreStream(input: InputStream, mode: ImportMode): RestoreResult {
        if (mode == ImportMode.REPLACE) {
            assetRepository.clearForReplace()
        }
        val rootCanonical = assetRepository.rootDirectory.canonicalPath
        var restored = 0
        var skipped = 0
        val errors = mutableListOf<String>()
        var totalBytes = 0L

        val filePayloads = linkedMapOf<String, ByteArray>()
        var manifest: BackupManifest? = null

        ZipInputStream(input).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name
                if (!isSafeRelativeZipPath(name) || AssetRepository.isSecretPath(name)) {
                    skipped++
                    zis.closeEntry()
                    continue
                }
                val bytes = readBoundedBytes(zis, MAX_SINGLE_ENTRY_BYTES)
                totalBytes += bytes.size
                if (totalBytes > MAX_TOTAL_UNCOMPRESSED_BYTES) {
                    return RestoreResult(false, restored, skipped, errors, "Archive trop volumineuse.")
                }
                if (name == MANIFEST_NAME) {
                    manifest = runCatching {
                        json.decodeFromString<BackupManifest>(bytes.toString(Charsets.UTF_8))
                    }.getOrNull()
                } else {
                    filePayloads[name] = bytes
                }
                zis.closeEntry()
            }
        }

        val expectedHashes = manifest?.assets?.associate { it.relativePath to it.sha256 }.orEmpty()
        filePayloads.forEach { (relPath, bytes) ->
            val expectedHash = expectedHashes[relPath]
            if (expectedHash != null && AssetRepository.sha256Hex(bytes) != expectedHash) {
                errors.add("$relPath (checksum invalide)")
                skipped++
                return@forEach
            }
            val dest = File(assetRepository.rootDirectory, relPath)
            val destCanonical = runCatching { dest.canonicalPath }.getOrNull()
            if (destCanonical == null || !destCanonical.startsWith(rootCanonical + File.separator)) {
                errors.add("$relPath (chemin refusé)")
                skipped++
                return@forEach
            }
            dest.parentFile?.mkdirs()
            dest.writeBytes(bytes)
            restored++
        }
        assetRepository.reloadIndex()
        val msg = if (errors.isEmpty()) {
            "$restored fichier(s) restauré(s) avec succès."
        } else {
            "$restored restauré(s), ${errors.size} ignoré(s)."
        }
        return RestoreResult(
            success = restored > 0 || errors.isEmpty(),
            restoredCount = restored,
            skippedCount = skipped,
            missingOrCorrupt = errors,
            message = msg,
        )
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) error("Entrée ZIP trop volumineuse (> $maxBytes octets)")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun inferKind(folder: StorageFolder, fileName: String): AssetKind = when (folder) {
        StorageFolder.TEAMS -> if (fileName.endsWith(".json", true)) AssetKind.OTHER else AssetKind.TEAM_LOGO
        StorageFolder.ANIMATIONS -> AssetKind.ANIMATION
        StorageFolder.SCOREBOARD -> AssetKind.SCOREBOARD_TEMPLATE
        StorageFolder.MATCHES -> AssetKind.MATCH_DATA
        StorageFolder.RECORDINGS -> AssetKind.RECORDING
        StorageFolder.SETTINGS -> AssetKind.SETTINGS
        StorageFolder.BACKUPS -> AssetKind.OTHER
    }

    private fun inferMime(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "json" -> "application/json"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }
}
