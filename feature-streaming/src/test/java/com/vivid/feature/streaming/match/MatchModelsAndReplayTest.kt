package com.vivid.feature.streaming.match

import com.vivid.feature.streaming.destinations.BroadcastQuality
import com.vivid.feature.streaming.storage.AssetRepository
import com.vivid.feature.streaming.youtube.YouTubeFrameRate
import com.vivid.feature.streaming.youtube.YouTubeResolution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MatchModelsAndReplayTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun event(
        id: String,
        type: MatchEventType,
        side: TeamSide = type.defaultSide,
        minute: Int = 10,
        cancelledEventId: String? = null,
        isCancelled: Boolean = false,
    ) = MatchEvent(
        id = id,
        type = type,
        teamSide = side,
        matchMinute = minute,
        timestampMs = minute * 60_000L,
        cancelledEventId = cancelledEventId,
        isCancelled = isCancelled,
    )

    @Test
    fun computeScore_excludesCancelledGoalsAndNeverDoubleCounts() {
        val events = listOf(
            event("g1", MatchEventType.GOAL_HOME, TeamSide.HOME, 12),
            event("g2", MatchEventType.GOAL_HOME, TeamSide.HOME, 24),
            event("c1", MatchEventType.CANCEL_GOAL, TeamSide.HOME, 25, cancelledEventId = "g2"),
            event("g3", MatchEventType.GOAL_AWAY, TeamSide.AWAY, 40),
            event("y1", MatchEventType.YELLOW_CARD, TeamSide.AWAY, 42),
            event("g4", MatchEventType.GOAL_AWAY, TeamSide.AWAY, 55, isCancelled = true),
        )

        assertEquals(1, MatchState.computeScore(events, TeamSide.HOME))
        assertEquals(1, MatchState.computeScore(events, TeamSide.AWAY))
    }

    @Test
    fun computeScore_cancelGoalWithoutTargetDoesNotCorruptScore() {
        val events = listOf(
            event("g1", MatchEventType.GOAL_HOME, TeamSide.HOME, 5),
            event("c1", MatchEventType.CANCEL_GOAL, TeamSide.HOME, 6, cancelledEventId = "missing"),
        )
        assertEquals(1, MatchState.computeScore(events, TeamSide.HOME))
    }

    @Test
    fun matchClockState_formatsRegularAndAddedTimeCorrectly() {
        val clock = MatchClockState(
            elapsedSeconds = 45 * 60L + 12L,
            addedTimeMinutes = 4,
            period = MatchPeriod.FIRST_HALF,
            isRunning = true,
        )
        assertEquals("45:12", clock.formatMmSs())
        assertEquals("+4'", clock.formatAddedTime())

        val noStoppage = clock.copy(addedTimeMinutes = 0)
        assertNull(noStoppage.formatAddedTime())
    }

    @Test
    fun matchEvent_formatsMinuteAndPlayer() {
        val ev = MatchEvent(
            id = "e1",
            type = MatchEventType.GOAL_HOME,
            teamSide = TeamSide.HOME,
            matchMinute = 90,
            stoppageMinute = 3,
            playerName = "Benali",
            shirtNumber = "10",
            timestampMs = 1_000L,
        )
        assertEquals("90+3'", ev.formatMinute())
        assertEquals("#10 Benali", ev.formatPlayer())
    }

    @Test
    fun rollingReplayBuffer_evictsOldFramesBeyond30Seconds() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // Push 40 seconds of frames (1 frame per second = 41 frames)
        for (sec in 0..40) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 640,
                    height = 360,
                ),
            )
        }

        assertTrue(buffer.bufferedDurationSeconds() <= RollingReplayBuffer.MAX_BUFFER_SECONDS.toFloat())
        assertTrue(buffer.bufferedDurationSeconds() >= 29f)
    }

    @Test
    fun rollingReplayBuffer_respectsLookbackSpeedAndReturnToLive() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // 20 seconds of frames at 1 fps (0s .. 20s)
        for (sec in 0..20) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        // Start 10-second replay at 0.5x slow motion starting at wall time 100_000ms
        assertTrue(buffer.startPlayback(seconds = 10, speed = 0.5f, nowMs = 100_000L))
        assertTrue(buffer.isPlaying)

        // At +4s wall time with 0.5x speed -> +2s virtual time into the 10s..20s window (frame 12)
        val sample = buffer.samplePlaybackData(nowMs = 104_000L)
        assertNotNull(sample)
        assertEquals(12.toByte(), sample!!.first.jpegBytes[0])
        assertEquals(0.2f, sample.second, 0.05f)

        // Return to live immediately stops playback
        buffer.returnToLive()
        assertFalse(buffer.isPlaying)
        assertNull(buffer.samplePlaybackData(nowMs = 105_000L))
    }

    @Test
    fun setPieceEvents_existAndDoNotAffectScore() {
        val events = listOf(
            event("e1", MatchEventType.CORNER, TeamSide.HOME, 10),
            event("e2", MatchEventType.THROW_IN, TeamSide.AWAY, 14),
            event("e3", MatchEventType.FREE_KICK, TeamSide.HOME, 22),
            event("g1", MatchEventType.GOAL_HOME, TeamSide.HOME, 23),
        )
        assertEquals(1, MatchState.computeScore(events, TeamSide.HOME))
        assertEquals(0, MatchState.computeScore(events, TeamSide.AWAY))
    }

    @Test
    fun broadcastQuality_hd720p60_mapsToCorrectYouTubeProfile() {
        val q = BroadcastQuality.HD_720P_60
        assertEquals(60, q.fps)
        assertEquals(YouTubeResolution.HD_720P, q.toYouTubeResolution())
        assertEquals(YouTubeFrameRate.FPS_60, q.toYouTubeFrameRate())
    }

    @Test
    fun rollingReplayBuffer_prepareSnapshotPreservesGoalFramesDuringIntroStinger() {
        val repo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val buffer = RollingReplayBuffer(repo)

        // Buffer 30 seconds of live footage (0s .. 30s)
        for (sec in 0..30) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        // Cameraman taps Replay at t=30s with 10s lookback -> snapshot must capture 20s..30s
        assertTrue(buffer.prepareSnapshot(seconds = 10, speed = 1.0f))
        assertTrue(buffer.isPrepared)
        assertFalse(buffer.isPlaying)

        // While the ~3s intro stinger plays, live camera keeps pushing frames (31s..35s)
        for (sec in 31..35) {
            buffer.pushCompressedFrame(
                RollingReplayBuffer.BufferedFrame(
                    timestampMs = sec * 1_000L,
                    jpegBytes = byteArrayOf(sec.toByte()),
                    width = 320,
                    height = 180,
                ),
            )
        }

        // At stinger cut point (wall time 200_000ms), activate the prepared snapshot
        assertTrue(buffer.beginPreparedPlayback(nowMs = 200_000L))
        assertFalse(buffer.isPrepared)
        assertTrue(buffer.isPlaying)

        // First frame must be frame 20 (NOT shifted to frame 25!)
        val startFrame = buffer.samplePlaybackData(nowMs = 200_000L)
        assertNotNull(startFrame)
        assertEquals(20.toByte(), startFrame!!.first.jpegBytes[0])

        // At +5s -> frame 25
        val midFrame = buffer.samplePlaybackData(nowMs = 205_000L)
        assertNotNull(midFrame)
        assertEquals(25.toByte(), midFrame!!.first.jpegBytes[0])
    }

    @Test
    fun matchRepository_persistsSelectedStingerAndFallsBackWhenMissing() {
        val assetRepo = AssetRepository.forDirectory(File(tempFolder.root, "SeddoukSports"))
        val backupMgr = com.vivid.feature.streaming.storage.BackupManager(assetRepo)
        val matchRepo = MatchRepository(assetRepo, backupMgr)

        val uploaded = CustomAnimationEntry(
            id = "anim_custom_1",
            name = "Intro But Club",
            assetId = "asset_1",
            relativePath = "Animations/intro_but.mp4",
            mimeType = "video/mp4",
            durationMs = 3_200L,
        )
        val state = MatchState(
            customAnimations = listOf(uploaded),
            replay = ReplayUiState(
                stingerEnabled = true,
                selectedStingerId = uploaded.id,
                stingerCutPointFraction = 0.62f,
                stingerAudioEnabled = true,
            ),
        )
        matchRepo.persistState(state, triggerAutoBackup = false)

        val reloaded = matchRepo.loadState()
        assertEquals(1, reloaded.customAnimations.size)
        assertEquals(uploaded.id, reloaded.replay.selectedStingerId)
        assertTrue(reloaded.replay.stingerEnabled)
        assertTrue(reloaded.replay.stingerAudioEnabled)
        assertEquals(0.62f, reloaded.replay.stingerCutPointFraction, 0.001f)

        // Deleting the custom animation from state must fall back cleanly to bundled default
        matchRepo.persistState(
            reloaded.copy(customAnimations = emptyList()),
            triggerAutoBackup = false,
        )
        val fallback = matchRepo.loadState()
        assertEquals(CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID, fallback.replay.selectedStingerId)
    }
}
