package com.vivid.feature.streaming.destinations

import android.content.IntentSender
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveBroadcastViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val ytState = MutableStateFlow(DestinationUiState(LivePlatform.YOUTUBE))
    private val fbState = MutableStateFlow(
        DestinationUiState(
            platform = LivePlatform.FACEBOOK,
            connectionState = DestinationConnectionState.UNAVAILABLE,
            setupHint = "Add FACEBOOK_APP_ID",
        ),
    )
    private val igState = MutableStateFlow(
        DestinationUiState(
            platform = LivePlatform.INSTAGRAM,
            connectionState = DestinationConnectionState.CONFIG_REQUIRED,
            requiresManualRtmpConfig = true,
        ),
    )
    private val ttState = MutableStateFlow(
        DestinationUiState(
            platform = LivePlatform.TIKTOK,
            connectionState = DestinationConnectionState.CONFIG_REQUIRED,
            requiresManualRtmpConfig = true,
        ),
    )

    private val ytBroadcast = MutableStateFlow(ActiveBroadcastStatus(LivePlatform.YOUTUBE))
    private val fbBroadcast = MutableStateFlow(ActiveBroadcastStatus(LivePlatform.FACEBOOK))
    private val igBroadcast = MutableStateFlow(ActiveBroadcastStatus(LivePlatform.INSTAGRAM))
    private val ttBroadcast = MutableStateFlow(ActiveBroadcastStatus(LivePlatform.TIKTOK))

    private lateinit var youtube: YouTubeDestinationAdapter
    private lateinit var facebook: FacebookDestinationAdapter
    private lateinit var instagram: InstagramDestinationAdapter
    private lateinit var tiktok: TikTokDestinationAdapter
    private lateinit var viewModel: LiveBroadcastViewModel

    @BeforeEach
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        youtube = mockk(relaxed = true) {
            every { platform } returns LivePlatform.YOUTUBE
            every { destinationState } returns ytState
            every { broadcastStatus } returns ytBroadcast
        }
        facebook = mockk(relaxed = true) {
            every { platform } returns LivePlatform.FACEBOOK
            every { destinationState } returns fbState
            every { broadcastStatus } returns fbBroadcast
        }
        instagram = mockk(relaxed = true) {
            every { platform } returns LivePlatform.INSTAGRAM
            every { destinationState } returns igState
            every { broadcastStatus } returns igBroadcast
        }
        tiktok = mockk(relaxed = true) {
            every { platform } returns LivePlatform.TIKTOK
            every { destinationState } returns ttState
            every { broadcastStatus } returns ttBroadcast
        }
        viewModel = LiveBroadcastViewModel(youtube, facebook, instagram, tiktok)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `connecting YouTube with pending consent emits IntentSender`() = runTest {
        val sender = mockk<IntentSender>()
        coEvery { youtube.connect() } returns ConnectOutcome.NeedsGoogleConsentIntent(sender)

        viewModel.connectPlatform(LivePlatform.YOUTUBE)
        advanceUntilIdle()

        assertEquals(sender, viewModel.pendingGoogleConsent.value)
        assertNull(viewModel.connectingPlatform.value)
    }

    @Test
    fun `connecting Facebook without app id reports honest unavailable error`() = runTest {
        coEvery { facebook.connect() } returns ConnectOutcome.Unavailable("FACEBOOK_APP_ID missing")

        viewModel.connectPlatform(LivePlatform.FACEBOOK)
        advanceUntilIdle()

        val fb = viewModel.feedback.value
        assertNotNull(fb)
        assertTrue(fb!!.isError)
        assertEquals("FACEBOOK_APP_ID missing", fb.message)
        assertEquals(DestinationConnectionState.UNAVAILABLE, viewModel.destinations.value[LivePlatform.FACEBOOK]?.connectionState)
    }

    @Test
    fun `connecting unconfigured Instagram opens RTMP configuration flow`() = runTest {
        coEvery { instagram.connect() } returns ConnectOutcome.NeedsRtmpConfiguration

        viewModel.connectPlatform(LivePlatform.INSTAGRAM)
        advanceUntilIdle()

        assertEquals(LivePlatform.INSTAGRAM, viewModel.pendingRtmpConfigPlatform.value)
    }

    @Test
    fun `saving valid RTMP config selects platform and clears dialog`() = runTest {
        coEvery {
            instagram.saveRtmpConfiguration("rtmps://live-upload.instagram.com:443/rtmp/", "secret-key", "My IG")
        } returns Result.success(Unit)

        viewModel.openRtmpConfig(LivePlatform.INSTAGRAM)
        viewModel.saveRtmpConfiguration(
            platform = LivePlatform.INSTAGRAM,
            serverUrl = "rtmps://live-upload.instagram.com:443/rtmp/",
            streamKey = "secret-key",
            accountLabel = "My IG",
        )
        advanceUntilIdle()

        assertNull(viewModel.pendingRtmpConfigPlatform.value)
        assertEquals(LivePlatform.INSTAGRAM, viewModel.selectedPlatform.value)
        assertFalse(viewModel.feedback.value?.isError == true)
    }

    @Test
    fun `startBroadcast emits error when adapter fails and never fakes LIVE`() = runTest {
        coEvery { youtube.startBroadcast(any()) } returns BroadcastStartResult.Failed("Missing title")
        var startedCalled = false

        viewModel.startBroadcast(BroadcastFormConfig(platform = LivePlatform.YOUTUBE)) {
            startedCalled = true
        }
        advanceUntilIdle()

        assertFalse(startedCalled)
        assertTrue(viewModel.feedback.value?.isError == true)
        assertEquals("Missing title", viewModel.feedback.value?.message)
        assertNull(viewModel.activeBroadcast.value)
    }

    @Test
    fun `activeBroadcast reflects waiting phase before confirmed LIVE`() = runTest {
        ytBroadcast.value = ActiveBroadcastStatus(
            platform = LivePlatform.YOUTUBE,
            phase = BroadcastLifecyclePhase.WAITING_FOR_PLATFORM,
            statusDetail = "Waiting for ingestion",
        )
        advanceUntilIdle()

        assertEquals(BroadcastLifecyclePhase.WAITING_FOR_PLATFORM, viewModel.activeBroadcast.value?.phase)

        ytBroadcast.value = ActiveBroadcastStatus(
            platform = LivePlatform.YOUTUBE,
            phase = BroadcastLifecyclePhase.LIVE,
        )
        advanceUntilIdle()

        assertEquals(BroadcastLifecyclePhase.LIVE, viewModel.activeBroadcast.value?.phase)
    }

    @Test
    fun `stopBroadcast emits summary with real watch URL`() = runTest {
        val summary = BroadcastEndedSummary(
            platform = LivePlatform.YOUTUBE,
            title = "Match en direct",
            durationSeconds = 754L,
            watchUrl = "https://youtu.be/abc123",
        )
        ytBroadcast.value = ActiveBroadcastStatus(platform = LivePlatform.YOUTUBE, phase = BroadcastLifecyclePhase.LIVE)
        coEvery { youtube.stopBroadcast() } returns Result.success(summary)
        advanceUntilIdle()

        viewModel.stopBroadcast()
        advanceUntilIdle()

        assertEquals(summary, viewModel.lastEndedSummary.value)
        coVerify(exactly = 1) { youtube.stopBroadcast() }
    }

    @Test
    fun `disconnectPlatform clears selected platform`() = runTest {
        viewModel.selectPlatform(LivePlatform.YOUTUBE)
        coEvery { youtube.disconnect() } returns Unit

        viewModel.disconnectPlatform(LivePlatform.YOUTUBE)
        advanceUntilIdle()

        assertNull(viewModel.selectedPlatform.value)
        coVerify(exactly = 1) { youtube.disconnect() }
    }

    @Test
    fun `google consent result chains second PendingIntent without dropping flow`() = runTest {
        val secondSender = mockk<IntentSender>()
        coEvery { youtube.onGoogleConsentResult(true, any()) } returns
            ConnectOutcome.NeedsGoogleConsentIntent(secondSender)

        viewModel.onGoogleConsentResult(resultOk = true, data = mockk())
        advanceUntilIdle()

        assertEquals(secondSender, viewModel.pendingGoogleConsent.value)
        assertNull(viewModel.selectedPlatform.value)
    }

    @Test
    fun `google consent result surfaces exact failure reason and Connected transitions to config`() = runTest {
        coEvery { youtube.onGoogleConsentResult(true, any()) } returns
            ConnectOutcome.Failed("Google OAuth configuration error (code 10 / DEVELOPER_ERROR).")

        viewModel.onGoogleConsentResult(resultOk = true, data = mockk())
        advanceUntilIdle()

        assertTrue(viewModel.feedback.value?.isError == true)
        assertEquals(
            "Google OAuth configuration error (code 10 / DEVELOPER_ERROR).",
            viewModel.feedback.value?.message,
        )

        coEvery { youtube.onGoogleConsentResult(true, any()) } returns ConnectOutcome.Connected
        viewModel.onGoogleConsentResult(resultOk = true, data = mockk())
        advanceUntilIdle()

        assertEquals(LivePlatform.YOUTUBE, viewModel.selectedPlatform.value)
        assertFalse(viewModel.feedback.value?.isError == true)
    }
}
