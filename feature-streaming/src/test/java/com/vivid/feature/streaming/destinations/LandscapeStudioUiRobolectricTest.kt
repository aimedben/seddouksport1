package com.vivid.feature.streaming.destinations

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.vivid.core.data.AppOrientation
import com.vivid.feature.streaming.match.MatchEvent
import com.vivid.feature.streaming.match.MatchEventType
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.TeamSide
import com.vivid.feature.streaming.ui.studio.ActiveLiveOverlay
import com.vivid.feature.streaming.ui.studio.LiveConfigScreen
import com.vivid.feature.streaming.ui.studio.StudioCameraOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w915dp-h412dp-xxhdpi")
class LandscapeStudioUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun landscapeCameraOverlay_showsSideRailsTelemetryAndEnforcesPrimaryTouchTargets() {
        var flipClicked = false
        var zoomClicked = false
        var torchClicked = false
        var micClicked = false
        var goLiveClicked = false
        var quickGoalClicked = false
        var quickReplayClicked = false
        var scoreboardToggled = false
        var settingsClicked = false
        var matchTabClicked = false
        var widgetsTabClicked = false
        var moreTabClicked = false

        composeRule.setContent {
            StudioCameraOverlay(
                cameraPermissionGranted = true,
                cameraError = null,
                resolutionBadge = "1080p • 30",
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
                onQuickReplay = { quickReplayClicked = true },
                onToggleScoreboardVisibility = { scoreboardToggled = true },
            )
        }
        composeRule.waitForIdle()

        // Top telemetry & settings
        composeRule.onNodeWithTag("camera_standby_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("landscape_network_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("camera_resolution_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("open_settings").assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()

        // Left rail controls (48dp+)
        composeRule.onNodeWithTag("camera_flip_button").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("camera_zoom_button").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("camera_torch_button").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("camera_mic_button").assertHeightIsAtLeast(48.dp).performClick()

        // Right rail primary controls (56dp for Go Live & Quick Goal)
        composeRule.onNodeWithTag("go_live_button").assertHeightIsAtLeast(56.dp).performClick()
        composeRule.onNodeWithTag("quick_goal_home").assertHeightIsAtLeast(56.dp).performClick()
        composeRule.onNodeWithTag("quick_replay").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("quick_toggle_scoreboard").assertHeightIsAtLeast(48.dp).performClick()

        // Bottom match summary & navigation tabs (no Chat tab)
        composeRule.onNodeWithTag("quick_match_score_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_camera").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_match").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("nav_tab_widgets").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("nav_tab_more").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("nav_tab_chat").assertDoesNotExist()

        assertTrue(flipClicked)
        assertTrue(zoomClicked)
        assertTrue(torchClicked)
        assertTrue(micClicked)
        assertTrue(goLiveClicked)
        assertTrue(quickGoalClicked)
        assertTrue(quickReplayClicked)
        assertTrue(scoreboardToggled)
        assertTrue(settingsClicked)
        assertTrue(matchTabClicked)
        assertTrue(widgetsTabClicked)
        assertTrue(moreTabClicked)
    }

    @Test
    fun landscapeActiveLiveOverlay_exposesSideRailsBottomStripAndConfirmsActions() {
        var flipClicked = false
        var micClicked = false
        var matchCenterClicked = false
        var shareClicked = false
        var moreClicked = false
        var goalHomeCount = 0
        var goalAwayCount = 0
        var cancelGoalConfirmed = false
        var replayClicked = false
        var scoreboardToggled = false
        var undoClicked = false
        var redoClicked = false
        var stopConfirmed = false

        val goalEvent = MatchEvent(
            id = "g1",
            type = MatchEventType.GOAL_HOME,
            teamSide = TeamSide.HOME,
            matchMinute = 12,
            timestampMs = 12 * 60_000L,
        )

        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.LIVE,
                    measuredBitrateKbps = 5200,
                    configuredBitrateKbps = 6000,
                    fps = 30,
                    keyframeIntervalSec = 2,
                ),
                startedAtMs = 1_000L,
                micMuted = false,
                isStopping = false,
                expanded = true,
                onToggleExpanded = {},
                onFlipCamera = { flipClicked = true },
                onToggleMic = { micClicked = true },
                onShare = { shareClicked = true },
                onMore = { moreClicked = true },
                onStopLive = { stopConfirmed = true },
                matchState = MatchState(
                    events = listOf(goalEvent),
                    undoStack = listOf(emptyList()),
                    redoStack = listOf(listOf(goalEvent)),
                ),
                onGoalHome = { goalHomeCount++ },
                onGoalAway = { goalAwayCount++ },
                onCancelGoal = { cancelGoalConfirmed = true },
                onUndo = { undoClicked = true },
                onRedo = { redoClicked = true },
                onStartReplay = { replayClicked = true },
                onToggleScoreboard = { scoreboardToggled = true },
                onOpenMatchCenter = { matchCenterClicked = true },
            )
        }
        composeRule.waitForIdle()

        // Left rail
        composeRule.onNodeWithTag("live_bar_camera").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("live_bar_mic").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("live_bar_match_center").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("live_bar_share").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("live_bar_more").assertHeightIsAtLeast(48.dp).performClick()

        // Right rail (56dp primary Stop & Goal buttons)
        composeRule.onNodeWithTag("live_bar_stop_compact").assertHeightIsAtLeast(56.dp)
        composeRule.onNodeWithTag("live_goal_home_button").assertHeightIsAtLeast(56.dp).performClick()
        composeRule.onNodeWithTag("live_goal_away_button").assertHeightIsAtLeast(56.dp).performClick()
        composeRule.onNodeWithTag("live_replay_button").performClick()

        // Bottom strip
        composeRule.onNodeWithTag("live_undo_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_redo_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_toggle_scoreboard_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_events_sheet_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("live_graphics_sheet_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("live_clock_toggle_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("live_save_clip_button").performScrollTo().assertIsDisplayed()

        // Confirmation dialogs
        composeRule.onNodeWithTag("live_cancel_goal_button").performClick()
        composeRule.onNodeWithTag("confirm_cancel_goal_button").assertIsDisplayed().performClick()

        composeRule.onNodeWithTag("live_bar_stop_compact").performClick()
        composeRule.onNodeWithTag("confirm_stop_live_button").assertIsDisplayed().performClick()

        assertTrue(flipClicked)
        assertTrue(micClicked)
        assertTrue(matchCenterClicked)
        assertTrue(shareClicked)
        assertTrue(moreClicked)
        assertEquals(1, goalHomeCount)
        assertEquals(1, goalAwayCount)
        assertTrue(cancelGoalConfirmed)
        assertTrue(replayClicked)
        assertTrue(scoreboardToggled)
        assertTrue(undoClicked)
        assertTrue(redoClicked)
        assertTrue(stopConfirmed)
    }

    @Test
    fun landscapeActiveLiveOverlay_showsReconnectBannerAndSupportsLockMode() {
        var stopCalled = false
        composeRule.setContent {
            ActiveLiveOverlay(
                status = ActiveBroadcastStatus(
                    platform = LivePlatform.YOUTUBE,
                    phase = BroadcastLifecyclePhase.RECONNECTING,
                    statusDetail = "Reconnexion réseau…",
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
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Reconnexion réseau…").assertIsDisplayed()
        composeRule.onNodeWithTag("active_live_lock_button").performClick()
        composeRule.onNodeWithTag("live_group_score").assertDoesNotExist()
        composeRule.onNodeWithTag("active_live_unlock_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("live_group_score").assertIsDisplayed()
        assertFalse(stopCalled)
    }

    @Test
    fun liveConfigScreen_defaultsTo1080p30LandscapeAndAllowsPortraitSelection() {
        var captured: BroadcastFormConfig? = null
        val ytDest = DestinationUiState(
            platform = LivePlatform.YOUTUBE,
            connectionState = DestinationConnectionState.CONNECTED,
            accountName = "Seddouk Sports",
            accountHandle = "@seddouksports",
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
                onStartLive = { captured = it },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live_config_start_button").performClick()
        assertEquals(BroadcastQuality.FHD_1080P_30, captured?.quality)
        assertEquals(AppOrientation.LANDSCAPE, captured?.orientation)

        composeRule.onNodeWithTag("live_config_orientation_portrait").performScrollTo().performClick()
        composeRule.onNodeWithTag("live_config_start_button").performClick()
        assertEquals(AppOrientation.PORTRAIT, captured?.orientation)
    }
}
