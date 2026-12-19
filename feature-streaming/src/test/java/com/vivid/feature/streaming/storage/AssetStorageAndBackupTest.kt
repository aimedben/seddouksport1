package com.vivid.feature.streaming.storage

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class AssetStorageAndBackupTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun ensureDirectoryStructure_createsAllSeddoukSportsFolders() {
        val root = File(tempFolder.root, "SeddoukSports")
        val repo = AssetRepository.forDirectory(root)
        repo.ensureDirectoryStructure()

        StorageFolder.entries.forEach { folder ->
            assertTrue("Expected folder ${folder.dirName} to exist", File(root, folder.dirName).isDirectory)
        }
    }

    @Test
    fun storeBytes_deduplicatesIdenticalContentBySha256() {
        val root = File(tempFolder.root, "SeddoukSports")
        val repo = AssetRepository.forDirectory(root)
        val payload = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)

        val first = repo.storeBytes(
            bytes = payload,
            folder = StorageFolder.TEAMS,
            kind = AssetKind.TEAM_LOGO,
            preferredFileName = "seddouk.png",
            mimeType = "image/png",
        )
        val second = repo.storeBytes(
            bytes = payload,
            folder = StorageFolder.TEAMS,
            kind = AssetKind.TEAM_LOGO,
            preferredFileName = "seddouk_copy.png",
            mimeType = "image/png",
        )

        assertEquals(first.id, second.id)
        assertEquals(first.sha256, second.sha256)
        assertEquals(1, repo.assets.value.size)
        val storedFile = repo.resolveFile(first.relativePath)
        assertNotNull(storedFile)
        assertTrue(payload.contentEquals(storedFile!!.readBytes()))
    }

    @Test
    fun secretPathDetection_blocksTokensKeysAndPasswords() {
        assertTrue(AssetRepository.isSecretPath("Settings/oauth_token.json"))
        assertTrue(AssetRepository.isSecretPath("Settings/stream_key.txt"))
        assertTrue(AssetRepository.isSecretPath("credentials.json"))
        assertTrue(AssetRepository.isSecretPath("api_secret.env"))
        assertFalse(AssetRepository.isSecretPath("Teams/seddouk_fc.png"))
        assertFalse(AssetRepository.isSecretPath("Settings/scoreboard_config.json"))
    }

    @Test
    fun isSafeRelativeZipPath_rejectsTraversalAndAbsolutePaths() {
        assertTrue(BackupManager.isSafeRelativeZipPath("Teams/club.png"))
        assertTrue(BackupManager.isSafeRelativeZipPath("manifest.json"))
        assertFalse(BackupManager.isSafeRelativeZipPath("../escape.png"))
        assertFalse(BackupManager.isSafeRelativeZipPath("Teams/../../evil.txt"))
        assertFalse(BackupManager.isSafeRelativeZipPath("/etc/passwd"))
        assertFalse(BackupManager.isSafeRelativeZipPath("C:\\Windows\\System32\\cmd.exe"))
        assertFalse(BackupManager.isSafeRelativeZipPath("Teams\\club.png"))
        assertFalse(BackupManager.isSafeRelativeZipPath(""))
    }

    @Test
    fun createAndVerifyBackup_roundTripsManifestAndChecksums() = runTest {
        val root = File(tempFolder.root, "SeddoukSports")
        val repo = AssetRepository.forDirectory(root)
        val manager = BackupManager(repo)

        val logoBytes = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        repo.storeBytes(
            bytes = logoBytes,
            folder = StorageFolder.TEAMS,
            kind = AssetKind.TEAM_LOGO,
            preferredFileName = "home_logo.png",
            mimeType = "image/png",
        )
        repo.writeMetadataJson(
            StorageFolder.SETTINGS,
            "scoreboard.json",
            """{"template":"BROADCAST_PRO"}""",
            AssetKind.SCOREBOARD_TEMPLATE,
        )

        // Drop a secret file directly into Settings/ to ensure backup skips it
        File(repo.folder(StorageFolder.SETTINGS), "oauth_token.json").writeText("""{"token":"SECRET"}""")

        val zipResult = manager.createBackup(includeRecordings = false, nowMillis = 1_700_000_000_000L)
        assertTrue(zipResult.isSuccess)
        val zipFile = zipResult.getOrThrow()

        val report = manager.verifyBackup(zipFile)
        assertTrue("Expected valid backup report: ${report.message}", report.valid)
        assertTrue(report.checkedEntries >= 2)
        assertEquals(0, report.checksumMismatches.size)
        assertEquals(0, report.missingEntries.size)
    }

    @Test
    fun verifyBackup_rejectsZipSlipEntry() = runTest {
        val root = File(tempFolder.root, "SeddoukSports")
        val repo = AssetRepository.forDirectory(root)
        val manager = BackupManager(repo)

        val evilZip = File(tempFolder.root, "evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../outside.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
        }

        val report = manager.verifyBackup(evilZip)
        assertFalse(report.valid)
        assertTrue(report.rejectedPaths.isNotEmpty())
    }

    @Test
    fun restoreBackup_mergeVsReplaceBehavior() = runTest {
        val sourceRoot = File(tempFolder.root, "Source")
        val sourceRepo = AssetRepository.forDirectory(sourceRoot)
        val sourceManager = BackupManager(sourceRepo)

        sourceRepo.storeBytes(
            bytes = byteArrayOf(10, 20, 30, 40),
            folder = StorageFolder.TEAMS,
            kind = AssetKind.TEAM_LOGO,
            preferredFileName = "backup_team.png",
            mimeType = "image/png",
        )
        val zipFile = sourceManager.createBackup().getOrThrow()

        val targetRoot = File(tempFolder.root, "Target")
        val targetRepo = AssetRepository.forDirectory(targetRoot)
        val targetManager = BackupManager(targetRepo)

        targetRepo.storeBytes(
            bytes = byteArrayOf(99, 98, 97, 96),
            folder = StorageFolder.TEAMS,
            kind = AssetKind.TEAM_LOGO,
            preferredFileName = "local_only.png",
            mimeType = "image/png",
        )

        // MERGE keeps local_only.png and adds backup_team.png
        val mergeRes = targetManager.restoreBackup(zipFile, ImportMode.MERGE)
        assertTrue(mergeRes.success)
        assertTrue(File(targetRepo.folder(StorageFolder.TEAMS), "local_only.png").exists())
        assertTrue(File(targetRepo.folder(StorageFolder.TEAMS), "backup_team.png").exists())

        // REPLACE removes local_only.png and restores only backup contents
        val replaceRes = targetManager.restoreBackup(zipFile, ImportMode.REPLACE)
        assertTrue(replaceRes.success)
        assertFalse(File(targetRepo.folder(StorageFolder.TEAMS), "local_only.png").exists())
        assertTrue(File(targetRepo.folder(StorageFolder.TEAMS), "backup_team.png").exists())
    }
}
