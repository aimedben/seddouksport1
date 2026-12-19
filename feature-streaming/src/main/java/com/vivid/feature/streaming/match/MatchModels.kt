package com.vivid.feature.streaming.match

import kotlinx.serialization.Serializable

@Serializable
enum class TeamSide {
    HOME,
    AWAY,
    NONE,
}

@Serializable
data class Team(
    val id: String = "home",
    val name: String = "Équipe Domicile",
    val abbreviation: String = "DOM",
    val logoAssetId: String? = null,
    val logoPath: String? = null,
    val primaryColorHex: String = "#1D4ED8",
    val secondaryColorHex: String = "#FFFFFF",
)

@Serializable
data class MatchConfig(
    val matchId: String = "match_current",
    val title: String = "Match en direct",
    val competition: String = "Championnat",
    val stadium: String = "",
    val dateIso: String = "",
    val halfDurationMinutes: Int = 45,
    val periodCount: Int = 2,
    val halfTimeDurationMinutes: Int = 15,
)

@Serializable
enum class MatchPeriod(val shortLabel: String, val displayLabel: String) {
    NOT_STARTED("PRÉ", "Avant-match"),
    FIRST_HALF("1MT", "1ère mi-temps"),
    HALF_TIME("MT", "Mi-temps"),
    SECOND_HALF("2MT", "2ème mi-temps"),
    EXTRA_TIME_FIRST("PRO1", "Prolongation 1"),
    EXTRA_TIME_HALF_TIME("PMT", "Pause prolong."),
    EXTRA_TIME_SECOND("PRO2", "Prolongation 2"),
    FULL_TIME("FIN", "Fin de match"),
}

@Serializable
data class MatchClockState(
    val elapsedSeconds: Long = 0L,
    val addedTimeMinutes: Int = 0,
    val period: MatchPeriod = MatchPeriod.NOT_STARTED,
    val isRunning: Boolean = false,
) {
    val minutes: Int get() = (elapsedSeconds / 60L).toInt()
    val seconds: Int get() = (elapsedSeconds % 60L).toInt()

    fun formatMmSs(): String = "%02d:%02d".format(minutes, seconds)

    fun formatAddedTime(): String? = if (addedTimeMinutes > 0) "+$addedTimeMinutes'" else null
}

@Serializable
enum class MatchEventType(
    val labelFr: String,
    val bannerTitle: String,
    val accentHex: String,
    val requiresPlayer: Boolean = false,
    val defaultSide: TeamSide = TeamSide.NONE,
) {
    GOAL_HOME("But domicile", "BUT !", "#2ED56E", requiresPlayer = true, defaultSide = TeamSide.HOME),
    GOAL_AWAY("But extérieur", "BUT !", "#2ED56E", requiresPlayer = true, defaultSide = TeamSide.AWAY),
    CANCEL_GOAL("But annulé", "BUT ANNULÉ", "#EF4444", requiresPlayer = false, defaultSide = TeamSide.NONE),
    OFFSIDE("Hors-jeu", "HORS-JEU", "#F59E0B", requiresPlayer = false, defaultSide = TeamSide.NONE),
    PENALTY("Penalty", "PENALTY", "#8B5CF6", requiresPlayer = true, defaultSide = TeamSide.NONE),
    YELLOW_CARD("Carton jaune", "CARTON JAUNE", "#FACC15", requiresPlayer = true, defaultSide = TeamSide.NONE),
    RED_CARD("Carton rouge", "CARTON ROUGE", "#EF4444", requiresPlayer = true, defaultSide = TeamSide.NONE),
    SUBSTITUTION("Remplacement", "REMPLACEMENT", "#38BDF8", requiresPlayer = true, defaultSide = TeamSide.NONE),
    CORNER("Corner", "CORNER", "#2ED56E", requiresPlayer = false, defaultSide = TeamSide.NONE),
    THROW_IN("Touche", "TOUCHE", "#94A3B8", requiresPlayer = false, defaultSide = TeamSide.NONE),
    FREE_KICK("Coup franc", "COUP FRANC", "#F59E0B", requiresPlayer = false, defaultSide = TeamSide.NONE),
    MATCH_START("Coup d'envoi", "COUP D'ENVOI", "#6B35FF", requiresPlayer = false, defaultSide = TeamSide.NONE),
    HALF_TIME("Mi-temps", "MI-TEMPS", "#9340FF", requiresPlayer = false, defaultSide = TeamSide.NONE),
    SECOND_HALF_START("Début 2ème MT", "2ÈME MI-TEMPS", "#6B35FF", requiresPlayer = false, defaultSide = TeamSide.NONE),
    FULL_TIME("Fin de match", "FIN DE MATCH", "#F42A68", requiresPlayer = false, defaultSide = TeamSide.NONE),
    INSTANT_REPLAY("Replay instantané", "REPLAY", "#25F4EE", requiresPlayer = false, defaultSide = TeamSide.NONE),
}

@Serializable
data class MatchEvent(
    val id: String,
    val type: MatchEventType,
    val teamSide: TeamSide,
    val matchMinute: Int,
    val stoppageMinute: Int = 0,
    val playerName: String? = null,
    val shirtNumber: String? = null,
    val note: String? = null,
    val timestampMs: Long,
    val cancelledEventId: String? = null,
    val isCancelled: Boolean = false,
    val replayClipPath: String? = null,
) {
    fun formatMinute(): String = if (stoppageMinute > 0) "${matchMinute}+$stoppageMinute'" else "${matchMinute}'"

    fun formatPlayer(): String? {
        val num = shirtNumber?.trim()?.takeIf { it.isNotEmpty() }
        val name = playerName?.trim()?.takeIf { it.isNotEmpty() }
        return when {
            num != null && name != null -> "#$num $name"
            name != null -> name
            num != null -> "#$num"
            else -> null
        }
    }
}

@Serializable
enum class ScoreboardTemplate(val labelFr: String, val subtitleFr: String) {
    BROADCAST_PRO("Broadcast Pro", "Bandeau TV compact haut gauche"),
    COMPACT_PILL("Compact Pill", "Pilule épurée avec chronomètre"),
    DUAL_BAR("Dual Bar", "Double barre couleurs clubs"),
    GLASS_EDGE("Glass Edge", "Effet verre translucide moderne"),
    CLASSIC_CORNER("Classic Corner", "Format classique à score central"),
}

@Serializable
enum class GraphicAnimationStyle(val labelFr: String) {
    SLIDE("Glissement"),
    ZOOM_BURST("Zoom impact"),
    WIPE("Balayage"),
    FADE("Fondu"),
}

@Serializable
data class ScoreboardConfig(
    val visible: Boolean = true,
    val template: ScoreboardTemplate = ScoreboardTemplate.BROADCAST_PRO,
    /** Normalized anchor (0f = left/top, 1f = right/bottom). */
    val positionX: Float = 0.04f,
    val positionY: Float = 0.04f,
    val scale: Float = 1.0f,
    val backgroundColorHex: String = "#0E0E18",
    val accentColorHex: String = "#6B35FF",
    val textColorHex: String = "#FFFFFF",
    val backgroundAlpha: Float = 0.92f,
    val cornerRadiusDp: Float = 10f,
    val logoSizePx: Int = 44,
    val boldTypography: Boolean = true,
    val showClock: Boolean = true,
    val showPeriod: Boolean = true,
    val showAddedTime: Boolean = true,
    val animationStyle: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
)

@Serializable
data class CustomAnimationEntry(
    val id: String,
    val name: String,
    val assetId: String,
    val relativePath: String,
    val mimeType: String,
    val durationMs: Long = 3_500L,
    val isBundled: Boolean = false,
) {
    val isVideo: Boolean
        get() = mimeType.startsWith("video/", ignoreCase = true) ||
            relativePath.endsWith(".mp4", ignoreCase = true) ||
            relativePath.endsWith(".webm", ignoreCase = true)

    companion object {
        const val BUNDLED_DEFAULT_STINGER_ID = "bundled_default_stinger"
        const val BUNDLED_DEFAULT_STINGER_DURATION_MS = 3_008L

        fun bundledDefault(): CustomAnimationEntry = CustomAnimationEntry(
            id = BUNDLED_DEFAULT_STINGER_ID,
            name = "Flashback Football (Défaut)",
            assetId = BUNDLED_DEFAULT_STINGER_ID,
            relativePath = "raw/default_replay_stinger.mp4",
            mimeType = "video/mp4",
            durationMs = BUNDLED_DEFAULT_STINGER_DURATION_MS,
            isBundled = true,
        )
    }
}

@Serializable
enum class StingerPhase {
    NONE,
    INTRO_TO_REPLAY,
    OUTRO_TO_LIVE,
}

data class ActiveGraphicOverlay(
    val id: String,
    val type: MatchEventType,
    val title: String,
    val subtitle: String = "",
    val accentColorHex: String = type.accentHex,
    val style: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
    val startedAtMs: Long,
    val durationMs: Long = 3_800L,
    val teamSide: TeamSide = TeamSide.NONE,
    val persistent: Boolean = false,
) {
    fun progressAt(nowMs: Long): Float {
        if (durationMs <= 0L) return 1f
        val elapsed = (nowMs - startedAtMs).coerceAtLeast(0L)
        return (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun isExpired(nowMs: Long): Boolean = !persistent && (nowMs - startedAtMs) >= durationMs
}

@Serializable
enum class ReplayDurationOption(val seconds: Int, val label: String) {
    S5(5, "5 s"),
    S10(10, "10 s"),
    S15(15, "15 s"),
    S30(30, "30 s"),
}

@Serializable
enum class ReplaySpeedOption(val factor: Float, val label: String) {
    X1(1.0f, "1x"),
    X05(0.5f, "0.5x"),
    X025(0.25f, "0.25x"),
}

data class ReplayUiState(
    val bufferReadySeconds: Float = 0f,
    val maxBufferSeconds: Int = 30,
    val isCapturingBuffer: Boolean = false,
    val isPlayingReplay: Boolean = false,
    val selectedDuration: ReplayDurationOption = ReplayDurationOption.S10,
    val selectedSpeed: ReplaySpeedOption = ReplaySpeedOption.X05,
    val eventTitle: String = "REPLAY",
    val playbackProgress: Float = 0f,
    val lastSavedClipPath: String? = null,
    val statusMessage: String? = null,
    val stingerEnabled: Boolean = true,
    val selectedStingerId: String = CustomAnimationEntry.BUNDLED_DEFAULT_STINGER_ID,
    val stingerCutPointFraction: Float = 0.55f,
    val stingerAudioEnabled: Boolean = false,
    val stingerPhase: StingerPhase = StingerPhase.NONE,
    val stingerProgress: Float = 0f,
    val monitorSwapped: Boolean = false,
) {
    val isStingerActive: Boolean get() = stingerPhase != StingerPhase.NONE
}

@Serializable
data class SavedMatchRecord(
    val matchId: String,
    val config: MatchConfig,
    val homeTeam: Team,
    val awayTeam: Team,
    val homeScore: Int,
    val awayScore: Int,
    val events: List<MatchEvent>,
    val scoreboardConfig: ScoreboardConfig,
    val savedAtMs: Long,
)

data class MatchState(
    val config: MatchConfig = MatchConfig(),
    val homeTeam: Team = Team(
        id = "home",
        name = "Seddouk FC",
        abbreviation = "SED",
        primaryColorHex = "#6B35FF",
        secondaryColorHex = "#FFFFFF",
    ),
    val awayTeam: Team = Team(
        id = "away",
        name = "Visiteurs",
        abbreviation = "VIS",
        primaryColorHex = "#1877F2",
        secondaryColorHex = "#FFFFFF",
    ),
    val clock: MatchClockState = MatchClockState(),
    val events: List<MatchEvent> = emptyList(),
    val undoStack: List<List<MatchEvent>> = emptyList(),
    val redoStack: List<List<MatchEvent>> = emptyList(),
    val scoreboardConfig: ScoreboardConfig = ScoreboardConfig(),
    val graphicDurationMs: Long = 3_800L,
    val graphicStyle: GraphicAnimationStyle = GraphicAnimationStyle.SLIDE,
    val activeGraphic: ActiveGraphicOverlay? = null,
    val customAnimations: List<CustomAnimationEntry> = emptyList(),
    val replay: ReplayUiState = ReplayUiState(),
    val savedMatches: List<SavedMatchRecord> = emptyList(),
) {
    /** Official scores are ALWAYS derived from non-cancelled goal events so no double-count can occur. */
    val homeScore: Int get() = computeScore(events, TeamSide.HOME)
    val awayScore: Int get() = computeScore(events, TeamSide.AWAY)
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    companion object {
        fun computeScore(events: List<MatchEvent>, side: TeamSide): Int {
            val targetType = if (side == TeamSide.HOME) MatchEventType.GOAL_HOME else MatchEventType.GOAL_AWAY
            val cancelledIds = events
                .filter { it.type == MatchEventType.CANCEL_GOAL && !it.isCancelled }
                .mapNotNull { it.cancelledEventId }
                .toSet()
            return events.count { event ->
                event.type == targetType &&
                    !event.isCancelled &&
                    event.id !in cancelledIds
            }
        }
    }
}
