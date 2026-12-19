package com.vivid.feature.streaming.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the portable local asset hierarchy:
 *   SeddoukSports/
 *     Teams/
 *     Animations/
 *     Scoreboard/
 *     Matches/
 *     Recordings/
 *     Settings/
 *     Backups/
 *
 * Uses app-accessible Documents storage on all Android versions and mirrors user-imported
 * public media assets to Documents/SeddoukSports/ via MediaStore on API 29+ (no legacy
 * WRITE_EXTERNAL_STORAGE permission required). Preserves original bytes/quality, assigns
 * stable IDs, deduplicates by SHA-256 checksum, and handles missing/corrupted files cleanly.
 */
@Singleton
class AssetRepository private constructor(
    private val rootDir: File,
    private val context: Context?,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        rootDir = resolveDefaultRoot(context),
        context = context,
    )

    companion object {
        const val ROOT_FOLDER_NAME = "SeddoukSports"
        const val PUBLIC_RELATIVE_BASE = "Documents/SeddoukSports"
        private const val INDEX_FILE_NAME = "asset_index.json"
        private const val META_FILE_NAME = "storage_meta.json"

        val ALLOWED_LOGO_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")
        val ALLOWED_ANIMATION_EXTENSIONS = setOf("gif", "webp", "mp4", "webm")

        /** Test-friendly constructor operating on an arbitrary directory without Android Context. */
        fun forDirectory(directory: File): AssetRepository = AssetRepository(directory, context = null)

        internal fun resolveDefaultRoot(context: Context): File {
            val externalDocs = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            return File(externalDocs ?: File(context.filesDir, "Documents"), ROOT_FOLDER_NAME)
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun sha256Hex(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buf = ByteArray(8192)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        fun sanitizeFileName(raw: String, fallbackExt: String = "bin"): String {
            val cleaned = raw
                .replace('\\', '_')
                .replace('/', '_')
                .replace(Regex("""[^A-Za-z0-9._-]"""), "_")
                .trim('_', '.')
            if (cleaned.isBlank()) return "asset_${UUID.randomUUID().toString().take(8)}.$fallbackExt"
            return cleaned.take(96)
        }

        fun isSecretPath(relativePath: String): Boolean {
            val lower = relativePath.lowercase()
            return listOf(
                "oauth", "token", "refresh", "stream_key", "streamkey",
                "password", "passwd", "secret", "apikey", "api_key", "credentials",
            ).any { it in lower }
        }
    }

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val lock = Any()
    private val _summary = MutableStateFlow(StorageSummary())
    val summary: StateFlow<StorageSummary> = _summary.asStateFlow()

    private val _assets = MutableStateFlow<List<StoredAsset>>(emptyList())
    val assets: StateFlow<List<StoredAsset>> = _assets.asStateFlow()

    val rootDirectory: File get() = rootDir

    init {
        ensureDirectoryStructure()
        reloadIndex()
    }

    fun folder(storageFolder: StorageFolder): File = File(rootDir, storageFolder.dirName).also {
        if (!it.exists()) it.mkdirs()
    }

    fun ensureDirectoryStructure() {
        synchronized(lock) {
            if (!rootDir.exists()) rootDir.mkdirs()
            StorageFolder.entries.forEach { f ->
                val dir = File(rootDir, f.dirName)
                if (!dir.exists()) dir.mkdirs()
            }
        }
    }

    /**
     * Resolves a stored asset's physical File safely within [rootDir].
     * Returns null if missing or if the path escapes [rootDir].
     */
    fun resolveFile(relativePath: String): File? {
        val candidate = File(rootDir, relativePath)
        val rootCanonical = runCatching { rootDir.canonicalPath }.getOrNull() ?: return null
        val targetCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        if (!targetCanonical.startsWith(rootCanonical + File.separator) && targetCanonical != rootCanonical) {
            return null
        }
        return candidate.takeIf { it.isFile }
    }

    fun findAssetById(assetId: String?): StoredAsset? {
        if (assetId.isNullOrBlank()) return null
        return _assets.value.firstOrNull { it.id == assetId }
    }

    fun resolveAssetFile(assetId: String?): File? {
        val asset = findAssetById(assetId) ?: return null
        return resolveFile(asset.relativePath)
    }

    /**
     * Imports raw bytes preserving original quality. Deduplicates by SHA-256 within the same folder.
     */
    fun storeBytes(
        bytes: ByteArray,
        folder: StorageFolder,
        kind: AssetKind,
        preferredFileName: String,
        mimeType: String,
        preferredId: String? = null,
    ): StoredAsset {
        require(!isSecretPath(preferredFileName)) { "Refusing to store sensitive file in local backup storage" }
        ensureDirectoryStructure()
        val checksum = sha256Hex(bytes)
        synchronized(lock) {
            val current = readIndexLocked().toMutableList()
            // Deduplicate identical binary content inside the same folder
            val existing = current.firstOrNull {
                it.folder == folder.dirName &&
                    it.sha256 == checksum &&
                    resolveFile(it.relativePath) != null
            }
            if (existing != null) {
                return existing
            }
            val safeName = sanitizeFileName(preferredFileName)
            val targetDir = folder(folder)
            var outFile = File(targetDir, safeName)
            if (outFile.exists() && runCatching { sha256Hex(outFile) }.getOrNull() != checksum) {
                val base = outFile.nameWithoutExtension
                val ext = outFile.extension
                val suffix = checksum.take(6)
                outFile = if (ext.isNotBlank()) File(targetDir, "${base}_$suffix.$ext") else File(targetDir, "${base}_$suffix")
            }
            outFile.writeBytes(bytes)
            val relPath = "${folder.dirName}/${outFile.name}"
            val asset = StoredAsset(
                id = preferredId ?: UUID.randomUUID().toString(),
                kind = kind,
                folder = folder.dirName,
                fileName = outFile.name,
                relativePath = relPath,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                sha256 = checksum,
                updatedAtMs = System.currentTimeMillis(),
            )
            current.removeAll { it.id == asset.id || it.relativePath == relPath }
            current.add(asset)
            writeIndexLocked(current)
            mirrorToPublicDocumentsIfPossible(folder, outFile.name, mimeType, bytes)
            _assets.value = current
            refreshSummaryLocked(current)
            return asset
        }
    }

    /** Imports an image or animation selected via Android Photo Picker / SAF URI without broad permissions. */
    suspend fun importFromUri(
        uri: Uri,
        folder: StorageFolder,
        kind: AssetKind,
        preferredFileName: String? = null,
    ): Result<StoredAsset> = withContext(Dispatchers.IO) {
        val ctx = context ?: return@withContext Result.failure(IllegalStateException("Android context unavailable"))
        runCatching {
            val resolver = ctx.contentResolver
            val rawMime = resolver.getType(uri) ?: "application/octet-stream"
            val queriedName = preferredFileName ?: queryDisplayName(ctx, uri)
            val nameExt = queriedName?.substringAfterLast('.', "")?.lowercase().orEmpty()
            val guessedExt = when {
                rawMime.contains("png") -> "png"
                rawMime.contains("webp") -> "webp"
                rawMime.contains("gif") -> "gif"
                rawMime.contains("mp4") -> "mp4"
                rawMime.contains("webm") -> "webm"
                rawMime.contains("jpeg") || rawMime.contains("jpg") -> "jpg"
                nameExt in ALLOWED_LOGO_EXTENSIONS || nameExt in ALLOWED_ANIMATION_EXTENSIONS -> nameExt
                else -> "bin"
            }
            val effectiveMime = when {
                rawMime != "application/octet-stream" && rawMime.isNotBlank() -> rawMime
                guessedExt == "mp4" -> "video/mp4"
                guessedExt == "webm" -> "video/webm"
                guessedExt == "gif" -> "image/gif"
                guessedExt == "webp" -> "image/webp"
                guessedExt == "png" -> "image/png"
                guessedExt == "jpg" -> "image/jpeg"
                else -> rawMime
            }
            if (kind == AssetKind.TEAM_LOGO && guessedExt !in ALLOWED_LOGO_EXTENSIONS) {
                error("Format de logo non supporté ($effectiveMime). Utilisez PNG, JPG, JPEG ou WebP.")
            }
            if (kind == AssetKind.ANIMATION && guessedExt !in ALLOWED_ANIMATION_EXTENSIONS) {
                error("Format d'animation non supporté ($effectiveMime). Utilisez GIF, WebP, MP4 ou WebM.")
            }
            val displayName = queriedName
                ?: "asset_${System.currentTimeMillis()}.$guessedExt"
            val maxBytes = 50L * 1024L * 1024L
            val bytes = resolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        error("Fichier trop volumineux (max 50 Mo pour une animation de transition).")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: error("Impossible de lire le fichier sélectionné")
            storeBytes(bytes, folder, kind, displayName, effectiveMime)
        }
    }

    /** Writes a JSON metadata document directly into the requested folder. */
    fun writeMetadataJson(
        folder: StorageFolder,
        fileName: String,
        jsonContent: String,
        kind: AssetKind,
    ): File {
        require(!isSecretPath(fileName)) { "Refusing to write secret metadata" }
        ensureDirectoryStructure()
        val safeName = sanitizeFileName(fileName, "json")
        val file = File(folder(folder), safeName)
        val bytes = jsonContent.toByteArray(Charsets.UTF_8)
        file.writeBytes(bytes)
        synchronized(lock) {
            val relPath = "${folder.dirName}/${file.name}"
            val checksum = sha256Hex(bytes)
            val current = readIndexLocked().toMutableList()
            val existing = current.firstOrNull { it.relativePath == relPath }
            val entry = StoredAsset(
                id = existing?.id ?: UUID.nameUUIDFromBytes(relPath.toByteArray()).toString(),
                kind = kind,
                folder = folder.dirName,
                fileName = file.name,
                relativePath = relPath,
                mimeType = "application/json",
                sizeBytes = bytes.size.toLong(),
                sha256 = checksum,
                updatedAtMs = System.currentTimeMillis(),
            )
            current.removeAll { it.relativePath == relPath }
            current.add(entry)
            writeIndexLocked(current)
            mirrorToPublicDocumentsIfPossible(folder, file.name, "application/json", bytes)
            _assets.value = current
            refreshSummaryLocked(current)
        }
        return file
    }

    fun readMetadataJson(folder: StorageFolder, fileName: String): String? {
        val safeName = sanitizeFileName(fileName, "json")
        val file = File(folder(folder), safeName)
        return file.takeIf { it.isFile }?.readText(Charsets.UTF_8)
    }

    fun removeAsset(assetId: String): Boolean {
        synchronized(lock) {
            val current = readIndexLocked().toMutableList()
            val removed = current.firstOrNull { it.id == assetId } ?: return false
            resolveFile(removed.relativePath)?.delete()
            current.removeAll { it.id == assetId }
            writeIndexLocked(current)
            _assets.value = current
            refreshSummaryLocked(current)
            return true
        }
    }

    fun listAllFiles(): List<File> {
        ensureDirectoryStructure()
        return StorageFolder.entries.flatMap { storageFolder ->
            if (storageFolder == StorageFolder.BACKUPS) emptyList()
            else folder(storageFolder).walkTopDown().filter { it.isFile }.toList()
        }
    }

    fun updateBackupStatus(
        status: BackupStatus,
        backupFileName: String? = null,
        backupAtMs: Long? = null,
        error: String? = null,
    ) {
        synchronized(lock) {
            val currentMeta = readMetaLocked()
            val next = currentMeta.copy(
                backupStatus = status,
                lastBackupAtMs = backupAtMs ?: currentMeta.lastBackupAtMs,
                lastBackupFileName = backupFileName ?: currentMeta.lastBackupFileName,
                lastBackupError = error,
            )
            writeMetaLocked(next)
            refreshSummaryLocked(_assets.value)
        }
    }

    fun setCounts(teamCount: Int, matchCount: Int) {
        synchronized(lock) {
            val currentMeta = readMetaLocked()
            writeMetaLocked(currentMeta.copy(teamCount = teamCount, matchCount = matchCount))
            refreshSummaryLocked(_assets.value)
        }
    }

    fun clearForReplace() {
        synchronized(lock) {
            StorageFolder.entries.forEach { sf ->
                if (sf != StorageFolder.BACKUPS && sf != StorageFolder.RECORDINGS) {
                    folder(sf).listFiles()?.forEach { it.deleteRecursively() }
                }
            }
            writeIndexLocked(emptyList())
            _assets.value = emptyList()
            refreshSummaryLocked(emptyList())
        }
    }

    fun reloadIndex() {
        synchronized(lock) {
            val indexed = readIndexLocked()
            _assets.value = indexed
            refreshSummaryLocked(indexed)
        }
    }

    private fun refreshSummaryLocked(indexed: List<StoredAsset>) {
        val meta = readMetaLocked()
        val totalBytes = rootDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val logos = indexed.count { it.kind == AssetKind.TEAM_LOGO }
        val animations = indexed.count { it.kind == AssetKind.ANIMATION }
        val missing = indexed.count { resolveFile(it.relativePath) == null }
        val matchFiles = folder(StorageFolder.MATCHES).listFiles { f ->
            f.isFile && f.extension.equals("json", ignoreCase = true)
        }?.size ?: 0
        val teamFiles = folder(StorageFolder.TEAMS).listFiles { f ->
            f.isFile && f.extension.equals("json", ignoreCase = true)
        }?.size ?: 0
        _summary.value = StorageSummary(
            folderPathLabel = "$PUBLIC_RELATIVE_BASE/",
            totalBytes = totalBytes,
            teamCount = maxOf(meta.teamCount, teamFiles),
            logoCount = logos,
            animationCount = animations,
            savedMatchCount = maxOf(meta.matchCount, matchFiles),
            missingAssetCount = missing,
            lastBackupAtMs = meta.lastBackupAtMs,
            backupStatus = meta.backupStatus,
            lastBackupFileName = meta.lastBackupFileName,
            lastBackupError = meta.lastBackupError,
        )
    }

    private fun readIndexLocked(): List<StoredAsset> {
        val file = File(folder(StorageFolder.SETTINGS), INDEX_FILE_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            json.decodeFromString<AssetIndex>(file.readText(Charsets.UTF_8)).assets
        }.getOrElse {
            Timber.w(it, "Corrupted asset index; starting clean view")
            emptyList()
        }
    }

    private fun writeIndexLocked(items: List<StoredAsset>) {
        val file = File(folder(StorageFolder.SETTINGS), INDEX_FILE_NAME)
        file.writeText(json.encodeToString(AssetIndex(items)), Charsets.UTF_8)
    }

    @kotlinx.serialization.Serializable
    private data class StorageMeta(
        val lastBackupAtMs: Long? = null,
        val backupStatus: BackupStatus = BackupStatus.NEVER,
        val lastBackupFileName: String? = null,
        val lastBackupError: String? = null,
        val teamCount: Int = 0,
        val matchCount: Int = 0,
    )

    private fun readMetaLocked(): StorageMeta {
        val file = File(folder(StorageFolder.SETTINGS), META_FILE_NAME)
        if (!file.isFile) return StorageMeta()
        return runCatching {
            json.decodeFromString<StorageMeta>(file.readText(Charsets.UTF_8))
        }.getOrDefault(StorageMeta())
    }

    private fun writeMetaLocked(meta: StorageMeta) {
        val file = File(folder(StorageFolder.SETTINGS), META_FILE_NAME)
        file.writeText(json.encodeToString(meta), Charsets.UTF_8)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    /** Best-effort mirror to shared Documents/SeddoukSports/ on Android 10+ via MediaStore (zero permissions). */
    private fun mirrorToPublicDocumentsIfPossible(
        folder: StorageFolder,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
    ) {
        val ctx = context ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        runCatching {
            val relPath = "$PUBLIC_RELATIVE_BASE/${folder.dirName}/"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            // Remove existing entry with the same relative path + name to avoid duplicates.
            val selection = "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?"
            ctx.contentResolver.delete(collection, selection, arrayOf(relPath, fileName))
            val itemUri = ctx.contentResolver.insert(collection, values) ?: return
            ctx.contentResolver.openOutputStream(itemUri)?.use { out ->
                out.write(bytes)
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            ctx.contentResolver.update(itemUri, values, null, null)
        }.onFailure {
            Timber.d(it, "MediaStore mirror skipped for %s/%s", folder.dirName, fileName)
        }
    }
}
