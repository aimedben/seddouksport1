package com.vivid.feature.streaming.ui.studio

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.vivid.core.data.AppOrientation
import com.vivid.core.data.AppSettings
import com.vivid.core.data.EncoderPreset
import com.vivid.core.data.UiMode
import com.vivid.feature.streaming.StreamingEngine
import com.vivid.feature.streaming.StreamingViewModel
import com.vivid.feature.streaming.destinations.BroadcastLifecyclePhase
import com.vivid.feature.streaming.destinations.DestinationConnectionState
import com.vivid.feature.streaming.destinations.DestinationUiState
import com.vivid.feature.streaming.destinations.LiveBroadcastViewModel
import com.vivid.feature.streaming.destinations.LivePlatform
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchViewModel
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.CameraPreviewHost
import com.vivid.feature.streaming.ui.studio.match.MatchControlCenterScreen
import com.vivid.feature.streaming.ui.studio.match.MatchControlTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class StudioPanel {
    CAMERA,
    MATCH,
    WIDGETS,
    LIVE_CHAT,
    STORAGE,
    PLATFORM_SELECTOR,
    LIVE_CONFIG,
    SETTINGS,
}

/**
 * Integrated Sports Live Studio shell uniting the edge-to-edge RootEncoder [CameraPreviewHost],
 * real [LiveBroadcastViewModel] adapters, [MatchViewModel] Match Control Center & rolling replay,
 * harmonized Live Chat & Widgets panels, and SeddoukSports portable asset storage/backup.
 */
@Composable
fun SportsLiveStudioScreen(
    navController: NavController,
    displayRotationDegrees: Int,
    viewModel: StreamingViewModel = hiltViewModel(),
    broadcastViewModel: LiveBroadcastViewModel = hiltViewModel(),
    matchViewModel: MatchViewModel = hiltViewModel(),
    onPreviewFullscreenChange: (Boolean) -> Unit = {},
    chatOverlaySlot: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val engine: StreamingEngine = viewModel.streamingEngine
    val activeSourceKind by engine.activeSourceKind.collectAsStateWithLifecycle()
    val cameraError by engine.cameraErrorUi.collectAsStateWithLifecycle()
    val torchEnabled by engine.torchEnabled.collectAsStateWithLifecycle()
    val zoomRatio by engine.zoomRatio.collectAsStateWithLifecycle()
    val micMuted by engine.micMuted.collectAsStateWithLifecycle()
    val isFrontCamera by engine.isFrontCameraFlow.collectAsStateWithLifecycle()
    val streamStartedAtMs by engine.streamStartedAtMs.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle(AppSettings())

    val destinations by broadcastViewModel.destinations.collectAsStateWithLifecycle()
    val selectedPlatform by broadcastViewModel.selectedPlatform.collectAsStateWithLifecycle()
    val connectingPlatform by broadcastViewModel.connectingPlatform.collectAsStateWithLifecycle()
    val isStarting by broadcastViewModel.isStartingBroadcast.collectAsStateWithLifecycle()
    val isStopping by broadcastViewModel.isStoppingBroadcast.collectAsStateWithLifecycle()
    val activeBroadcast by broadcastViewModel.activeBroadcast.collectAsStateWithLifecycle()
    val lastEndedSummary by broadcastViewModel.lastEndedSummary.collectAsStateWithLifecycle()
    val feedback by broadcastViewModel.feedback.collectAsStateWithLifecycle()
    val pendingGoogleConsent by broadcastViewModel.pendingGoogleConsent.collectAsStateWithLifecycle()
    val pendingBrowserOAuthUrl by broadcastViewModel.pendingBrowserOAuthUrl.collectAsStateWithLifecycle()
    val pendingRtmpPlatform by broadcastViewModel.pendingRtmpConfigPlatform.collectAsStateWithLifecycle()

    val matchState by matchViewModel.state.collectAsStateWithLifecycle()
    val matchNotice by matchViewModel.notice.collectAsStateWithLifecycle()
    val liveMonitorFrame by matchViewModel.overlayController.liveMonitorFrame.collectAsStateWithLifecycle()
    val programMonitorFrame by matchViewModel.overlayController.programMonitorFrame.collectAsStateWithLifecycle()
    val monitorSwapped by matchViewModel.overlayController.monitorSwapped.collectAsStateWithLifecycle()

    var currentPanel by rememberSaveable { mutableStateOf(StudioPanel.CAMERA) }
    var matchInitialTab by rememberSaveable { mutableStateOf(MatchControlTab.EVENTS) }
    var liveOverlayExpanded by rememberSaveable { mutableStateOf(true) }
    var micVolumePercent by rememberSaveable { mutableIntStateOf(80) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var localStatus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    // Camera / Mic runtime permissions
    var cameraGranted by remember { mutableStateOf(hasCameraPermission(context)) }
    val permissionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val camNow = grants[Manifest.permission.CAMERA] == true || hasCameraPermission(context)
        cameraGranted = camNow
        if (camNow) {
            engine.retryCameraInitialization()
            localStatus = "Caméra activée" to false
        } else {
            localStatus = "Autorisez la caméra dans les paramètres" to true
        }
    }

    fun requestCapturePermissions() {
        val needed = buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            permissionsLauncher.launch(needed.toTypedArray())
        } else {
            cameraGranted = true
            engine.retryCameraInitialization()
        }
    }

    val configuration = LocalConfiguration.current
    val currentOrientation = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        AppOrientation.LANDSCAPE
    } else {
        AppOrientation.PORTRAIT
    }

    // Camera lifecycle & orientation sync:
    // - BEFORE live starts: initialize camera ONLY on CAMERA screen; sync default canvas orientation
    //   when rotating while idle; release idle resources when leaving.
    // - DURING active live: NEVER stop camera, encoder, RTMP/RTMPS, match clock, or twist encoder orientation.
    LaunchedEffect(cameraGranted, currentPanel, activeBroadcast?.phase, currentOrientation) {
        val isLive = activeBroadcast != null || engine.isBroadcastActive()
        if (!isLive) {
            engine.syncDefaultCanvasOrientation(currentOrientation)
        }
        if (!cameraGranted) return@LaunchedEffect
        if (isLive || currentPanel == StudioPanel.CAMERA) {
            engine.startIdlePreviewIfReady()
        } else {
            engine.pauseIdlePreview()
        }
    }

    // Refresh permission and preview on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cameraGranted = hasCameraPermission(context)
                val isLive = activeBroadcast != null || engine.isBroadcastActive()
                if (cameraGranted && (isLive || currentPanel == StudioPanel.CAMERA)) {
                    engine.startIdlePreviewIfReady()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Google OAuth IntentSender launcher for YouTube
    val googleConsentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        broadcastViewModel.onGoogleConsentResult(
            resultOk = result.resultCode == Activity.RESULT_OK,
            data = result.data,
        )
    }

    LaunchedEffect(pendingGoogleConsent) {
        val sender = pendingGoogleConsent ?: return@LaunchedEffect
        runCatching {
            googleConsentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }.onFailure {
            broadcastViewModel.consumeGoogleConsent()
            localStatus = "Impossible d'ouvrir l'autorisation Google" to true
        }
    }

    // Browser OAuth launcher for Facebook
    LaunchedEffect(pendingBrowserOAuthUrl) {
        val url = pendingBrowserOAuthUrl ?: return@LaunchedEffect
        broadcastViewModel.consumeBrowserOAuth()
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            localStatus = "Aucun navigateur disponible pour l'authentification" to true
        }
    }

    // Open live config whenever a platform is selected after connect
    LaunchedEffect(selectedPlatform) {
        if (selectedPlatform != null && activeBroadcast == null && lastEndedSummary == null) {
            currentPanel = StudioPanel.LIVE_CONFIG
        }
    }

    // Auto-switch to live overlay when broadcast starts
    LaunchedEffect(activeBroadcast?.phase) {
        val phase = activeBroadcast?.phase
        if (phase != null && phase != BroadcastLifecyclePhase.IDLE && phase != BroadcastLifecyclePhase.ENDED) {
            if (currentPanel == StudioPanel.LIVE_CONFIG || currentPanel == StudioPanel.PLATFORM_SELECTOR) {
                currentPanel = StudioPanel.CAMERA
                liveOverlayExpanded = true
            }
        }
    }

    // Auto-clear transient feedback messages
    LaunchedEffect(feedback?.id) {
        val current = feedback ?: return@LaunchedEffect
        localStatus = current.message to current.isError
        delay(3500L)
        if (localStatus?.first == current.message) localStatus = null
    }
    LaunchedEffect(matchNotice) {
        val current = matchNotice ?: return@LaunchedEffect
        localStatus = current
        delay(3000L)
        if (localStatus == current) localStatus = null
        matchViewModel.dismissNotice()
    }
    LaunchedEffect(localStatus?.first) {
        if (localStatus == null) return@LaunchedEffect
        val shown = localStatus
        delay(3500L)
        if (localStatus == shown) localStatus = null
    }

    // Inform MainActivity about fullscreen system bars policy
    LaunchedEffect(currentPanel, activeBroadcast, lastEndedSummary) {
        onPreviewFullscreenChange(currentPanel == StudioPanel.CAMERA && lastEndedSummary == null)
    }

    // Back navigation
    BackHandler(
        enabled = drawerState.isOpen ||
            currentPanel != StudioPanel.CAMERA ||
            lastEndedSummary != null,
    ) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            lastEndedSummary != null -> broadcastViewModel.dismissEndedSummary()
            currentPanel == StudioPanel.LIVE_CONFIG -> {
                broadcastViewModel.clearSelectedPlatform()
                currentPanel = StudioPanel.PLATFORM_SELECTOR
            }
            currentPanel == StudioPanel.STORAGE -> currentPanel = StudioPanel.SETTINGS
            currentPanel != StudioPanel.CAMERA -> currentPanel = StudioPanel.CAMERA
        }
    }

    fun cycleResolution() {
        val next = when (appSettings.encoderPreset) {
            EncoderPreset.HD30 -> EncoderPreset.FHD30
            EncoderPreset.FHD30 -> EncoderPreset.FHD60
            EncoderPreset.FHD60 -> EncoderPreset.HD30
            else -> EncoderPreset.FHD30
        }
        viewModel.updateEncoderPreset(next)
        localStatus = "${if (next == EncoderPreset.HD30) "720p HD" else "1080p Full HD"} • ${next.fps} FPS" to false
    }

    fun cycleFps() {
        val next = when (appSettings.encoderPreset) {
            EncoderPreset.FHD60 -> EncoderPreset.FHD30
            EncoderPreset.FHD30 -> EncoderPreset.FHD60
            else -> EncoderPreset.FHD60
        }
        viewModel.updateEncoderPreset(next)
        localStatus = "${next.fps} FPS sélectionné" to false
    }

    fun cycleZoom() {
        val range = engine.cameraZoomRange()
        val stops = listOf(1.0f, 1.5f, 2.0f, 3.0f)
            .filter { range == null || (it >= range.min && it <= range.max) }
            .ifEmpty { listOf(1.0f) }
        val next = stops.firstOrNull { it > zoomRatio + 0.1f } ?: stops.first()
        engine.setZoomRatio(next)
    }

    fun openMatchTab(tab: MatchControlTab) {
        matchInitialTab = tab
        currentPanel = StudioPanel.MATCH
    }

    fun handleDrawerSelection(item: StudioDrawerItem) {
        scope.launch { drawerState.close() }
        when (item) {
            StudioDrawerItem.CAMERA -> {
                broadcastViewModel.dismissEndedSummary()
                currentPanel = StudioPanel.CAMERA
            }
            StudioDrawerItem.MATCH -> {
                broadcastViewModel.dismissEndedSummary()
                openMatchTab(MatchControlTab.EVENTS)
            }
            StudioDrawerItem.LIVE_CHAT -> {
                broadcastViewModel.dismissEndedSummary()
                currentPanel = StudioPanel.LIVE_CHAT
            }
            StudioDrawerItem.ACCOUNTS -> {
                broadcastViewModel.dismissEndedSummary()
                currentPanel = StudioPanel.PLATFORM_SELECTOR
            }
            StudioDrawerItem.BROADCAST_HISTORY -> {
                broadcastViewModel.dismissEndedSummary()
                openMatchTab(MatchControlTab.HISTORY)
            }
            StudioDrawerItem.RECORDINGS -> navController.navigate("replay_library")
            StudioDrawerItem.WIDGETS -> {
                broadcastViewModel.dismissEndedSummary()
                currentPanel = StudioPanel.WIDGETS
            }
            StudioDrawerItem.STORAGE -> {
                broadcastViewModel.dismissEndedSummary()
                currentPanel = StudioPanel.STORAGE
            }
            StudioDrawerItem.SETTINGS -> currentPanel = StudioPanel.SETTINGS
            StudioDrawerItem.HELP -> navController.navigate("help_route")
        }
    }

    val resolutionBadge = when (appSettings.encoderPreset) {
        EncoderPreset.S_4K60 -> "4K • 60"
        EncoderPreset.FHD60 -> "1080p • 60"
        EncoderPreset.FHD30 -> "1080p • 30"
        EncoderPreset.HD30 -> "720p • 30"
        EncoderPreset.SD30 -> "480p • 30"
    }

    val activePlatformLabel = (activeBroadcast?.platform
        ?: destinations.values.firstOrNull { it.connectionState == DestinationConnectionState.CONNECTED }?.platform)
        ?.let { platform ->
            when (platform) {
                LivePlatform.YOUTUBE -> "YouTube"
                LivePlatform.FACEBOOK -> "Facebook"
                LivePlatform.INSTAGRAM -> "Instagram"
                LivePlatform.TIKTOK -> "TikTok"
            }
        }
        ?: "YouTube"

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentPanel == StudioPanel.CAMERA && lastEndedSummary == null,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color.Transparent,
                drawerContentColor = StudioColors.TextPrimary,
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                StudioDrawerContent(
                    activeItem = when (currentPanel) {
                        StudioPanel.CAMERA -> StudioDrawerItem.CAMERA
                        StudioPanel.MATCH -> StudioDrawerItem.MATCH
                        StudioPanel.LIVE_CHAT -> StudioDrawerItem.LIVE_CHAT
                        StudioPanel.WIDGETS -> StudioDrawerItem.WIDGETS
                        StudioPanel.STORAGE -> StudioDrawerItem.STORAGE
                        StudioPanel.PLATFORM_SELECTOR, StudioPanel.LIVE_CONFIG -> StudioDrawerItem.ACCOUNTS
                        StudioPanel.SETTINGS -> StudioDrawerItem.SETTINGS
                    },
                    onSelect = ::handleDrawerSelection,
                    onOpenStudioMode = {
                        scope.launch { drawerState.close() }
                        viewModel.updateUiMode(UiMode.STUDIO)
                        navController.navigate("settings_streaming")
                    },
                )
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioColors.Background)
                .onSizeChanged { previewSize = it },
        ) {
            // Single real full-screen edge-to-edge RootEncoder camera preview pipeline.
            // Before LIVE: unmount when leaving CAMERA to fully release Camera2 & GL resources.
            // During LIVE: keep mounted so panel navigation never interrupts camera/encoder/RTMP.
            val keepPreviewMounted = currentPanel == StudioPanel.CAMERA ||
                activeBroadcast != null ||
                engine.isBroadcastActive()
            if (keepPreviewMounted) {
                CameraPreviewHost(
                    streamingEngine = engine,
                    activeSourceKind = activeSourceKind,
                    previewSize = previewSize,
                    displayRotationDegrees = displayRotationDegrees,
                    fillViewport = true,
                )
            }

            // Local-only cameraman full-screen live stadium monitor when PiP is swapped during replay/stinger.
            // Outgoing YouTube/RTMP stream remains 100% untouched.
            val broadcast = activeBroadcast
            val replayOrStingerActive = matchState.replay.isPlayingReplay || matchState.replay.isStingerActive
            if (currentPanel == StudioPanel.CAMERA && monitorSwapped && replayOrStingerActive) {
                SwappedLiveMonitorLayer(liveMonitorFrame = liveMonitorFrame)
            }

            // Active live overlay vs Standby Camera
            if (currentPanel == StudioPanel.CAMERA && lastEndedSummary == null) {
                if (broadcast != null) {
                    ActiveLiveOverlay(
                        status = broadcast,
                        startedAtMs = streamStartedAtMs,
                        micMuted = micMuted,
                        isStopping = isStopping,
                        expanded = liveOverlayExpanded,
                        onToggleExpanded = { liveOverlayExpanded = it },
                        onFlipCamera = {
                            if (!engine.switchFrontBackCamera()) {
                                localStatus = "Impossible de changer de caméra" to true
                            }
                        },
                        onToggleMic = {
                            val muted = engine.toggleMicMute()
                            localStatus = (if (muted) "Micro coupé" else "Micro activé") to false
                        },
                        onShare = {
                            val shareText = broadcast.watchUrl
                                ?: "Regardez mon direct sur Sports Live Studio !"
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        },
                                        "Partager le direct",
                                    ),
                                )
                            }
                        },
                        onMore = { scope.launch { drawerState.open() } },
                        onStopLive = { broadcastViewModel.stopBroadcast() },
                        chatOverlaySlot = chatOverlaySlot,
                        matchState = matchState,
                        onGoalHome = { matchViewModel.recordEvent(MatchEventType.GOAL_HOME, TeamSide.HOME) },
                        onGoalAway = { matchViewModel.recordEvent(MatchEventType.GOAL_AWAY, TeamSide.AWAY) },
                        onCancelGoal = { matchViewModel.cancelLastGoal() },
                        onUndo = { matchViewModel.undoLastEvent() },
                        onRedo = { matchViewModel.redoLastEvent() },
                        onAdjustScore = { side, delta -> matchViewModel.adjustScore(side, delta) },
                        onRecordEvent = { type, side, shirt ->
                            matchViewModel.recordEvent(type, side, shirtNumber = shirt)
                        },
                        onTriggerGraphic = { type -> matchViewModel.triggerGraphic(type) },
                        onToggleClock = {
                            if (matchState.clock.isRunning) matchViewModel.pauseClock() else matchViewModel.startOrResumeClock()
                        },
                        onAddStoppageMinute = {
                            val cur = matchViewModel.state.value.clock
                            matchViewModel.setClockExact(
                                minutes = (cur.elapsedSeconds / 60L).toInt(),
                                seconds = (cur.elapsedSeconds % 60L).toInt(),
                                addedTimeMinutes = cur.addedTimeMinutes + 1,
                            )
                        },
                        onSetPeriod = { period -> matchViewModel.setPeriod(period) },
                        onStartReplay = { dur -> matchViewModel.startInstantReplay(dur) },
                        onSelectReplayDuration = { dur -> matchViewModel.selectReplayDuration(dur) },
                        onSelectReplaySpeed = { spd -> matchViewModel.selectReplaySpeed(spd) },
                        onReturnToLive = { matchViewModel.returnToLive() },
                        onSaveReplayClip = { matchViewModel.saveReplayClip() },
                        onToggleScoreboard = { matchViewModel.toggleScoreboardVisibility() },
                        onOpenMatchCenter = { openMatchTab(MatchControlTab.EVENTS) },
                    )
                } else {
                    StudioCameraOverlay(
                        cameraPermissionGranted = cameraGranted,
                        cameraError = cameraError,
                        resolutionBadge = resolutionBadge,
                        torchEnabled = torchEnabled,
                        zoomRatio = zoomRatio,
                        micMuted = micMuted,
                        statusMessage = localStatus?.first,
                        statusIsError = localStatus?.second == true,
                        onRequestPermissions = { requestCapturePermissions() },
                        onRetryCamera = { engine.retryCameraInitialization() },
                        onResolutionClick = ::cycleResolution,
                        onSettingsClick = { currentPanel = StudioPanel.SETTINGS },
                        onToggleTorch = {
                            if (!engine.toggleTorch()) {
                                localStatus = "Flash non disponible sur cette caméra" to true
                            }
                        },
                        onCycleZoom = ::cycleZoom,
                        onFlipCamera = {
                            if (!engine.switchFrontBackCamera()) {
                                localStatus = "Impossible de changer de caméra" to true
                            }
                        },
                        onToggleMic = {
                            val muted = engine.toggleMicMute()
                            localStatus = (if (muted) "Micro coupé" else "Micro activé") to false
                        },
                        onGoLiveClick = {
                            if (!cameraGranted) {
                                requestCapturePermissions()
                            } else {
                                currentPanel = StudioPanel.PLATFORM_SELECTOR
                            }
                        },
                        onMatchTabClick = { openMatchTab(MatchControlTab.EVENTS) },
                        onWidgetsTabClick = { currentPanel = StudioPanel.WIDGETS },
                        onMoreTabClick = { scope.launch { drawerState.open() } },
                        matchState = matchState,
                        onQuickGoalHome = { matchViewModel.recordEvent(MatchEventType.GOAL_HOME, TeamSide.HOME) },
                        onQuickGoalAway = { matchViewModel.recordEvent(MatchEventType.GOAL_AWAY, TeamSide.AWAY) },
                        onQuickUndo = { matchViewModel.undoLastEvent() },
                        onQuickReplay = { matchViewModel.startInstantReplay() },
                        onQuickReturnToLive = { matchViewModel.returnToLive() },
                        onToggleScoreboardVisibility = { matchViewModel.toggleScoreboardVisibility() },
                    )
                }

                // Stinger transition status pill (active both live & during rehearsal)
                StingerStatusPill(
                    stingerPhase = matchState.replay.stingerPhase,
                    stingerProgress = matchState.replay.stingerProgress,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 66.dp),
                )

                // Dual-monitor swappable PiP card (Live Stadium ↔ Program/Replay)
                val isLandscapeContainer = previewSize.width > previewSize.height
                LiveReplayPipMonitor(
                    isPlayingReplay = matchState.replay.isPlayingReplay,
                    stingerPhase = matchState.replay.stingerPhase,
                    stingerProgress = matchState.replay.stingerProgress,
                    monitorSwapped = monitorSwapped,
                    liveMonitorFrame = liveMonitorFrame,
                    programMonitorFrame = programMonitorFrame,
                    onToggleSwap = { matchViewModel.toggleMonitorSwap() },
                    onReturnToLive = { matchViewModel.returnToLive() },
                    cardWidth = if (isLandscapeContainer) 184.dp else 156.dp,
                    modifier = Modifier
                        .align(if (isLandscapeContainer) Alignment.TopStart else Alignment.TopEnd)
                        .padding(
                            top = if (isLandscapeContainer) 64.dp else 108.dp,
                            start = if (isLandscapeContainer) 84.dp else 0.dp,
                            end = if (isLandscapeContainer) 0.dp else 14.dp,
                        ),
                )
            }

            // Match Control Center (7 tabs)
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.MATCH && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 6 },
                exit = fadeOut() + slideOutHorizontally { it / 6 },
            ) {
                MatchControlCenterScreen(
                    matchViewModel = matchViewModel,
                    initialTab = matchInitialTab,
                    onBack = { currentPanel = StudioPanel.CAMERA },
                )
            }

            // Harmonized Widgets Hub
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.WIDGETS && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 6 },
                exit = fadeOut() + slideOutHorizontally { it / 6 },
            ) {
                StudioWidgetsScreen(
                    matchViewModel = matchViewModel,
                    streamingViewModel = viewModel,
                    onBack = { currentPanel = StudioPanel.CAMERA },
                    onOpenMatchTab = ::openMatchTab,
                    onOpenAdvancedSceneEditor = { navController.navigate("settings_overlays") },
                )
            }

            // Harmonized Live Chat Panel (inside drawer)
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.LIVE_CHAT && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 6 },
                exit = fadeOut() + slideOutHorizontally { it / 6 },
            ) {
                StudioLiveChatScreen(
                    onBack = { currentPanel = StudioPanel.CAMERA },
                    onOpenChatSettings = { navController.navigate("settings_chatbot") },
                    activePlatformLabel = activePlatformLabel,
                )
            }

            // SeddoukSports Local Storage & Portable Backup
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.STORAGE && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 4 },
                exit = fadeOut() + slideOutHorizontally { it / 4 },
            ) {
                StudioStorageScreen(
                    matchViewModel = matchViewModel,
                    onBack = { currentPanel = StudioPanel.SETTINGS },
                )
            }

            // Choose a Platform
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.PLATFORM_SELECTOR && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 6 },
                exit = fadeOut() + slideOutHorizontally { it / 6 },
            ) {
                PlatformSelectorScreen(
                    destinations = destinations,
                    connectingPlatform = connectingPlatform,
                    onConnectClick = { platform -> broadcastViewModel.connectPlatform(platform) },
                    onConfigureLiveClick = { platform ->
                        broadcastViewModel.selectPlatform(platform)
                        currentPanel = StudioPanel.LIVE_CONFIG
                    },
                    onDisconnectClick = { platform -> broadcastViewModel.disconnectPlatform(platform) },
                    onConfigureRtmpClick = { platform -> broadcastViewModel.openRtmpConfig(platform) },
                    onClose = { currentPanel = StudioPanel.CAMERA },
                )
            }

            // Live Configuration
            val cfgPlatform = selectedPlatform
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.LIVE_CONFIG && cfgPlatform != null && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 4 },
                exit = fadeOut() + slideOutHorizontally { it / 4 },
            ) {
                if (cfgPlatform != null) {
                    val dest = destinations[cfgPlatform] ?: DestinationUiState(platform = cfgPlatform)
                    LiveConfigScreen(
                        platform = cfgPlatform,
                        destination = dest,
                        isStarting = isStarting,
                        errorMessage = localStatus?.takeIf { it.second }?.first,
                        initialOrientation = AppOrientation.LANDSCAPE,
                        onBack = {
                            broadcastViewModel.clearSelectedPlatform()
                            currentPanel = StudioPanel.PLATFORM_SELECTOR
                        },
                        onSelectTarget = { targetId -> broadcastViewModel.selectTarget(cfgPlatform, targetId) },
                        onDisconnect = {
                            broadcastViewModel.disconnectPlatform(cfgPlatform)
                            currentPanel = StudioPanel.PLATFORM_SELECTOR
                        },
                        onEditRtmpConfig = { broadcastViewModel.openRtmpConfig(cfgPlatform) },
                        onStartLive = { form ->
                            if (!cameraGranted) {
                                requestCapturePermissions()
                                localStatus = "Autorisez la caméra avant de passer en direct" to true
                            } else {
                                broadcastViewModel.startBroadcast(form) {
                                    currentPanel = StudioPanel.CAMERA
                                    liveOverlayExpanded = true
                                }
                            }
                        },
                    )
                }
            }

            // Settings
            AnimatedVisibility(
                visible = currentPanel == StudioPanel.SETTINGS && lastEndedSummary == null,
                enter = fadeIn() + slideInHorizontally { it / 4 },
                exit = fadeOut() + slideOutHorizontally { it / 4 },
            ) {
                val range = engine.cameraZoomRange()
                val preset = appSettings.encoderPreset
                val resText = when (preset) {
                    EncoderPreset.S_4K60 -> "4K (2160p)"
                    EncoderPreset.FHD60, EncoderPreset.FHD30 -> "1080p (Full HD)"
                    EncoderPreset.HD30 -> "720p (HD)"
                    EncoderPreset.SD30 -> "480p (SD)"
                }
                StudioSettingsScreen(
                    state = StudioSettingsState(
                        isFrontCamera = isFrontCamera,
                        resolutionLabel = resText,
                        fps = preset.fps,
                        zoomRatio = zoomRatio,
                        minZoom = range?.min ?: 1f,
                        maxZoom = range?.max ?: 5f,
                        micMuted = micMuted,
                        micVolumePercent = micVolumePercent,
                        qualityLabel = when (preset) {
                            EncoderPreset.S_4K60, EncoderPreset.FHD60 -> "Haute qualité"
                            EncoderPreset.FHD30 -> "Standard"
                            else -> "Économie"
                        },
                    ),
                    onBack = { currentPanel = StudioPanel.CAMERA },
                    onFlipCamera = {
                        if (!engine.switchFrontBackCamera()) {
                            localStatus = "Impossible de changer de caméra" to true
                        }
                    },
                    onCycleResolution = ::cycleResolution,
                    onCycleFps = ::cycleFps,
                    onZoomChange = { value -> engine.setZoomRatio(value) },
                    onToggleMic = { engine.toggleMicMute() },
                    onMicVolumeChange = { vol ->
                        micVolumePercent = vol
                        if (vol == 0 && !micMuted) engine.setMicMuted(true)
                        else if (vol > 0 && micMuted) engine.setMicMuted(false)
                    },
                    onOpenStreamingSettings = { navController.navigate("settings_streaming") },
                    onOpenWidgets = { currentPanel = StudioPanel.WIDGETS },
                    onOpenTheme = { navController.navigate("settings_appearance") },
                    onOpenAbout = { navController.navigate("about_route") },
                    onOpenStorage = { currentPanel = StudioPanel.STORAGE },
                )
            }

            // Broadcast Ended Summary
            val summary = lastEndedSummary
            AnimatedVisibility(
                visible = summary != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                if (summary != null) {
                    BroadcastEndedScreen(
                        summary = summary,
                        onOpenWatchUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                localStatus = "Impossible d'ouvrir le lien" to true
                            }
                        },
                        onNewBroadcast = {
                            broadcastViewModel.dismissEndedSummary()
                            currentPanel = StudioPanel.PLATFORM_SELECTOR
                        },
                        onReturnHome = {
                            broadcastViewModel.dismissEndedSummary()
                            currentPanel = StudioPanel.CAMERA
                        },
                    )
                }
            }

            // RTMP configuration modal for Instagram Live Producer & TikTok LIVE
            val rtmpPlatform = pendingRtmpPlatform
            if (rtmpPlatform != null) {
                val dest = destinations[rtmpPlatform]
                RtmpConfigDialog(
                    platform = rtmpPlatform,
                    initialServerUrl = dest?.rtmpServerUrl.orEmpty(),
                    setupHint = dest?.setupHint,
                    onSave = { url, key, label ->
                        broadcastViewModel.saveRtmpConfiguration(
                            platform = rtmpPlatform,
                            serverUrl = url,
                            streamKey = key,
                            accountLabel = label,
                        )
                    },
                    onDismiss = { broadcastViewModel.dismissRtmpConfig() },
                )
            }
        }
    }
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
