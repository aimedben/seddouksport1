package com.vivid.feature.streaming.destinations

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vivid.feature.streaming.CameraErrorUi
import com.vivid.feature.streaming.R
import com.vivid.feature.streaming.match.MatchEvent
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ReplayUiState
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.ActiveLiveOverlay
import com.vivid.feature.streaming.ui.studio.BroadcastEndedScreen
import com.vivid.feature.streaming.ui.studio.LiveConfigScreen
import com.vivid.feature.streaming.ui.studio.PlatformSelectorScreen
import com.vivid.feature.streaming.ui.studio.StudioCameraOverlay
import com.vivid.feature.streaming.ui.studio.StudioDrawerContent
import com.vivid.feature.streaming.ui.studio.StudioDrawerItem
import com.vivid.feature.streaming.ui.studio.StudioSettingsScreen
import com.vivid.feature.streaming.ui.studio.StudioSettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class SportsLiveStudioUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cameraOverlay_triggersAllControlCallbacksAndShowsMatchNavInsteadOfChat() {
        var torchClicked = false
        var zoomClicked = false
        var flipClicked = false
        var micClicked = false
        var goLiveClicked = false
        var settingsClicked = false
        var matchTabClicked = false
        var widgetsTabClicked = false
        var moreTabClicked = false
        var quickGoalClicked = false

        composeRule.setContent {
            StudioCameraOverlay(
                cameraPermissionGranted = true,
                cameraError = null,
                resolutionBadge = "HD",
                torchEnabled = false,
                zoomRatio = 1.0f,
                micMuted = false,
                statusMessage = null,
                statusIsError = false,
                onRequestPermissions = {},
                onRetryCamera = {},
                onResolutionClick = {},
                onSettingsClick = { settingsClicked = true },
                onToggleTorch = { torchClicked = true },
                onCycleZoom = { zoomClicked = true },
                onFlipCamera = { flipClicked = true },
                onToggleMic = { micClicked = true },
                onGoLiveClick = { goLiveClicked = true },
                onMatchTabClick = { matchTabClicked = true },
                onWidgetsTabClick = { widgetsTabClicked = true },
                onMoreTabClick = { moreTabClicked = true },
                matchState = MatchState(),
                onQuickGoalHome = { quickGoalClicked = true },
            )
        }

        // Bottom navigation must be CAMERA | MATCH | WIDGETS | MORE (no Chat tab)
        composeRule.onNodeWithTag("nav_tab_camera").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_match").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_widgets").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_more").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_chat").assertDoesNotExist()

        composeRule.onNodeWithTag("camera_torch_button").performClick()
        composeRule.onNodeWithTag("camera_zoom_button").performClick()
        composeRule.onNodeWithTag("camera_flip_button").performClick()
        composeRule.onNodeWithTag("camera_mic_button").performClick()
        composeRule.onNodeWithTag("go_live_button").performClick()
        composeRule.onNodeWithTag("open_settings").performClick()
        composeRule.onNodeWithTag("nav_tab_match").performClick()
        composeRule.onNodeWithTag("nav_tab_widgets").performClick()
        composeRule.onNodeWithTag("nav_tab_more").performClick()
        composeRule.onNodeWithTag("quick_goal_home").performClick()

        assertTrue(torchClicked)
        assertTrue(zoomClicked)
        assertTrue(flipClicked)
        assertTrue(micClicked)
        assertTrue(goLiveClicked)
        assertTrue(settingsClicked)
        assertTrue(matchTabClicked)
        assertTrue(widgetsTabClicked)
        assertTrue(moreTabClicked)
        assertTrue(quickGoalClicked)
    }

    @Test
    fun drawerContent_containsLiveChatAndAllRequiredDestinations() {
        var selected: StudioDrawerItem? = null
        composeRule.setContent {
            StudioDrawerContent(
                activeItem = StudioDrawerItem.CAMERA,
                onSelect = { selected = it },
                onOpenStudioMode = {},
            )
        }

        composeRule.onNodeWithText("Chat en direct").assertIsDisplayed()
        composeRule.onNodeWithText("Plateformes connectées").assertIsDisplayed()
        composeRule.onNodeWithText("Historique des lives").assertIsDisplayed()
        composeRule.onNodeWithText("Enregistrements").assertIsDisplayed()
        composeRule.onNodeWithText("Stockage & Sauvegarde").assertIsDisplayed()
        composeRule.onNodeWithText("Paramètres").assertIsDisplayed()
        composeRule.onNodeWithText("Aide & Support").assertIsDisplayed()

        composeRule.onNodeWithTag("drawer_live_chat").performClick()
        assertEquals(StudioDrawerItem.LIVE_CHAT, selected)
    }

    @Test
    fun settingsScreen_exposesDataManagementStorageRow() {
        var storageOpened = false
        composeRule.setContent {
            StudioSettingsScreen(
                state = StudioSettingsState(),
                onBack = {},
                onFlipCamera = {},
                onCycleResolution = {},
                onCycleFps = {},
                onZoomChange = {},
                onToggleMic = {},
                onMicVolumeChange = {},
                onOpenStreamingSettings = {},
                onOpenWidgets = {},
                onOpenTheme = {},
                onOpenAbout = {},
                onOpenStorage = { storageOpened = true },
            )
        }

        composeRule.onNodeWithTag("settings_row_storage").performClick()
        assertTrue(storageOpened)
    }

    @Test
    fun cameraOverlay_showsPermissionCardWhenDenied() {
        var grantClicked = false

        composeRule.setContent {
            StudioCameraOverlay(
                cameraPermissionGranted = false,
                cameraError = null,
                resolutionBadge = "HD",
                torchEnabled = false,
                zoomRatio = 1.0f,
                micMuted = false,
                statusMessage = null,
                statusIsError = false,
                onRequestPermissions = { grantClicked = true },
                onRetryCamera = {},
                onResolutionClick = {},
                onSettingsClick = {},
                onToggleTorch = {},
                onCycleZoom = {},
                onFlipCamera = {},
                onToggleMic = {},
                onGoLiveClick = {},
                onMatchTabClick = {},
                onWidgetsTabClick = {},
                onMoreTabClick = {},
            )
        }

        composeRule.onNodeWithTag("camera_permission_card").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_permission_grant_button").performClick()
        assertTrue(grantClicked)
    }

    @Test
    fun cameraOverlay_showsErrorCardAndRetryWhenFailed() {
        var retryClicked = false

        composeRule.setContent {
            StudioCameraOverlay(
                cameraPermissionGranted = true,
                cameraError = CameraErrorUi(R.string.streaming_error_camera_failed, "Camera busy"),
                resolutionBadge = "FHD",
                torchEnabled = false,
                zoomRatio = 1.0f,
                micMuted = false,
                statusMessage = null,
                statusIsError = false,
                onRequestPermissions = {},
                onRetryCamera = { retryClicked = true },
                onResolutionClick = {},
                onSettingsClick = {},
                onToggleTorch = {},
                onCycleZoom = {},
                onFlipCamera = {},
                onToggleMic = {},
                onGoLiveClick = {},
                onMatchTabClick = {},
                onWidgetsTabClick = {},
                onMoreTabClick = {},
            )
        }

        composeRule.onNodeWithTag("camera_error_card").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_error_retry_button").performClick()
        assertTrue(retryClicked)
    }

    @Test
    fun platformSelector_showsAllFourPlatformsAndHonestStatuses() {
        var connectedPlatform: LivePlatform? = null
        val states = mapOf(
            LivePlatform.YOUTUBE to DestinationUiState(LivePlatform.YOUTUBE, DestinationConnectionState.NOT_CONNECTED),
            LivePlatform.FACEBOOK to DestinationUiState(LivePlatform.FACEBOOK, DestinationConnectionState.UNAVAILABLE, setupHint = "Missing ID"),
            LivePlatform.INSTAGRAM to DestinationUiState(LivePlatform.INSTAGRAM, DestinationConnectionState.CONFIG_REQUIRED, requiresManualRtmpConfig = true),
            LivePlatform.TIKTOK to DestinationUiState(LivePlatform.TIKTOK, DestinationConnectionState.CONFIG_REQUIRED, requiresManualRtmpConfig = true),
        )

        composeRule.setContent {
            PlatformSelectorScreen(
                destinations = states,
                connectingPlatform = null,
                onConnectClick = { connectedPlatform = it },
                onConfigureLiveClick = {},
                onDisconnectClick = {},
                onConfigureRtmpClick = {},
                onClose = {},
            )
        }

        composeRule.onNodeWithText("Choisir une plateforme").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_card_youtube").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_card_facebook").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_card_instagram").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_card_tiktok").assertIsDisplayed()
        composeRule.onNodeWithText("Indisponible").assertIsDisplayed()

        composeRule.onNodeWithTag("platform_connect_youtube").performClick()
        assertEquals(LivePlatform.YOUTUBE, connectedPlatform)
    }

    @Test
    fun liveConfig_startsBroadcastWithFormData() {
        var startedForm: BroadcastFormConfig? = null
        val ytDest = DestinationUiState(
            platform = LivePlatform.YOUTUBE,
            connectionState = DestinationConnectionState.CONNECTED,
            accountName = "Sports Channel",
            accountHandle = "@sportschannel",
        )

        composeRule.setContent {
            LiveConfigScreen(
                platform = LivePlatform.YOUTUBE,
                destination = ytDest,
                isStarting = false,
                errorMessage = null,
                onBack = {},
                onSelectTarget = {},
                onDisconnect = {},
                onEditRtmpConfig = {},
                onStartLive = { startedForm = it },
            )
        }

        composeRule.onNodeWithTag("live_config_start_button").performClick()
        assertEquals(LivePlatform.YOUTUBE, startedForm?.platform)
        assertEquals("Match en direct", startedForm?.title)
    }

    @Test
    fun activeLiveOverlay_doesNotShowLiveUntilConfirmed() {
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.WAITING_FOR_PLATFORM,
                ),
                startedAtMs = null,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
            )
        }

        composeRule.onNodeWithText("EN ATTENTE").assertIsDisplayed()
    }

    @Test
    fun broadcastEnded_showsRealSummaryAndActions() {
        var returnHome = false
        composeRule.setContent {
            BroadcastEndedScreen(
                summary = BroadcastEndedSummary(
                    platform = LivePlatform.YOUTUBE,
                    title = "Match en direct",
                    durationSeconds = 754L,
                    watchUrl = "https://youtu.be/abc123",
                ),
                onOpenWatchUrl = {},
                onNewBroadcast = {},
                onReturnHome = { returnHome = true },
            )
        }

        composeRule.onNodeWithText("Diffusion terminée !").assertIsDisplayed()
        composeRule.onNodeWithText("https://youtu.be/abc123").assertIsDisplayed()
        composeRule.onNodeWithTag("ended_return_home_button").performClick()
        assertTrue(returnHome)
    }

    @Test
    fun activeLiveOverlay_scoreControlsAndCancelGoalConfirmWorkDuringLive() {
        var homeGoalCount = 0
        var awayGoalCount = 0
        var cancelConfirmed = false
        var undoClicked = false
        var redoClicked = false
        var replayClicked = false
        var scoreboardToggled = false
        var stopConfirmed = false

        val goalEvent = MatchEvent(
            id = "g1",
            type = MatchEventType.GOAL_HOME,
            teamSide = TeamSide.HOME,
            matchMinute = 18,
            timestampMs = 18 * 60_000L,
        )

        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                    measuredBitrateKbps = 4200,
                    configuredBitrateKbps = 4500,
                    fps = 30,
                    keyframeIntervalSec = 2,
                ),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = { stopConfirmed = true },
                matchState = MatchState(
                    events = listOf(goalEvent),
                    undoStack = listOf(emptyList()),
                    redoStack = listOf(listOf(goalEvent)),
                ),
                onGoalHome = { homeGoalCount++ },
                onGoalAway = { awayGoalCount++ },
                onCancelGoal = { cancelConfirmed = true },
                onUndo = { undoClicked = true },
                onRedo = { redoClicked = true },
                onStartReplay = { replayClicked = true },
                onToggleScoreboard = { scoreboardToggled = true },
            )
        }

        composeRule.onNodeWithTag("live_goal_home_button").performClick()
        composeRule.onNodeWithTag("live_goal_away_button").performClick()
        composeRule.onNodeWithTag("live_undo_button").performClick()
        composeRule.onNodeWithTag("live_redo_button").performClick()
        composeRule.onNodeWithTag("live_replay_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_toggle_scoreboard_button").performScrollTo().performClick()

        // Cancel Goal requires confirmation dialog
        composeRule.onNodeWithTag("live_cancel_goal_button").performClick()
        composeRule.onNodeWithTag("confirm_cancel_goal_button").assertIsDisplayed().performClick()

        // Stop Live requires confirmation dialog
        composeRule.onNodeWithTag("live_bar_stop_compact").performClick()
        composeRule.onNodeWithTag("confirm_stop_live_button").assertIsDisplayed().performClick()

        assertEquals(1, homeGoalCount)
        assertEquals(1, awayGoalCount)
        assertTrue(cancelConfirmed)
        assertTrue(undoClicked)
        assertTrue(redoClicked)
        assertTrue(replayClicked)
        assertTrue(scoreboardToggled)
        assertTrue(stopConfirmed)
    }

    @Test
    fun activeLiveOverlay_lockModeHidesAndRestoresControlsWithoutStoppingLive() {
        var stopCalled = false
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                ),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = { stopCalled = true },
                matchState = MatchState(),
            )
        }

        composeRule.onNodeWithTag("live_group_score").assertIsDisplayed()
        composeRule.onNodeWithTag("active_live_lock_button").performClick()

        composeRule.onNodeWithTag("live_group_score").assertDoesNotExist()
        composeRule.onNodeWithTag("active_live_unlock_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("live_group_score").assertIsDisplayed()
        assertEquals(false, stopCalled)
    }

    @Test
    fun activeLiveOverlay_returnToLiveEventsSheetAndHealthDiagnosticsDisplayCorrectly() {
        var returnToLiveClicked = false
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                    measuredBitrateKbps = 3800,
                    configuredBitrateKbps = 4500,
                    fps = 60,
                    keyframeIntervalSec = 2,
                ),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = MatchState(
                    replay = ReplayUiState(isPlayingReplay = true),
                ),
                onReturnToLive = { returnToLiveClicked = true },
            )
        }

        composeRule.onNodeWithTag("live_return_to_live_button").performScrollTo().performClick()
        assertTrue(returnToLiveClicked)

        // Open Events bottom sheet and verify all required football events exist
        composeRule.onNodeWithTag("live_events_sheet_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Carton jaune").assertIsDisplayed()
        composeRule.onNodeWithText("Carton rouge").assertIsDisplayed()
        composeRule.onNodeWithText("Penalty").assertIsDisplayed()
        composeRule.onNodeWithText("Hors-jeu").assertIsDisplayed()
        composeRule.onNodeWithText("Remplacement").assertIsDisplayed()
        composeRule.onNodeWithText("Corner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Touche").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Coup franc").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun activeLiveOverlay_healthDiagnosticsSheetShowsTelemetryAndLatencyNote() {
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                    measuredBitrateKbps = 3800,
                    configuredBitrateKbps = 4500,
                    fps = 60,
                    keyframeIntervalSec = 2,
                ),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = {},
                onToggleMic = {},
                onShare = {},
                onMore = {},
                onStopLive = {},
                matchState = MatchState(),
            )
        }

        composeRule.onNodeWithTag("active_live_health_button").performClick()
        composeRule.onNodeWithText("Santé du flux & Latence").assertIsDisplayed()
        composeRule.onNodeWithText("3800 kbps").assertIsDisplayed()
        composeRule.onNodeWithText("4500 kbps").assertIsDisplayed()
        composeRule.onNodeWithText("60 FPS").assertIsDisplayed()
        composeRule.onNodeWithText("2 s (H.264 / AAC)").assertIsDisplayed()
        composeRule.onNodeWithText("Optimisation latence YouTube").performScrollTo().assertIsDisplayed()
    }
}
