package com.vivid.feature.streaming.ui.studio

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vivid.feature.streaming.match.CustomAnimationEntry
import com.vivid.feature.streaming.match.MatchState
import com.vivid.feature.streaming.match.ReplayUiState
import com.vivid.feature.streaming.match.StingerPhase
import com.vivid.feature.streaming.ui.studio.match.BroadcastGraphicsTab
import com.vivid.feature.streaming.ui.studio.match.InstantReplayTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class StingerAndPipUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun broadcastGraphicsTab_listsBundledAndUploadedAnimationsWithSelectPreviewDelete() {
        val bundled = CustomAnimationEntry.bundledDefault()
        val uploaded = CustomAnimationEntry(
            id = "custom_flash_1",
            name = "Intro But Seddouk",
            assetId = "asset_flash_1",
            relativePath = "Animations/intro_but.mp4",
            mimeType = "video/mp4",
            durationMs = 2_800L,
            isBundled = false,
        )
        var selectedId: String? = null
        var previewedId: String? = null
        var deletedId: String? = null

        composeRule.setContent {
            BroadcastGraphicsTab(
                state = MatchState(
                    customAnimations = listOf(uploaded),
                    replay = ReplayUiState(selectedStingerId = bundled.id),
                ),
                availableStingers = listOf(bundled, uploaded),
                resolveStingerSource = { null },
                onTriggerGraphic = {},
                onHideGraphic = {},
                onDurationChange = {},
                onStyleChange = {},
                onImportAnimation = {},
                onSelectStinger = { selectedId = it },
                onDeleteAnimation = { deletedId = it },
                onPreviewStinger = { previewedId = it.id },
            )
        }

        composeRule.onNodeWithTag("stinger_item_${bundled.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("ACTIVE REPLAY", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("stinger_item_${uploaded.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stinger_item_${uploaded.id}").performClick()
        assertEquals(uploaded.id, selectedId)

        composeRule.onNodeWithTag("stinger_item_${uploaded.id}_preview").performClick()
        assertEquals(uploaded.id, previewedId)

        composeRule.onNodeWithTag("stinger_item_${uploaded.id}_delete").performClick()
        assertEquals(uploaded.id, deletedId)
    }

    @Test
    fun instantReplayTab_showsStingerControlsAndToggle() {
        val bundled = CustomAnimationEntry.bundledDefault()
        var toggledTo: Boolean? = null
        var manageClicked = false
        var previewClicked = false

        composeRule.setContent {
            InstantReplayTab(
                state = MatchState(
                    replay = ReplayUiState(
                        stingerEnabled = true,
                        selectedStingerId = bundled.id,
                    ),
                ),
                availableStingers = listOf(bundled),
                resolveStingerSource = { null },
                onSelectDuration = {},
                onSelectSpeed = {},
                onEventTitleChange = {},
                onStartReplay = {},
                onReturnToLive = {},
                onSaveClip = {},
                onToggleStingerEnabled = { toggledTo = it },
                onPreviewStinger = { previewClicked = true },
                onOpenAnimationsTab = { manageClicked = true },
            )
        }

        composeRule.onNodeWithTag("replay_stinger_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("replay_stinger_preview_btn").performScrollTo().performClick()
        assertTrue(previewClicked)

        composeRule.onNodeWithTag("replay_stinger_manage_btn").performScrollTo().performClick()
        assertTrue(manageClicked)

        composeRule.onNodeWithTag("replay_stinger_toggle").performScrollTo().performClick()
        assertEquals(false, toggledTo)
    }

    @Test
    fun liveReplayPipMonitor_swapsLiveAndReplayViewsAndShowsStingerPill() {
        var swapped = false
        var returnedLive = false

        composeRule.setContent {
            LiveReplayPipMonitor(
                isPlayingReplay = true,
                stingerPhase = StingerPhase.NONE,
                stingerProgress = 0f,
                monitorSwapped = swapped,
                liveMonitorFrame = null,
                programMonitorFrame = null,
                onToggleSwap = { swapped = !swapped },
                onReturnToLive = { returnedLive = true },
            )
        }

        composeRule.onNodeWithTag("pip_dual_monitor_card").assertIsDisplayed()
        composeRule.onNodeWithText("STADE • LIVE", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("pip_dual_monitor_card").performClick()
        assertTrue(swapped)

        composeRule.onNodeWithTag("pip_quick_return_live").performClick()
        assertTrue(returnedLive)
    }

    @Test
    fun stingerStatusPill_and_swappedLiveMonitorLayer_displayExpectedLabels() {
        composeRule.setContent {
            SwappedLiveMonitorLayer(liveMonitorFrame = null)
            StingerStatusPill(
                stingerPhase = StingerPhase.INTRO_TO_REPLAY,
                stingerProgress = 0.42f,
            )
        }

        composeRule.onNodeWithTag("swapped_live_monitor_layer").assertIsDisplayed()
        composeRule.onNodeWithText("ÉCRAN CAMÉRAMAN : STADE (LIVE) • REPLAY À L'ANTENNE").assertIsDisplayed()
        composeRule.onNodeWithTag("stinger_status_pill").assertIsDisplayed()
        composeRule.onNodeWithText("TRANSITION REPLAY • 42%", substring = true).assertIsDisplayed()
    }
}
