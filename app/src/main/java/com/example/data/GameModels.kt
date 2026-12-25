package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AwaySapphire
import com.example.ui.theme.AwaySapphireDark
import com.example.ui.theme.AwaySapphireLight
import com.example.ui.theme.BrassGold
import com.example.ui.theme.HomeCrimson
import com.example.ui.theme.HomeCrimsonDark
import com.example.ui.theme.HomeCrimsonLight
import com.example.ui.theme.IvoryChalk
import kotlin.math.sqrt

enum class BoardMode(val id: String, val label: String) {
    FOOSBALL("foosball", "Rod Foosball"),
    FLICK("flick", "Flick Disc");

    companion object {
        fun fromId(raw: String?): BoardMode = entries.firstOrNull { it.id == raw } ?: FOOSBALL
    }
}

enum class Team {
    HOME,
    AWAY;

    fun opposite(): Team = if (this == HOME) AWAY else HOME
}

enum class GameMode {
    VS_AI,
    PASS_AND_PLAY,
    ONLINE_HOST,
    ONLINE_GUEST
}

enum class Difficulty(val label: String, val accuracyNoiseRad: Float, val powerScale: Float, val thinkDelayMs: Long) {
    ROOKIE("Rookie", 0.22f, 0.80f, 900L),
    PRO("Pro", 0.10f, 0.94f, 650L),
    LEGEND("Legend", 0.03f, 1.02f, 450L)
}

enum class MatchFormat(val label: String, val targetGoals: Int?, val durationSeconds: Int?) {
    FIRST_TO_3("First to 3", 3, null),
    FIRST_TO_5("First to 5", 5, null),
    BLITZ_90("90s Blitz", null, 90)
}

enum class Formation(val label: String) {
    BALANCED("1-2-2"),
    ATTACK("1-1-3"),
    WALL("2-2-1")
}

enum class BoardTheme(val label: String) {
    CLASSIC("Foosball"),
    WALNUT("Walnut"),
    MIDNIGHT("Midnight"),
    OAK("Nordic Oak")
}

enum class CameraPreset(val label: String, val tiltDeg: Float, val yawDeg: Float, val zoom: Float) {
    BROADCAST("Broadcast", 44f, 0f, 1.02f),
    LOW_3D("Low 3D", 28f, -6f, 1.12f),
    OVERHEAD("Overhead", 76f, 0f, 0.96f)
}

enum class GraphicsQuality(
    val label: String,
    val tagline: String,
    val shadowLevel: Int, // 2 = soft multi-layer, 1 = standard, 0 = fast minimal
    val reflectionsEnabled: Boolean,
    val particleScale: Float,
    val maxTrailPoints: Int,
    val targetFps: Int,
    val renderScale: Float,
    val specBadge: String
) {
    QUALITY(
        label = "Quality",
        tagline = "Soft shadows, glossy reflections, full particles",
        shadowLevel = 2,
        reflectionsEnabled = true,
        particleScale = 1.0f,
        maxTrailPoints = 14,
        targetFps = 60,
        renderScale = 1.0f,
        specBadge = "60 FPS • 100%"
    ),
    BALANCED(
        label = "Balanced",
        tagline = "Crisp visuals with smooth battery balance",
        shadowLevel = 1,
        reflectionsEnabled = true,
        particleScale = 0.65f,
        maxTrailPoints = 8,
        targetFps = 60,
        renderScale = 0.90f,
        specBadge = "60 FPS • 90%"
    ),
    PERFORMANCE(
        label = "Performance",
        tagline = "Fast shadows, matte finish, max battery savings",
        shadowLevel = 0,
        reflectionsEnabled = false,
        particleScale = 0.3f,
        maxTrailPoints = 4,
        targetFps = 30,
        renderScale = 0.75f,
        specBadge = "30 FPS • 75%"
    )
}

enum class AppScreen {
    HOME,
    ONLINE_LOBBY,
    STADIUMS,
    PLAYING
}

enum class MatchPhase {
    KICKOFF,
    READY,
    AIMING,
    AI_THINKING,
    SIMULATING,
    GOAL_CELEBRATION,
    PAUSED,
    FULL_TIME
}

enum class BannerType {
    KICKOFF,
    GOAL_HOME,
    GOAL_AWAY,
    WOODWORK,
    SAVE
}

data class Vec2(val x: Float = 0f, val y: Float = 0f) {
    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(s: Float) = Vec2(x * s, y * s)
    fun length(): Float = sqrt(x * x + y * y)
    fun lengthSq(): Float = x * x + y * y
    fun normalized(): Vec2 {
        val len = length()
        return if (len > 1e-6f) Vec2(x / len, y / len) else Vec2(0f, 0f)
    }
    fun dot(other: Vec2): Float = x * other.x + y * other.y
}

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(other: Vec3) = Vec3(x + other.x, y + other.y, z + other.z)
    operator fun minus(other: Vec3) = Vec3(x - other.x, y - other.y, z - other.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

data class Pawn(
    val id: Int,
    val team: Team,
    val number: Int,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val radius: Float = BoardDimensions.PAWN_RADIUS,
    val height: Float = BoardDimensions.PAWN_HEIGHT,
    val isGoalkeeper: Boolean = false,
    val hitFlash: Float = 0f
)

/**
 * A classic foosball rod carrying 1, 2, 5, or 3 articulated miniature players.
 * Rods lie vertically along the Y axis and sit at fixed X positions across the landscape table.
 */
data class FoosballRod(
    val team: Team,
    val rodIndex: Int, // 0=Goalie, 1=Defense, 2=Midfield, 3=Attack
    val label: String,
    val worldX: Float,
    val figureBaseYs: List<Float>,
    val offsetY: Float = 0f,
    val maxSlideY: Float,
    val kickTimer: Float = 0f, // >0 during kick swing animation (0..KICK_DURATION)
    val kickAngleRad: Float = 0f,
    val lastVelY: Float = 0f
)

data class Ball(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val vz: Float = 0f,
    val radius: Float = BoardDimensions.BALL_RADIUS,
    val spinX: Float = 0f,
    val spinY: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val trail: List<Vec3> = emptyList()
)

data class Particle(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val color: Color,
    val size: Float,
    val life: Float,
    val maxLife: Float,
    val isConfetti: Boolean = false,
    val spin: Float = 0f
)

data class AimState(
    val pawnId: Int,
    val dirX: Float,
    val dirY: Float,
    val power: Float
)

data class ActiveBanner(
    val type: BannerType,
    val text: String,
    val remainingSec: Float,
    val totalSec: Float
)

data class FloatingEmoji(
    val id: String,
    val emoji: String,
    val team: Team,
    val progress: Float = 0f, // 0..1 rising fade
    val xOffsetFraction: Float = 0f
)

data class ClubStats(
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val goalsScored: Int = 0,
    val goalsConceded: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0
)

data class UserPreferences(
    val soundEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val whistleEnabled: Boolean = true,
    val masterVolume: Float = 0.85f,
    val sfxVolume: Float = 0.90f,
    val whistleVolume: Float = 0.75f,
    val hapticsEnabled: Boolean = true,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.BALANCED,
    val cameraPreset: CameraPreset = CameraPreset.BROADCAST,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val boardMode: BoardMode = BoardMode.FOOSBALL,
    val formation: Formation = Formation.BALANCED,
    val difficulty: Difficulty = Difficulty.PRO,
    val matchFormat: MatchFormat = MatchFormat.FIRST_TO_5
)

data class MatchConfig(
    val mode: GameMode = GameMode.VS_AI,
    val boardMode: BoardMode = BoardMode.FOOSBALL,
    val difficulty: Difficulty = Difficulty.PRO,
    val format: MatchFormat = MatchFormat.FIRST_TO_5,
    val homeFormation: Formation = Formation.BALANCED,
    val awayFormation: Formation = Formation.BALANCED,
    val boardTheme: BoardTheme = BoardTheme.CLASSIC,
    val onlineMatchId: String? = null,
    val onlineRoomCode: String? = null,
    val homePlayerName: String = "HOME",
    val awayPlayerName: String = "AWAY"
)

data class MatchSnapshot(
    val boardMode: BoardMode = BoardMode.FOOSBALL,
    val pawns: List<Pawn> = emptyList(),
    val homeRods: List<FoosballRod> = emptyList(),
    val awayRods: List<FoosballRod> = emptyList(),
    val activeRodHome: Int = 2,
    val activeRodAway: Int = 2,
    val selectedFlickPawnId: Int? = null,
    val flickAimAngleRad: Float = 0f,
    val flickChargePower: Float = 0f,
    val isChargingFlick: Boolean = false,
    val ball: Ball = Ball(),
    val particles: List<Particle> = emptyList(),
    val homeScore: Int = 0,
    val awayScore: Int = 0,
    val activeTeam: Team = Team.HOME,
    val phase: MatchPhase = MatchPhase.READY,
    val aimState: AimState? = null,
    val banner: ActiveBanner? = null,
    val remainingSeconds: Int = 90,
    val netRippleHome: Float = 0f,
    val netRippleAway: Float = 0f,
    val lastGoalTeam: Team? = null,
    val winner: Team? = null,
    val turnCount: Int = 0,
    val shotCountHome: Int = 0,
    val shotCountAway: Int = 0,
    val cameraShake: Float = 0f
)

data class BoardPalette(
    val turfLight: Color,
    val turfDark: Color,
    val turfApron: Color,
    val chalkLine: Color,
    val frameTop: Color,
    val frameTopHighlight: Color,
    val frameSideLeft: Color,
    val frameSideRight: Color,
    val frameSideFront: Color,
    val frameInnerWall: Color,
    val cornerBrass: Color,
    val legColor: Color,
    val netColor: Color,
    val postColor: Color,
    val homePrimary: Color,
    val homeLight: Color,
    val homeDark: Color,
    val awayPrimary: Color,
    val awayLight: Color,
    val awayDark: Color,
    val accentGold: Color,
    val showLegs: Boolean = false,
    val isFoosballClassic: Boolean = false
)

fun BoardTheme.toPalette(): BoardPalette = when (this) {
    // Inspired directly by the user's attached classic foosball cabinet photo!
    BoardTheme.CLASSIC -> BoardPalette(
        turfLight = Color(0xFF28824B),
        turfDark = Color(0xFF1F6E3E),
        turfApron = Color(0xFF15532E),
        chalkLine = Color(0xFFF3F5EE),
        frameTop = Color(0xFFD9262B),          // Bold glossy crimson red rounded rail
        frameTopHighlight = Color(0xFFFF5A5E), // Specular red rim highlight
        frameSideLeft = Color(0xFFD5A66C),     // Blond maple/birch cabinet wall
        frameSideRight = Color(0xFFB3834C),    // Shaded birch side
        frameSideFront = Color(0xFFE4BE8A),    // Bright blond maple front panel
        frameInnerWall = Color(0xFFC99D64),    // Warm light wood interior lining
        cornerBrass = Color(0xFFE2E6EC),       // Brushed chrome trim
        legColor = Color(0xFF1D2025),          // Matte obsidian black angled A-frame legs
        netColor = Color(0xE0F2F4F0),
        postColor = Color(0xFFF4F6F8),
        homePrimary = Color(0xFFD9262B),       // Classic Foosball Red team
        homeLight = Color(0xFFFF5C61),
        homeDark = Color(0xFF8C1418),
        awayPrimary = Color(0xFF1D56A6),       // Classic Foosball Royal Blue team
        awayLight = Color(0xFF4D89DB),
        awayDark = Color(0xFF0E2F63),
        accentGold = BrassGold,
        showLegs = true,
        isFoosballClassic = true
    )
    BoardTheme.WALNUT -> BoardPalette(
        turfLight = Color(0xFF2B8C52),
        turfDark = Color(0xFF217443),
        turfApron = Color(0xFF195834),
        chalkLine = Color(0xFFEFF0E6),
        frameTop = Color(0xFF5A3720),
        frameTopHighlight = Color(0xFF7B4E2E),
        frameSideLeft = Color(0xFF422615),
        frameSideRight = Color(0xFF2B180C),
        frameSideFront = Color(0xFF331D10),
        frameInnerWall = Color(0xFF4B2D19),
        cornerBrass = BrassGold,
        legColor = Color(0xFF24160D),
        netColor = Color(0xDCEAE8DF),
        postColor = IvoryChalk,
        homePrimary = HomeCrimson,
        homeLight = HomeCrimsonLight,
        homeDark = HomeCrimsonDark,
        awayPrimary = AwaySapphire,
        awayLight = AwaySapphireLight,
        awayDark = AwaySapphireDark,
        accentGold = BrassGold,
        showLegs = true
    )
    BoardTheme.MIDNIGHT -> BoardPalette(
        turfLight = Color(0xFF1C5F5B),
        turfDark = Color(0xFF154B48),
        turfApron = Color(0xFF0E3432),
        chalkLine = Color(0xFFD5F2EE),
        frameTop = Color(0xFF222A33),
        frameTopHighlight = Color(0xFF394654),
        frameSideLeft = Color(0xFF192028),
        frameSideRight = Color(0xFF10151A),
        frameSideFront = Color(0xFF141A21),
        frameInnerWall = Color(0xFF28323D),
        cornerBrass = Color(0xFFE2BE6B),
        legColor = Color(0xFF0D1116),
        netColor = Color(0xCCD5F2EE),
        postColor = Color(0xFFF0F6F5),
        homePrimary = Color(0xFFE84A5F),
        homeLight = Color(0xFFFF7B8B),
        homeDark = Color(0xFF941B2D),
        awayPrimary = Color(0xFF3D9DF5),
        awayLight = Color(0xFF7BC1FF),
        awayDark = Color(0xFF164F88),
        accentGold = Color(0xFF66E4C9),
        showLegs = true
    )
    BoardTheme.OAK -> BoardPalette(
        turfLight = Color(0xFF438E4C),
        turfDark = Color(0xFF377940),
        turfApron = Color(0xFF2A5E31),
        chalkLine = Color(0xFFF7F4EA),
        frameTop = Color(0xFFA98356),
        frameTopHighlight = Color(0xFFC9A271),
        frameSideLeft = Color(0xFF8A6840),
        frameSideRight = Color(0xFF664B2C),
        frameSideFront = Color(0xFF785A36),
        frameInnerWall = Color(0xFF916E45),
        cornerBrass = Color(0xFFE5C471),
        legColor = Color(0xFF3E3122),
        netColor = Color(0xDCF7F4EA),
        postColor = IvoryChalk,
        homePrimary = Color(0xFFD94E3B),
        homeLight = Color(0xFFF47C6A),
        homeDark = Color(0xFF8A2215),
        awayPrimary = Color(0xFF2C5FA8),
        awayLight = Color(0xFF5D8CD0),
        awayDark = Color(0xFF153463),
        accentGold = BrassGold,
        showLegs = true
    )
}

/**
 * Landscape tabletop world coordinates:
 * X = pitch LENGTH (Left -1.52 = Home Goal, Right +1.52 = Away Goal)
 * Y = pitch WIDTH (Front -0.92, Back +0.92)
 * Z = height above pitch surface
 */
object BoardDimensions {
    const val PITCH_HALF_L = 1.50f // X axis: -1.50 to +1.50
    const val PITCH_HALF_W = 0.92f // Y axis: -0.92 to +0.92
    const val CABINET_RIM = 0.135f
    const val CABINET_HEIGHT = 0.24f
    const val INNER_WALL_HEIGHT = 0.135f
    const val CORNER_CUT = 0.14f

    const val GOAL_HALF_W = 0.30f
    const val GOAL_DEPTH = 0.20f
    const val GOAL_HEIGHT = 0.22f
    const val POST_RADIUS = 0.020f

    const val PAWN_RADIUS = 0.092f
    const val PAWN_HEIGHT = 0.068f
    const val BALL_RADIUS = 0.056f

    const val ROD_HEIGHT_Z = 0.155f
    const val ROD_RADIUS = 0.015f
    const val FIGURE_HIT_RADIUS_X = 0.048f
    const val FIGURE_HIT_RADIUS_Y = 0.072f
    const val KICK_DURATION_SEC = 0.24f

    const val MAX_FLICK_SPEED = 4.65f
    const val MIN_FLICK_SPEED = 0.65f
    const val MAX_PULL_DISTANCE = 0.55f

    val ALLOWED_EMOJIS = listOf("⚽", "🔥", "😂", "👏", "😮", "🏆")
    val QUICK_CHAT_PHRASES = listOf("Good game!", "Nice shot!", "What a save!", "Rematch?", "GLHF!")
}

/** Classic tournament 8-rod foosball layout across the landscape pitch. */
fun defaultFoosballRods(team: Team): List<FoosballRod> {
    return if (team == Team.HOME) {
        listOf(
            FoosballRod(
                team = Team.HOME,
                rodIndex = 0,
                label = "GK",
                worldX = -1.25f,
                figureBaseYs = listOf(0f),
                maxSlideY = 0.42f
            ),
            FoosballRod(
                team = Team.HOME,
                rodIndex = 1,
                label = "DEF",
                worldX = -0.88f,
                figureBaseYs = listOf(-0.34f, 0.34f),
                maxSlideY = 0.40f
            ),
            FoosballRod(
                team = Team.HOME,
                rodIndex = 2,
                label = "MID",
                worldX = -0.18f,
                figureBaseYs = listOf(-0.62f, -0.31f, 0f, 0.31f, 0.62f),
                maxSlideY = 0.19f
            ),
            FoosballRod(
                team = Team.HOME,
                rodIndex = 3,
                label = "ATK",
                worldX = 0.52f,
                figureBaseYs = listOf(-0.44f, 0f, 0.44f),
                maxSlideY = 0.33f
            )
        )
    } else {
        listOf(
            FoosballRod(
                team = Team.AWAY,
                rodIndex = 0,
                label = "GK",
                worldX = 1.25f,
                figureBaseYs = listOf(0f),
                maxSlideY = 0.42f
            ),
            FoosballRod(
                team = Team.AWAY,
                rodIndex = 1,
                label = "DEF",
                worldX = 0.88f,
                figureBaseYs = listOf(-0.34f, 0.34f),
                maxSlideY = 0.40f
            ),
            FoosballRod(
                team = Team.AWAY,
                rodIndex = 2,
                label = "MID",
                worldX = 0.18f,
                figureBaseYs = listOf(-0.62f, -0.31f, 0f, 0.31f, 0.62f),
                maxSlideY = 0.19f
            ),
            FoosballRod(
                team = Team.AWAY,
                rodIndex = 3,
                label = "ATK",
                worldX = -0.52f,
                figureBaseYs = listOf(-0.44f, 0f, 0.44f),
                maxSlideY = 0.33f
            )
        )
    }
}

/** Landscape Flick Disc starting formations (Home left -> Right, Away right -> Left). */
fun formationPositions(team: Team, formation: Formation): List<Triple<Int, Float, Float>> {
    val sign = if (team == Team.HOME) -1f else 1f
    val base = when (formation) {
        Formation.BALANCED -> listOf(
            Triple(1, 1.22f, 0f),
            Triple(2, 0.78f, -0.40f),
            Triple(3, 0.78f, 0.40f),
            Triple(4, 0.34f, -0.28f),
            Triple(5, 0.34f, 0.28f)
        )
        Formation.ATTACK -> listOf(
            Triple(1, 1.22f, 0f),
            Triple(2, 0.80f, 0f),
            Triple(3, 0.36f, -0.48f),
            Triple(4, 0.24f, 0f),
            Triple(5, 0.36f, 0.48f)
        )
        Formation.WALL -> listOf(
            Triple(1, 1.22f, -0.22f),
            Triple(2, 1.22f, 0.22f),
            Triple(3, 0.68f, -0.44f),
            Triple(4, 0.68f, 0.44f),
            Triple(5, 0.30f, 0f)
        )
    }
    return base.map { (num, x, y) -> Triple(num, x * sign, if (team == Team.HOME) y else -y) }
}
