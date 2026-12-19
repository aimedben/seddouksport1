package com.vivid.feature.streaming.storage

import kotlinx.serialization.Serializable

enum class StorageFolder(val dirName: String) {
    TEAMS("Teams"),
    ANIMATIONS("Animations"),
    SCOREBOARD("Scoreboard"),
    MATCHES("Matches"),
    RECORDINGS("Recordings"),
    SETTINGS("Settings"),
    BACKUPS("Backups"),
}

enum class AssetKind {
    TEAM_LOGO,
    ANIMATION,
    SCOREBOARD_TEMPLATE,
    MATCH_DATA,
    RECORDING,
    SETTINGS,
    OTHER,
}

enum class ImportMode {
    MERGE,
    REPLACE,
}

enum class BackupStatus {
    NEVER,
    IN_PROGRESS,
    OK,
    ERROR,
}

@Serializable
data class StoredAsset(
    val id: String,
    val kind: AssetKind,
    val folder: String,
    val fileName: String,
    val relativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val updatedAtMs: Long,
)

@Serializable
data class AssetIndex(
    val assets: List<StoredAsset> = emptyList(),
)

@Serializable
data class BackupManifestEntry(
    val id: String,
    val kind: AssetKind,
    val relativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
)

@Serializable
data class BackupManifest(
    val appName: String = "Sports Live Studio",
    val backupVersion: Int = 1,
    val createdAtMs: Long,
    val teamCount: Int = 0,
    val matchCount: Int = 0,
    val animationCount: Int = 0,
    val assets: List<BackupManifestEntry> = emptyList(),
)

data class StorageSummary(
    val folderPathLabel: String = "Documents/SeddoukSports/",
    val totalBytes: Long = 0L,
    val teamCount: Int = 0,
    val logoCount: Int = 0,
    val animationCount: Int = 0,
    val savedMatchCount: Int = 0,
    val missingAssetCount: Int = 0,
    val lastBackupAtMs: Long? = null,
    val backupStatus: BackupStatus = BackupStatus.NEVER,
    val lastBackupFileName: String? = null,
    val lastBackupError: String? = null,
)

data class BackupIntegrityReport(
    val valid: Boolean,
    val checkedEntries: Int,
    val missingEntries: List<String> = emptyList(),
    val checksumMismatches: List<String> = emptyList(),
    val rejectedPaths: List<String> = emptyList(),
    val skippedSecrets: List<String> = emptyList(),
    val message: String,
)

data class RestoreResult(
    val success: Boolean,
    val restoredCount: Int,
    val skippedCount: Int,
    val missingOrCorrupt: List<String> = emptyList(),
    val message: String,
)

fun formatStorageSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= 1_073_741_824L -> "%.2f Go".format(safe / 1_073_741_824.0)
        safe >= 1_048_576L -> "%.1f Mo".format(safe / 1_048_576.0)
        safe >= 1_024L -> "%.1f Ko".format(safe / 1_024.0)
        else -> "$safe o"
    }
}
