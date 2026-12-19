package com.vivid.feature.streaming.ui.studio

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vivid.feature.streaming.match.MatchViewModel
import com.vivid.feature.streaming.storage.BackupStatus
import com.vivid.feature.streaming.storage.ImportMode
import com.vivid.feature.streaming.storage.formatStorageSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Data Management screen for `Documents/SeddoukSports/` portable asset library
 * and verified ZIP backup/restore.
 */
@Composable
fun StudioStorageScreen(
    matchViewModel: MatchViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val summary by matchViewModel.storageSummary.collectAsStateWithLifecycle()
    val integrity by matchViewModel.integrityReport.collectAsStateWithLifecycle()
    val notice by matchViewModel.notice.collectAsStateWithLifecycle()

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var showLocalRestoreDialog by remember { mutableStateOf(false) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) matchViewModel.exportFullBackup(uri)
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
        }
    }

    val verifyZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) matchViewModel.checkLatestBackupIntegrity(uri)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("storage_back")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Retour",
                        tint = StudioColors.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gestion des données",
                        color = StudioColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = summary.folderPathLabel,
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                notice?.let { (message, isError) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isError) StudioColors.ErrorSoft else StudioColors.SuccessSoft,
                        border = BorderStroke(1.dp, if (isError) StudioColors.Error else StudioColors.Success),
                        onClick = matchViewModel::dismissNotice,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = message,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // Storage stats card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = StudioColors.SurfaceCard,
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier.fillMaxWidth().testTag("storage_summary_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Bibliothèque locale", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            val (statusText, statusColor) = when (summary.backupStatus) {
                                BackupStatus.OK -> "Sauvegardé" to StudioColors.Success
                                BackupStatus.IN_PROGRESS -> "En cours…" to StudioColors.Warning
                                BackupStatus.ERROR -> "Erreur" to StudioColors.Error
                                BackupStatus.NEVER -> "Aucune sauvegarde" to StudioColors.TextMuted
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = statusColor.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = statusText,
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Stockage", formatStorageSize(summary.totalBytes), Modifier.weight(1f))
                            StatTile("Équipes", summary.teamCount.toString(), Modifier.weight(1f))
                            StatTile("Logos", summary.logoCount.toString(), Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Animations", summary.animationCount.toString(), Modifier.weight(1f))
                            StatTile("Matchs", summary.savedMatchCount.toString(), Modifier.weight(1f))
                            StatTile(
                                "Manquants",
                                summary.missingAssetCount.toString(),
                                Modifier.weight(1f),
                                valueColor = if (summary.missingAssetCount > 0) StudioColors.Warning else StudioColors.Success,
                            )
                        }

                        val lastDate = summary.lastBackupAtMs?.let {
                            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(Date(it))
                        } ?: "Jamais"
                        Text(
                            text = "Dernière sauvegarde : $lastDate" +
                                (summary.lastBackupFileName?.let { "\nFichier : $it" }.orEmpty()),
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = "Sécurité : les jetons OAuth, clés de stream et mots de passe ne sont jamais inclus dans les sauvegardes.",
                            color = StudioColors.TextMuted,
                            fontSize = 11.sp,
                        )
                    }
                }

                // Actions
                StorageActionButton(
                    icon = Icons.Default.CloudUpload,
                    title = "Exporter la sauvegarde complète",
                    subtitle = "Crée un ZIP portable avec manifest.json et checksums SHA-256",
                    accent = StudioColors.VioletEnd,
                    testTag = "storage_export_backup",
                    onClick = { exportZipLauncher.launch("SeddoukSports_backup.zip") },
                )

                StorageActionButton(
                    icon = Icons.Default.CloudDownload,
                    title = "Importer une sauvegarde ZIP",
                    subtitle = "Transférez vos équipes, logos, templates et matchs depuis un autre téléphone",
                    accent = StudioColors.Success,
                    testTag = "storage_import_backup",
                    onClick = { importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                )

                StorageActionButton(
                    icon = Icons.Default.Restore,
                    title = "Restaurer les données locales",
                    subtitle = "Restaurer à partir de la dernière sauvegarde dans Backups/",
                    accent = StudioColors.Warning,
                    testTag = "storage_restore_data",
                    onClick = { showLocalRestoreDialog = true },
                )

                StorageActionButton(
                    icon = Icons.Default.FolderOpen,
                    title = "Ouvrir le dossier SeddoukSports",
                    subtitle = summary.folderPathLabel,
                    accent = StudioColors.FacebookBlue,
                    testTag = "storage_open_folder",
                    onClick = {
                        runCatching {
                            val docsUri = DocumentsContract.buildRootUri(
                                "com.android.externalstorage.documents",
                                "primary",
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(docsUri, DocumentsContract.Document.MIME_TYPE_DIR)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(intent)
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
                            }
                        }
                    },
                )

                StorageActionButton(
                    icon = Icons.Default.VerifiedUser,
                    title = "Vérifier l'intégrité de la sauvegarde",
                    subtitle = "Contrôle les checksums SHA-256 et détecte les chemins invalides",
                    accent = StudioColors.TikTokCyan,
                    testTag = "storage_check_integrity",
                    onClick = { verifyZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                )

                // Folder structure overview
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StudioColors.SurfaceCardAlt,
                    border = BorderStroke(1.dp, StudioColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Structure du dossier", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            text = "Documents/SeddoukSports/\n• Teams/  • Animations/  • Scoreboard/\n• Matches/  • Recordings/  • Settings/  • Backups/",
                            color = StudioColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Restore Mode Dialog (URI import)
    pendingRestoreUri?.let { uri ->
        RestoreModeDialog(
            title = "Importer la sauvegarde",
            onDismiss = { pendingRestoreUri = null },
            onMerge = {
                matchViewModel.restoreFromBackup(uri, ImportMode.MERGE)
                pendingRestoreUri = null
            },
            onReplace = {
                matchViewModel.restoreFromBackup(uri, ImportMode.REPLACE)
                pendingRestoreUri = null
            },
        )
    }

    // Restore Mode Dialog (local latest backup)
    if (showLocalRestoreDialog) {
        RestoreModeDialog(
            title = "Restaurer la sauvegarde locale",
            onDismiss = { showLocalRestoreDialog = false },
            onMerge = {
                matchViewModel.restoreLatestLocalBackup(ImportMode.MERGE)
                showLocalRestoreDialog = false
            },
            onReplace = {
                matchViewModel.restoreLatestLocalBackup(ImportMode.REPLACE)
                showLocalRestoreDialog = false
            },
        )
    }

    // Integrity report dialog
    integrity?.let { report ->
        AlertDialog(
            onDismissRequest = matchViewModel::dismissIntegrityReport,
            containerColor = StudioColors.SurfaceCard,
            titleContentColor = StudioColors.TextPrimary,
            textContentColor = StudioColors.TextSecondary,
            icon = {
                Icon(
                    imageVector = if (report.valid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = if (report.valid) StudioColors.Success else StudioColors.Error,
                )
            },
            title = { Text(if (report.valid) "Sauvegarde vérifiée" else "Problème détecté") },
            text = {
                Text(
                    buildString {
                        appendLine(report.message)
                        appendLine("Entrées vérifiées : ${report.checkedEntries}")
                        if (report.missingEntries.isNotEmpty()) appendLine("Manquants : ${report.missingEntries.size}")
                        if (report.checksumMismatches.isNotEmpty()) appendLine("Altérés : ${report.checksumMismatches.size}")
                        if (report.rejectedPaths.isNotEmpty()) appendLine("Chemins bloqués : ${report.rejectedPaths.size}")
                    }.trim(),
                )
            },
            confirmButton = {
                TextButton(onClick = matchViewModel::dismissIntegrityReport) {
                    Text("OK", color = StudioColors.VioletEnd, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.White,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioColors.SurfaceCardAlt,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(2.dp))
            Text(label, color = StudioColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun StorageActionButton(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = StudioColors.SurfaceCard,
        border = BorderStroke(1.dp, StudioColors.Border),
        modifier = Modifier.fillMaxWidth().testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = StudioColors.TextSecondary, fontSize = 11.sp, lineHeight = 15.sp)
            }
        }
    }
}

@Composable
private fun RestoreModeDialog(
    title: String,
    onDismiss: () -> Unit,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Text("Souhaitez-vous fusionner cette sauvegarde avec vos données actuelles ou remplacer les données existantes ?")
        },
        confirmButton = {
            TextButton(onClick = onMerge) {
                Text("Fusionner", color = StudioColors.Success, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReplace) {
                    Text("Remplacer", color = StudioColors.Error, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss) {
                    Text("Annuler", color = StudioColors.TextSecondary)
                }
            }
        },
    )
}
