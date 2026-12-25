package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ads.AdLoadState
import com.example.ads.RewardedAdManager
import com.example.audio.TableAudioEngine
import com.example.data.ActiveBanner
import com.example.data.AimState
import com.example.data.AppScreen
import com.example.data.Ball
import com.example.data.BannerType
import com.example.data.BoardDimensions
import com.example.data.BoardMode
import com.example.data.BoardTheme
import com.example.data.CameraPreset
import com.example.data.ClubStats
import com.example.data.Difficulty
import com.example.data.FloatingEmoji
import com.example.data.Formation
import com.example.data.GameMode
import com.example.data.GraphicsQuality
import com.example.data.MatchConfig
import com.example.data.MatchFormat
import com.example.data.MatchPhase
import com.example.data.MatchSnapshot
import com.example.data.Pawn
import com.example.data.PreferencesRepository
import com.example.data.StadiumCatalog
import com.example.data.StadiumSpec
import com.example.data.Team
import com.example.data.UserPreferences
import com.example.data.defaultFoosballRods
import com.example.data.formationPositions
import com.example.engine.FoosballPhysics
import com.example.engine.FootballAi
import com.example.engine.PhysicsEngine
import com.example.engine.PhysicsEvent
import com.example.firebase.ChatMessageDoc
import com.example.firebase.OnlineMatchDoc
import com.example.firebase.OnlineRepository
import com.example.firebase.OnlineUserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class HapticCue {
    SELECT,
    FLICK,
    KICK,
    POST,
    GOAL,
    LIGHT_TICK
}

class PitchViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PreferencesRepository(application.applicationContext)
    private val onlineRepo = OnlineRepository(application.applicationContext)
    val adManager = RewardedAdManager(application.applicationContext)
    val adLoadState: StateFlow<AdLoadState> = adManager.state
    val audio = TableAudioEngine()

    private val _screen = MutableStateFlow(AppScreen.HOME)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _preferences = MutableStateFlow(UserPreferences())
    val preferences: StateFlow<UserPreferences> = _preferences.asStateFlow()

    private val _stats = MutableStateFlow(ClubStats())
    val stats: StateFlow<ClubStats> = _stats.asStateFlow()

    private val _config = MutableStateFlow(MatchConfig())
    val config: StateFlow<MatchConfig> = _config.asStateFlow()

    private val _snapshot = MutableStateFlow(buildInitialSnapshot(_config.value, Team.HOME))
    val snapshot: StateFlow<MatchSnapshot> = _snapshot.asStateFlow()

    // Live camera state (smoothly animated toward targetPreset + optional user orbit offset)
    private val _camTilt = MutableStateFlow(CameraPreset.BROADCAST.tiltDeg)
    val camTilt: StateFlow<Float> = _camTilt.asStateFlow()

    private val _camYaw = MutableStateFlow(0f)
    val camYaw: StateFlow<Float> = _camYaw.asStateFlow()

    private val _camZoom = MutableStateFlow(CameraPreset.BROADCAST.zoom)
    val camZoom: StateFlow<Float> = _camZoom.asStateFlow()

    private val _pulsePhase = MutableStateFlow(0f)
    val pulsePhase: StateFlow<Float> = _pulsePhase.asStateFlow()

    // Online & social state
    private val _onlineProfile = MutableStateFlow<OnlineUserProfile?>(null)
    val onlineProfile: StateFlow<OnlineUserProfile?> = _onlineProfile.asStateFlow()

    private val _onlineMatch = MutableStateFlow<OnlineMatchDoc?>(null)
    val onlineMatch: StateFlow<OnlineMatchDoc?> = _onlineMatch.asStateFlow()

    private val _onlineMessages = MutableStateFlow<List<ChatMessageDoc>>(emptyList())
    val onlineMessages: StateFlow<List<ChatMessageDoc>> = _onlineMessages.asStateFlow()

    private val _floatingEmojis = MutableStateFlow<List<FloatingEmoji>>(emptyList())
    val floatingEmojis: StateFlow<List<FloatingEmoji>> = _floatingEmojis.asStateFlow()

    private val _isOnlineBusy = MutableStateFlow(false)
    val isOnlineBusy: StateFlow<Boolean> = _isOnlineBusy.asStateFlow()

    private val _onlineError = MutableStateFlow<String?>(null)
    val onlineError: StateFlow<String?> = _onlineError.asStateFlow()

    private val _unreadChatCount = MutableStateFlow(0)
    val unreadChatCount: StateFlow<Int> = _unreadChatCount.asStateFlow()

    private val _chatDrawerOpen = MutableStateFlow(false)
    val chatDrawerOpen: StateFlow<Boolean> = _chatDrawerOpen.asStateFlow()

    // Coins & custom stadiums state
    private val _lastMatchEarnedCoin = MutableStateFlow(false)
    val lastMatchEarnedCoin: StateFlow<Boolean> = _lastMatchEarnedCoin.asStateFlow()

    private val _stadiumMessage = MutableStateFlow<String?>(null)
    val stadiumMessage: StateFlow<String?> = _stadiumMessage.asStateFlow()

    private val _isStadiumBusy = MutableStateFlow(false)
    val isStadiumBusy: StateFlow<Boolean> = _isStadiumBusy.asStateFlow()

    private val _haptics = MutableSharedFlow<HapticCue>(extraBufferCapacity = 16)
    val haptics: SharedFlow<HapticCue> = _haptics.asSharedFlow()

    // Input & camera trackers
    private var userYawOffset = 0f
    private var userTiltOffset = 0f
    private var targetPreset = CameraPreset.BROADCAST

    private var homeSlideDir = 0
    private var awaySlideDir = 0
    private var flickAimRotateDir = 0
    private var guestKickSeqCounter = 0L
    private var lastAppliedGuestKickSeq = 0L
    private var lastAppliedFlickSync: String? = null
    private var lastHostPushTimeSec = 0f
    private var lastGuestPushTimeSec = 0f
    private var seenReactionIds = mutableSetOf<String>()
    private var lastObservedMsgCount = 0

    // Coroutine jobs
    private var aiJob: Job? = null
    private var onlineMatchJob: Job? = null
    private var onlineMessagesJob: Job? = null
    private var onlineReactionsJob: Job? = null

    private var phaseTimerSec = 0f
    private var matchClockAccum = 0f
    private var statsRecordedForCurrentMatch = false
    private var lastPostEventTime = 0f
    private var simTimeSec = 0f
    private var activeAimPawnId: Int? = null
    private var phaseBeforePause: MatchPhase = MatchPhase.READY
    private var autoPausedForSettings = false
    private var frameAccumSec = 0f

    init {
        viewModelScope.launch {
            repo.preferencesFlow.collect { prefs ->
                _preferences.value = prefs
                audio.enabled = prefs.soundEnabled
                audio.sfxEnabled = prefs.sfxEnabled
                audio.whistleEnabled = prefs.whistleEnabled
                audio.masterVolume = prefs.masterVolume
                audio.sfxVolume = prefs.sfxVolume
                audio.whistleVolume = prefs.whistleVolume
                targetPreset = prefs.cameraPreset
                _config.update {
                    if (_screen.value == AppScreen.PLAYING) it else it.copy(
                        boardTheme = prefs.boardTheme,
                        boardMode = prefs.boardMode,
                        homeFormation = prefs.formation,
                        difficulty = prefs.difficulty,
                        format = prefs.matchFormat
                    )
                }
                if (_screen.value != AppScreen.PLAYING && _snapshot.value.boardMode != prefs.boardMode) {
                    _snapshot.value = buildInitialSnapshot(_config.value.copy(boardMode = prefs.boardMode), Team.HOME)
                }
            }
        }
        viewModelScope.launch {
            repo.statsFlow.collect { _stats.value = it }
        }
    }

    fun localTeam(): Team = if (_config.value.mode == GameMode.ONLINE_GUEST) Team.AWAY else Team.HOME

    /** Called every Compose frame via withFrameNanos for physics, camera & emoji bubbles with FPS pacing. */
    fun onFrame(dtSec: Float) {
        val rawDt = dtSec.coerceIn(0.001f, 0.045f)
        val targetFps = _preferences.value.graphicsQuality.targetFps
        val minStep = if (targetFps < 60) 1f / targetFps.toFloat() else 0f
        frameAccumSec += rawDt
        if (minStep > 0f && frameAccumSec < minStep) return
        val dt = frameAccumSec.coerceIn(0.001f, 0.06f)
        frameAccumSec = 0f

        simTimeSec += dt
        _pulsePhase.value = simTimeSec

        // Advance floating emoji bubbles on all screens
        if (_floatingEmojis.value.isNotEmpty()) {
            _floatingEmojis.update { list ->
                list.mapNotNull { item ->
                    val next = item.progress + dt * 0.42f
                    if (next >= 1f) null else item.copy(progress = next)
                }
            }
        }

        // Smooth camera interpolation
        if (_screen.value == AppScreen.HOME || _screen.value == AppScreen.ONLINE_LOBBY || _screen.value == AppScreen.STADIUMS) {
            val targetYaw = sin(simTimeSec * 0.25f) * 20f
            val targetTilt = 38f + sin(simTimeSec * 0.19f) * 5f
            _camYaw.value += (targetYaw - _camYaw.value) * (dt * 3.2f)
            _camTilt.value += (targetTilt - _camTilt.value) * (dt * 3.2f)
            _camZoom.value += (0.94f - _camZoom.value) * (dt * 3.2f)
            return
        }

        val desiredTilt = (targetPreset.tiltDeg + userTiltOffset).coerceIn(22f, 82f)
        val desiredYaw = (targetPreset.yawDeg + userYawOffset).coerceIn(-55f, 55f)
        _camTilt.value += (desiredTilt - _camTilt.value) * (dt * 7.5f)
        _camYaw.value += (desiredYaw - _camYaw.value) * (dt * 7.5f)
        _camZoom.value += (targetPreset.zoom - _camZoom.value) * (dt * 7.5f)

        val snap = _snapshot.value
        if (snap.phase == MatchPhase.PAUSED || snap.phase == MatchPhase.FULL_TIME) {
            if (snap.phase == MatchPhase.FULL_TIME && snap.particles.isNotEmpty()) {
                val res = PhysicsEngine.step(snap.pawns, snap.ball, snap.particles, dt, goalCelebrationOnly = true)
                _snapshot.update {
                    it.copy(
                        particles = res.particles,
                        netRippleHome = (it.netRippleHome - dt * 1.4f).coerceAtLeast(0f),
                        netRippleAway = (it.netRippleAway - dt * 1.4f).coerceAtLeast(0f),
                        cameraShake = (it.cameraShake - dt * 2.8f).coerceAtLeast(0f)
                    )
                }
            }
            return
        }

        if (snap.boardMode == BoardMode.FOOSBALL) {
            stepFoosballFrame(snap, dt)
        } else {
            stepFlickDiscFrame(snap, dt)
        }
    }

    private fun stepFoosballFrame(snap: MatchSnapshot, dt: Float) {
        val cfg = _config.value
        val nextBanner = snap.banner?.let { b ->
            val rem = b.remainingSec - dt
            if (rem <= 0f) null else b.copy(remainingSec = rem)
        }
        val nextRippleHome = (snap.netRippleHome - dt * 1.35f).coerceAtLeast(0f)
        val nextRippleAway = (snap.netRippleAway - dt * 1.35f).coerceAtLeast(0f)
        val nextShake = (snap.cameraShake - dt * 3.0f).coerceAtLeast(0f)

        // Blitz countdown clock
        var nextRemainingSec = snap.remainingSeconds
        val isOnline = cfg.mode == GameMode.ONLINE_HOST || cfg.mode == GameMode.ONLINE_GUEST
        val isBlitz = !isOnline && cfg.format.durationSeconds != null
        if (isBlitz && snap.phase != MatchPhase.KICKOFF && snap.phase != MatchPhase.GOAL_CELEBRATION) {
            matchClockAccum += dt
            if (matchClockAccum >= 1f) {
                matchClockAccum -= 1f
                nextRemainingSec = (nextRemainingSec - 1).coerceAtLeast(0)
                if (nextRemainingSec == 0) {
                    finishMatch(snap.homeScore, snap.awayScore)
                    return
                }
            }
        }

        if (snap.phase == MatchPhase.KICKOFF) {
            phaseTimerSec -= dt
            val nextPhase = if (phaseTimerSec <= 0f) MatchPhase.READY else MatchPhase.KICKOFF
            _snapshot.update {
                it.copy(
                    phase = nextPhase,
                    banner = nextBanner,
                    netRippleHome = nextRippleHome,
                    netRippleAway = nextRippleAway,
                    cameraShake = nextShake
                )
            }
            return
        }

        if (snap.phase == MatchPhase.GOAL_CELEBRATION) {
            val res = FoosballPhysics.step(
                homeRodsIn = snap.homeRods,
                awayRodsIn = snap.awayRods,
                homeSlideDir = 0,
                homeActiveRod = snap.activeRodHome,
                awaySlideDir = 0,
                awayActiveRod = snap.activeRodAway,
                ballIn = snap.ball,
                particlesIn = snap.particles,
                dtSec = dt,
                goalCelebrationOnly = true
            )
            phaseTimerSec -= dt
            if (phaseTimerSec <= 0f) {
                val targetGoals = if (isOnline) {
                    (_onlineMatch.value?.targetGoals ?: 5L).toInt()
                } else {
                    cfg.format.targetGoals
                }
                if (targetGoals != null && (snap.homeScore >= targetGoals || snap.awayScore >= targetGoals)) {
                    finishMatch(snap.homeScore, snap.awayScore)
                } else {
                    val kickoffTeam = snap.lastGoalTeam?.opposite() ?: Team.HOME
                    resetPositionsForKickoff(kickoffTeam, snap.homeScore, snap.awayScore, nextRemainingSec)
                    if (cfg.mode == GameMode.ONLINE_HOST) pushHostSnapshotNow()
                }
            } else {
                _snapshot.update {
                    it.copy(
                        homeRods = res.homeRods,
                        awayRods = res.awayRods,
                        ball = res.ball,
                        particles = res.particles,
                        banner = nextBanner,
                        netRippleHome = maxOf(nextRippleHome, res.netRippleHomeDelta),
                        netRippleAway = maxOf(nextRippleAway, res.netRippleAwayDelta),
                        cameraShake = nextShake
                    )
                }
            }
            return
        }

        // Guest mode: interpolate authoritative host ball & home rods, keep local away rod responsive
        if (cfg.mode == GameMode.ONLINE_GUEST) {
            val remote = _onlineMatch.value
            val blend = (dt * 11f).coerceIn(0f, 1f)
            val targetBall = if (remote != null) {
                snap.ball.copy(
                    x = snap.ball.x + (remote.ballX.toFloat() - snap.ball.x) * blend,
                    y = snap.ball.y + (remote.ballY.toFloat() - snap.ball.y) * blend,
                    z = snap.ball.z + (remote.ballZ.toFloat() - snap.ball.z) * blend,
                    vx = remote.ballVx.toFloat(),
                    vy = remote.ballVy.toFloat()
                )
            } else snap.ball

            val updatedHomeRods = if (remote != null && remote.homeRodOffsets.size == 4 && remote.homeRodKick.size == 4) {
                snap.homeRods.mapIndexed { idx, r ->
                    r.copy(
                        offsetY = r.offsetY + (remote.homeRodOffsets[idx].toFloat() - r.offsetY) * blend,
                        kickAngleRad = remote.homeRodKick[idx].toFloat()
                    )
                }
            } else snap.homeRods

            // Predict local away rod slide & kick animation immediately for snappy thumb feel
            val localStep = FoosballPhysics.step(
                homeRodsIn = updatedHomeRods,
                awayRodsIn = snap.awayRods,
                homeSlideDir = 0,
                homeActiveRod = snap.activeRodHome,
                awaySlideDir = awaySlideDir,
                awayActiveRod = snap.activeRodAway,
                ballIn = targetBall,
                particlesIn = snap.particles,
                dtSec = dt,
                goalCelebrationOnly = true
            )

            // Detect score change from host
            val newHomeScore = remote?.homeScore?.toInt() ?: snap.homeScore
            val newAwayScore = remote?.awayScore?.toInt() ?: snap.awayScore
            val goalJustScored = newHomeScore > snap.homeScore || newAwayScore > snap.awayScore
            var banner = nextBanner
            if (goalJustScored) {
                audio.playGoalFanfare()
                emitHaptic(HapticCue.GOAL)
                val scorer = if (newHomeScore > snap.homeScore) Team.HOME else Team.AWAY
                val bType = if (scorer == Team.HOME) BannerType.GOAL_HOME else BannerType.GOAL_AWAY
                banner = ActiveBanner(bType, "GOAL!", 1.8f, 1.8f)
            }

            _snapshot.update {
                it.copy(
                    homeRods = updatedHomeRods,
                    awayRods = localStep.awayRods,
                    ball = targetBall,
                    particles = localStep.particles,
                    homeScore = newHomeScore,
                    awayScore = newAwayScore,
                    banner = banner,
                    netRippleHome = if (newAwayScore > snap.awayScore) 1f else nextRippleHome,
                    netRippleAway = if (newHomeScore > snap.homeScore) 1f else nextRippleAway,
                    cameraShake = if (goalJustScored) 0.9f else nextShake
                )
            }

            // Throttle guest rod updates during active hold
            if (awaySlideDir != 0 && simTimeSec - lastGuestPushTimeSec > 0.14f) {
                pushGuestStateNow()
            }
            return
        }

        // Local or Host-authoritative Foosball simulation
        var activeAwayRod = snap.activeRodAway
        var effectiveAwaySlide = awaySlideDir
        var awayRodsInput = snap.awayRods

        if (cfg.mode == GameMode.VS_AI) {
            val (aiRod, aiSlide, shouldKick) = FoosballPhysics.computeAiInput(snap.awayRods, snap.ball, cfg.difficulty)
            activeAwayRod = aiRod
            effectiveAwaySlide = aiSlide
            if (shouldKick) {
                awayRodsInput = awayRodsInput.mapIndexed { idx, r ->
                    if (idx == aiRod) r.copy(kickTimer = BoardDimensions.KICK_DURATION_SEC) else r
                }
            }
        } else if (cfg.mode == GameMode.ONLINE_HOST) {
            val remote = _onlineMatch.value
            if (remote != null) {
                activeAwayRod = remote.guestActiveRod.toInt().coerceIn(0, 3)
                effectiveAwaySlide = remote.guestSlideDir.toInt().coerceIn(-1, 1)
                if (remote.guestKickSeq > lastAppliedGuestKickSeq) {
                    lastAppliedGuestKickSeq = remote.guestKickSeq
                    awayRodsInput = awayRodsInput.mapIndexed { idx, r ->
                        if (idx == activeAwayRod && r.kickTimer <= 0.04f) {
                            r.copy(kickTimer = BoardDimensions.KICK_DURATION_SEC)
                        } else r
                    }
                    audio.playDiscFlick(0.75f)
                }
            }
        }

        val res = FoosballPhysics.step(
            homeRodsIn = snap.homeRods,
            awayRodsIn = awayRodsInput,
            homeSlideDir = homeSlideDir,
            homeActiveRod = snap.activeRodHome,
            awaySlideDir = effectiveAwaySlide,
            awayActiveRod = activeAwayRod,
            ballIn = snap.ball,
            particlesIn = snap.particles,
            dtSec = dt,
            goalCelebrationOnly = false
        )

        var scoredTeam: Team? = null
        var goalX = 0f
        var goalY = 0f
        var addedShake = 0f
        var addedBanner = nextBanner

        for (ev in res.events) {
            when (ev) {
                is PhysicsEvent.PawnKickBall -> {
                    audio.playBallKick(ev.intensity)
                    if (ev.intensity > 0.55f) emitHaptic(HapticCue.KICK)
                }
                is PhysicsEvent.WallBounce -> audio.playWallBounce(ev.intensity)
                is PhysicsEvent.PostHit -> {
                    audio.playPostClang(ev.intensity)
                    emitHaptic(HapticCue.POST)
                    addedShake = maxOf(addedShake, 0.55f * ev.intensity)
                    if (simTimeSec - lastPostEventTime > 0.9f) {
                        lastPostEventTime = simTimeSec
                        addedBanner = ActiveBanner(BannerType.WOODWORK, "WOODWORK!", 1.15f, 1.15f)
                    }
                }
                is PhysicsEvent.BallLand -> audio.playWallBounce(ev.intensity * 0.4f)
                is PhysicsEvent.GoalScored -> {
                    scoredTeam = ev.scoringTeam
                    goalX = ev.worldX
                    goalY = ev.worldY
                }
                else -> {}
            }
        }

        if (scoredTeam != null) {
            handleGoalScored(scoredTeam, goalX, goalY, snap.pawns, res.ball, nextRemainingSec, res.homeRods, res.awayRods)
            if (cfg.mode == GameMode.ONLINE_HOST) pushHostSnapshotNow()
            return
        }

        _snapshot.update {
            it.copy(
                homeRods = res.homeRods,
                awayRods = res.awayRods,
                activeRodAway = activeAwayRod,
                ball = res.ball,
                particles = res.particles,
                banner = addedBanner,
                remainingSeconds = nextRemainingSec,
                netRippleHome = maxOf(nextRippleHome, res.netRippleHomeDelta),
                netRippleAway = maxOf(nextRippleAway, res.netRippleAwayDelta),
                cameraShake = maxOf(nextShake, addedShake)
            )
        }

        // Throttled host broadcast (~8 Hz) keeps Firestore responsive and well within budget
        if (cfg.mode == GameMode.ONLINE_HOST && simTimeSec - lastHostPushTimeSec >= 0.13f) {
            pushHostSnapshotNow()
        }
    }

    private fun stepFlickDiscFrame(snap: MatchSnapshot, dt: Float) {
        val nextBanner = snap.banner?.let { b ->
            val rem = b.remainingSec - dt
            if (rem <= 0f) null else b.copy(remainingSec = rem)
        }
        val nextRippleHome = (snap.netRippleHome - dt * 1.35f).coerceAtLeast(0f)
        val nextRippleAway = (snap.netRippleAway - dt * 1.35f).coerceAtLeast(0f)
        val nextShake = (snap.cameraShake - dt * 3.0f).coerceAtLeast(0f)

        // Update 4-button aim rotation & charge power
        if (canUserAim()) {
            var updatedAngle = snap.flickAimAngleRad
            var updatedPower = snap.flickChargePower
            if (flickAimRotateDir != 0) {
                updatedAngle += flickAimRotateDir * dt * 2.15f
            }
            if (snap.isChargingFlick) {
                updatedPower = (updatedPower + dt * 1.15f).coerceIn(0.12f, 1f)
            }
            if (updatedAngle != snap.flickAimAngleRad || updatedPower != snap.flickChargePower) {
                _snapshot.update {
                    it.copy(
                        flickAimAngleRad = updatedAngle,
                        flickChargePower = updatedPower
                    )
                }
            }
        }

        val isOnline = _config.value.mode == GameMode.ONLINE_HOST || _config.value.mode == GameMode.ONLINE_GUEST
        var nextRemainingSec = snap.remainingSeconds
        val isBlitz = !isOnline && _config.value.format.durationSeconds != null
        if (isBlitz && snap.phase != MatchPhase.KICKOFF && snap.phase != MatchPhase.GOAL_CELEBRATION) {
            matchClockAccum += dt
            if (matchClockAccum >= 1f) {
                matchClockAccum -= 1f
                nextRemainingSec = (nextRemainingSec - 1).coerceAtLeast(0)
                if (nextRemainingSec == 0) {
                    finishMatch(snap.homeScore, snap.awayScore)
                    return
                }
            }
        }

        if (snap.phase == MatchPhase.KICKOFF) {
            phaseTimerSec -= dt
            if (phaseTimerSec <= 0f) {
                _snapshot.update {
                    it.copy(
                        phase = if (_config.value.mode == GameMode.VS_AI && it.activeTeam == Team.AWAY) {
                            MatchPhase.AI_THINKING
                        } else MatchPhase.READY,
                        banner = nextBanner,
                        netRippleHome = nextRippleHome,
                        netRippleAway = nextRippleAway,
                        cameraShake = nextShake
                    )
                }
                if (_config.value.mode == GameMode.VS_AI && _snapshot.value.activeTeam == Team.AWAY) {
                    triggerAiTurn()
                }
            } else {
                _snapshot.update {
                    it.copy(banner = nextBanner, netRippleHome = nextRippleHome, netRippleAway = nextRippleAway, cameraShake = nextShake)
                }
            }
            return
        }

        if (snap.phase == MatchPhase.GOAL_CELEBRATION) {
            val res = PhysicsEngine.step(snap.pawns, snap.ball, snap.particles, dt, goalCelebrationOnly = true)
            phaseTimerSec -= dt
            if (phaseTimerSec <= 0f) {
                val targetGoals = if (isOnline) (_onlineMatch.value?.targetGoals ?: 5L).toInt() else _config.value.format.targetGoals
                if (targetGoals != null && (snap.homeScore >= targetGoals || snap.awayScore >= targetGoals)) {
                    finishMatch(snap.homeScore, snap.awayScore)
                } else {
                    val kickoffTeam = snap.lastGoalTeam?.opposite() ?: Team.HOME
                    resetPositionsForKickoff(kickoffTeam, snap.homeScore, snap.awayScore, nextRemainingSec)
                    if (isOnline && _config.value.mode == GameMode.ONLINE_HOST) pushHostSnapshotNow()
                }
            } else {
                _snapshot.update {
                    it.copy(
                        pawns = res.pawns,
                        ball = res.ball,
                        particles = res.particles,
                        banner = nextBanner,
                        netRippleHome = maxOf(nextRippleHome, res.netRippleHomeDelta),
                        netRippleAway = maxOf(nextRippleAway, res.netRippleAwayDelta),
                        cameraShake = nextShake
                    )
                }
            }
            return
        }

        if (snap.phase == MatchPhase.SIMULATING || snap.particles.isNotEmpty() || snap.netRippleHome > 0f || snap.netRippleAway > 0f || snap.cameraShake > 0f) {
            val res = PhysicsEngine.step(snap.pawns, snap.ball, snap.particles, dt, goalCelebrationOnly = false)
            var scoredTeam: Team? = null
            var goalX = 0f
            var goalY = 0f
            var addedShake = 0f
            var addedBanner = nextBanner

            for (ev in res.events) {
                when (ev) {
                    is PhysicsEvent.PawnKickBall -> {
                        audio.playBallKick(ev.intensity)
                        if (ev.intensity > 0.3f) emitHaptic(HapticCue.KICK)
                    }
                    is PhysicsEvent.PawnHitPawn -> audio.playPawnClack(ev.intensity)
                    is PhysicsEvent.WallBounce -> audio.playWallBounce(ev.intensity)
                    is PhysicsEvent.PostHit -> {
                        audio.playPostClang(ev.intensity)
                        emitHaptic(HapticCue.POST)
                        addedShake = maxOf(addedShake, 0.55f * ev.intensity)
                        if (simTimeSec - lastPostEventTime > 0.9f) {
                            lastPostEventTime = simTimeSec
                            addedBanner = ActiveBanner(BannerType.WOODWORK, "WOODWORK!", 1.15f, 1.15f)
                        }
                    }
                    is PhysicsEvent.BallLand -> audio.playWallBounce(ev.intensity * 0.45f)
                    is PhysicsEvent.GoalScored -> {
                        scoredTeam = ev.scoringTeam
                        goalX = ev.worldX
                        goalY = ev.worldY
                    }
                }
            }

            if (scoredTeam != null) {
                handleGoalScored(scoredTeam, goalX, goalY, res.pawns, res.ball, nextRemainingSec, snap.homeRods, snap.awayRods)
                if (_config.value.mode == GameMode.ONLINE_HOST) pushHostSnapshotNow()
                return
            }

            val shouldFinishTurn = snap.phase == MatchPhase.SIMULATING && res.isSettled
            if (shouldFinishTurn) {
                val nextTeam = snap.activeTeam.opposite()
                val nextPhase = if (_config.value.mode == GameMode.VS_AI && nextTeam == Team.AWAY) {
                    MatchPhase.AI_THINKING
                } else MatchPhase.READY
                val defaultSel = res.pawns.firstOrNull { it.team == nextTeam && it.number == 5 }?.id
                    ?: res.pawns.firstOrNull { it.team == nextTeam }?.id
                _snapshot.update {
                    it.copy(
                        pawns = res.pawns,
                        ball = res.ball,
                        particles = res.particles,
                        activeTeam = nextTeam,
                        selectedFlickPawnId = defaultSel,
                        flickAimAngleRad = if (nextTeam == Team.HOME) 0f else kotlin.math.PI.toFloat(),
                        flickChargePower = 0f,
                        isChargingFlick = false,
                        phase = nextPhase,
                        banner = addedBanner,
                        remainingSeconds = nextRemainingSec,
                        netRippleHome = maxOf(nextRippleHome, res.netRippleHomeDelta),
                        netRippleAway = maxOf(nextRippleAway, res.netRippleAwayDelta),
                        cameraShake = maxOf(nextShake, addedShake),
                        turnCount = it.turnCount + 1
                    )
                }
                if (nextPhase == MatchPhase.AI_THINKING) triggerAiTurn()
                if (isOnline && localTeam() == snap.activeTeam) pushFlickSyncState()
            } else {
                _snapshot.update {
                    it.copy(
                        pawns = res.pawns,
                        ball = res.ball,
                        particles = res.particles,
                        banner = addedBanner,
                        remainingSeconds = nextRemainingSec,
                        netRippleHome = maxOf(nextRippleHome, res.netRippleHomeDelta),
                        netRippleAway = maxOf(nextRippleAway, res.netRippleAwayDelta),
                        cameraShake = maxOf(nextShake, addedShake)
                    )
                }
            }
        } else if (nextBanner != snap.banner || nextRemainingSec != snap.remainingSeconds) {
            _snapshot.update { it.copy(banner = nextBanner, remainingSeconds = nextRemainingSec) }
        }
    }

    private fun handleGoalScored(
        scoringTeam: Team,
        goalX: Float,
        goalY: Float,
        pawns: List<Pawn>,
        ball: Ball,
        remainingSec: Int,
        homeRods: List<com.example.data.FoosballRod>,
        awayRods: List<com.example.data.FoosballRod>
    ) {
        aiJob?.cancel()
        audio.playGoalFanfare()
        emitHaptic(HapticCue.GOAL)

        val palette = StadiumCatalog.resolvePalette(_onlineProfile.value?.equippedStadiumId, _config.value.boardTheme)
        val teamColor = if (scoringTeam == Team.HOME) palette.homePrimary else palette.awayPrimary
        val confetti = PhysicsEngine.spawnGoalConfetti(goalX, goalY, teamColor)
        val bannerType = if (scoringTeam == Team.HOME) BannerType.GOAL_HOME else BannerType.GOAL_AWAY

        phaseTimerSec = 2.0f
        _snapshot.update {
            it.copy(
                pawns = pawns,
                homeRods = homeRods,
                awayRods = awayRods,
                ball = ball,
                particles = it.particles + confetti,
                homeScore = it.homeScore + if (scoringTeam == Team.HOME) 1 else 0,
                awayScore = it.awayScore + if (scoringTeam == Team.AWAY) 1 else 0,
                phase = MatchPhase.GOAL_CELEBRATION,
                lastGoalTeam = scoringTeam,
                aimState = null,
                isChargingFlick = false,
                banner = ActiveBanner(bannerType, "GOAL!", 1.9f, 1.9f),
                remainingSeconds = remainingSec,
                netRippleHome = if (scoringTeam == Team.AWAY) 1f else 0f,
                netRippleAway = if (scoringTeam == Team.HOME) 1f else 0f,
                cameraShake = 1.0f
            )
        }
    }

    private fun finishMatch(homeScore: Int, awayScore: Int, remoteWinnerUid: String? = null) {
        aiJob?.cancel()
        audio.playWhistle(shortBlast = false)
        emitHaptic(HapticCue.GOAL)

        val match = _onlineMatch.value
        val winner = when {
            remoteWinnerUid != null && match != null -> {
                if (remoteWinnerUid == match.hostUid) Team.HOME else Team.AWAY
            }
            homeScore > awayScore -> Team.HOME
            awayScore > homeScore -> Team.AWAY
            else -> null
        }

        val palette = StadiumCatalog.resolvePalette(_onlineProfile.value?.equippedStadiumId, _config.value.boardTheme)
        val winColor = when (winner) {
            Team.HOME -> palette.homePrimary
            Team.AWAY -> palette.awayPrimary
            null -> palette.accentGold
        }
        val celebratoryConfetti = PhysicsEngine.spawnGoalConfetti(0f, 0f, winColor)

        _snapshot.update {
            it.copy(
                phase = MatchPhase.FULL_TIME,
                winner = winner,
                aimState = null,
                isChargingFlick = false,
                banner = null,
                particles = it.particles + celebratoryConfetti
            )
        }

        if (!statsRecordedForCurrentMatch) {
            statsRecordedForCurrentMatch = true
            val mode = _config.value.mode
            val isOnline = mode == GameMode.ONLINE_HOST || mode == GameMode.ONLINE_GUEST
            val myTeam = localTeam()
            val myGoals = if (myTeam == Team.HOME) homeScore else awayScore
            val oppGoals = if (myTeam == Team.HOME) awayScore else homeScore
            val didWin = winner == myTeam

            viewModelScope.launch {
                repo.recordMatchResult(
                    homeGoals = myGoals,
                    awayGoals = oppGoals,
                    trackStreak = mode == GameMode.VS_AI || isOnline
                )
                if (isOnline && match != null) {
                    val winnerUid = when (winner) {
                        Team.HOME -> match.hostUid
                        Team.AWAY -> match.guestUid
                        null -> null
                    }
                    if (mode == GameMode.ONLINE_HOST && remoteWinnerUid == null) {
                        onlineRepo.finishMatch(match.id, winnerUid)
                    }
                    // Strictly 1 Online Win = 1 Coin
                    if (didWin) {
                        _lastMatchEarnedCoin.value = true
                    }
                    onlineRepo.recordOnlineStats(won = didWin, goalsScored = myGoals)
                    refreshOnlineProfile()
                }
            }
        }
    }

    private fun resetPositionsForKickoff(kickoffTeam: Team, homeScore: Int, awayScore: Int, remainingSec: Int) {
        val fresh = buildInitialSnapshot(_config.value, kickoffTeam)
        audio.playWhistle(shortBlast = true)
        phaseTimerSec = 1.0f
        _snapshot.value = fresh.copy(
            homeScore = homeScore,
            awayScore = awayScore,
            remainingSeconds = remainingSec,
            phase = MatchPhase.KICKOFF,
            banner = ActiveBanner(BannerType.KICKOFF, "KICK OFF", 1.0f, 1.0f),
            turnCount = _snapshot.value.turnCount,
            shotCountHome = _snapshot.value.shotCountHome,
            shotCountAway = _snapshot.value.shotCountAway
        )
    }

    // ---- 4-Button Landscape Controller Handlers ----

    fun onControlUpDown(dir: Int) {
        val snap = _snapshot.value
        if (snap.phase == MatchPhase.PAUSED || snap.phase == MatchPhase.FULL_TIME) return
        if (snap.boardMode == BoardMode.FOOSBALL) {
            val team = localTeam()
            if (team == Team.HOME) {
                homeSlideDir = dir
            } else {
                awaySlideDir = dir
                if (_config.value.mode == GameMode.ONLINE_GUEST) pushGuestStateNow()
            }
        } else {
            flickAimRotateDir = dir
        }
    }

    fun onControlKickTap() {
        val snap = _snapshot.value
        if (snap.phase == MatchPhase.PAUSED || snap.phase == MatchPhase.FULL_TIME) return
        if (snap.boardMode != BoardMode.FOOSBALL) return

        val team = localTeam()
        val rodIndex = if (team == Team.HOME) snap.activeRodHome else snap.activeRodAway
        audio.playDiscFlick(0.85f)
        emitHaptic(HapticCue.KICK)

        _snapshot.update { s ->
            if (team == Team.HOME) {
                s.copy(
                    homeRods = s.homeRods.mapIndexed { idx, r ->
                        if (idx == rodIndex) r.copy(kickTimer = BoardDimensions.KICK_DURATION_SEC) else r
                    }
                )
            } else {
                s.copy(
                    awayRods = s.awayRods.mapIndexed { idx, r ->
                        if (idx == rodIndex) r.copy(kickTimer = BoardDimensions.KICK_DURATION_SEC) else r
                    }
                )
            }
        }

        if (_config.value.mode == GameMode.ONLINE_GUEST) {
            guestKickSeqCounter++
            pushGuestStateNow()
        } else if (_config.value.mode == GameMode.ONLINE_HOST) {
            pushHostSnapshotNow()
        }
    }

    fun onControlFlickChargeChanged(charging: Boolean) {
        val snap = _snapshot.value
        if (snap.boardMode != BoardMode.FLICK || !canUserAim()) return

        if (charging) {
            val pawnId = snap.selectedFlickPawnId
                ?: snap.pawns.firstOrNull { it.team == snap.activeTeam && it.number == 5 }?.id
                ?: snap.pawns.firstOrNull { it.team == snap.activeTeam }?.id
            _snapshot.update {
                it.copy(
                    selectedFlickPawnId = pawnId,
                    isChargingFlick = true,
                    flickChargePower = 0.14f
                )
            }
            emitHaptic(HapticCue.SELECT)
        } else if (snap.isChargingFlick) {
            val pawnId = snap.selectedFlickPawnId
            val power = snap.flickChargePower.coerceIn(0.18f, 1f)
            val angle = snap.flickAimAngleRad
            _snapshot.update { it.copy(isChargingFlick = false, flickChargePower = 0f) }
            if (pawnId != null) {
                launchPawn(pawnId, cos(angle), sin(angle), power)
            }
        }
    }

    fun onControlSwitchRodOrPawn() {
        val snap = _snapshot.value
        if (snap.phase == MatchPhase.PAUSED || snap.phase == MatchPhase.FULL_TIME) return
        emitHaptic(HapticCue.LIGHT_TICK)

        if (snap.boardMode == BoardMode.FOOSBALL) {
            val team = localTeam()
            if (team == Team.HOME) {
                _snapshot.update { it.copy(activeRodHome = (it.activeRodHome + 1) % 4) }
            } else {
                _snapshot.update { it.copy(activeRodAway = (it.activeRodAway + 1) % 4) }
                if (_config.value.mode == GameMode.ONLINE_GUEST) pushGuestStateNow()
            }
        } else {
            if (!canUserAim()) return
            val teamPawns = snap.pawns.filter { it.team == snap.activeTeam }.sortedBy { it.number }
            if (teamPawns.isEmpty()) return
            val curIdx = teamPawns.indexOfFirst { it.id == snap.selectedFlickPawnId }
            val next = teamPawns[(curIdx + 1) % teamPawns.size]
            _snapshot.update { it.copy(selectedFlickPawnId = next.id) }
        }
    }

    // ---- Navigation & Match Lifecycle ----

    fun startMatch(
        mode: GameMode,
        boardMode: BoardMode,
        difficulty: Difficulty,
        format: MatchFormat,
        formation: Formation,
        theme: BoardTheme
    ) {
        cancelOnlineListeners()
        aiJob?.cancel()
        homeSlideDir = 0
        awaySlideDir = 0
        flickAimRotateDir = 0
        statsRecordedForCurrentMatch = false
        _lastMatchEarnedCoin.value = false
        matchClockAccum = 0f
        userYawOffset = 0f
        userTiltOffset = 0f
        _onlineMatch.value = null
        _onlineMessages.value = emptyList()
        _unreadChatCount.value = 0
        _chatDrawerOpen.value = false

        val newConfig = MatchConfig(
            mode = mode,
            boardMode = boardMode,
            difficulty = difficulty,
            format = format,
            homeFormation = formation,
            awayFormation = Formation.entries[(formation.ordinal + 1) % Formation.entries.size],
            boardTheme = theme,
            homePlayerName = "HOME",
            awayPlayerName = if (mode == GameMode.VS_AI) "AI (${difficulty.label})" else "AWAY"
        )
        _config.value = newConfig
        _snapshot.value = buildInitialSnapshot(newConfig, Team.HOME).copy(
            phase = MatchPhase.KICKOFF,
            banner = ActiveBanner(BannerType.KICKOFF, "KICK OFF", 1.1f, 1.1f),
            remainingSeconds = format.durationSeconds ?: 90
        )
        phaseTimerSec = 1.0f
        _screen.value = AppScreen.PLAYING
        audio.playWhistle(shortBlast = true)

        viewModelScope.launch {
            repo.setBoardMode(boardMode)
            repo.setDifficulty(difficulty)
            repo.setMatchFormat(format)
            repo.setFormation(formation)
            repo.setBoardTheme(theme)
        }
    }

    fun openOnlineLobby() {
        _onlineError.value = null
        _screen.value = AppScreen.ONLINE_LOBBY
        if (Firebase.auth.currentUser != null) {
            refreshOnlineProfile()
        }
    }

    fun closeOnlineLobby() {
        val current = _onlineMatch.value
        if (current != null && current.status == "waiting") {
            cancelWaitingRoom()
        } else {
            cancelOnlineListeners()
        }
        _screen.value = AppScreen.HOME
    }

    fun openStadiums() {
        _stadiumMessage.value = null
        _screen.value = AppScreen.STADIUMS
        if (Firebase.auth.currentUser != null) {
            refreshOnlineProfile()
        }
        adManager.loadRewardedAd()
    }

    fun closeStadiums() {
        _stadiumMessage.value = null
        _screen.value = AppScreen.HOME
    }

    fun clearStadiumMessage() {
        _stadiumMessage.value = null
    }

    fun showStadiumNotice(message: String) {
        _stadiumMessage.value = message
    }

    fun retryLoadAd() {
        adManager.loadRewardedAd()
    }

    fun equipStadium(stadiumId: String) {
        if (stadiumId !in StadiumCatalog.validIds) return
        if (Firebase.auth.currentUser == null) {
            if (stadiumId == StadiumCatalog.STARTER_ID) return
            _stadiumMessage.value = "Sign in with Google to equip unlocked stadiums."
            return
        }
        val currentProfile = _onlineProfile.value
        val owned = currentProfile?.unlockedStadiums?.ifEmpty { listOf(StadiumCatalog.STARTER_ID) }
            ?: listOf(StadiumCatalog.STARTER_ID)
        if (stadiumId != StadiumCatalog.STARTER_ID && stadiumId !in owned) return

        // Optimistic UI update so backdrop & 3D board switch immediately
        _onlineProfile.update { it?.copy(equippedStadiumId = stadiumId) }
        emitHaptic(HapticCue.SELECT)
        val spec = StadiumCatalog.byId(stadiumId)
        _stadiumMessage.value = "Equipped ${spec.name}!"

        viewModelScope.launch {
            onlineRepo.equipStadium(stadiumId)
                .onFailure { err ->
                    _stadiumMessage.value = err.localizedMessage ?: "Could not equip stadium."
                    refreshOnlineProfile()
                }
        }
    }

    fun unlockStadiumWithCoins(spec: StadiumSpec) {
        if (_isStadiumBusy.value) return
        if (Firebase.auth.currentUser == null) {
            _stadiumMessage.value = "Sign in with Google to earn coins and unlock stadiums."
            return
        }
        val profile = _onlineProfile.value
        if (profile != null && profile.coins < spec.coinCost.toLong()) {
            val need = spec.coinCost - profile.coins
            _stadiumMessage.value = "Need $need more coin(s). Win Online or watch an ad!"
            return
        }
        _isStadiumBusy.value = true
        viewModelScope.launch {
            onlineRepo.ensureUserProfile()
            onlineRepo.unlockStadiumWithCoins(spec.id, spec.coinCost)
                .onSuccess { updated ->
                    _onlineProfile.value = updated
                    audio.playGoalFanfare()
                    emitHaptic(HapticCue.GOAL)
                    _stadiumMessage.value = "Unlocked & equipped ${spec.name}!"
                }
                .onFailure { err ->
                    _stadiumMessage.value = err.localizedMessage ?: "Could not unlock stadium."
                }
            _isStadiumBusy.value = false
        }
    }

    fun onAdEarnedCoin() {
        if (Firebase.auth.currentUser == null) {
            _stadiumMessage.value = "Sign in with Google to save earned coins."
            return
        }
        _isStadiumBusy.value = true
        viewModelScope.launch {
            onlineRepo.ensureUserProfile()
            onlineRepo.grantAdCoin()
                .onSuccess {
                    audio.playBallKick(0.8f)
                    emitHaptic(HapticCue.SELECT)
                    refreshOnlineProfile()
                    _stadiumMessage.value = "Earned +1 Coin!"
                }
                .onFailure { err ->
                    _stadiumMessage.value = err.localizedMessage ?: "Could not credit coin."
                }
            _isStadiumBusy.value = false
        }
    }

    fun onAdEarnedForStadium(spec: StadiumSpec) {
        val required = spec.adUnlocksRequired ?: return
        if (Firebase.auth.currentUser == null) {
            _stadiumMessage.value = "Sign in with Google to save ad unlock progress."
            return
        }
        _isStadiumBusy.value = true
        viewModelScope.launch {
            onlineRepo.ensureUserProfile()
            onlineRepo.recordStadiumAdWatch(spec.id, required)
                .onSuccess { (updated, unlockedNow) ->
                    _onlineProfile.value = updated
                    if (unlockedNow) {
                        audio.playGoalFanfare()
                        emitHaptic(HapticCue.GOAL)
                        _stadiumMessage.value = "Unlocked & equipped ${spec.name}!"
                    } else {
                        val done = updated.stadiumAdProgress[spec.id] ?: 0L
                        audio.playBallKick(0.75f)
                        emitHaptic(HapticCue.SELECT)
                        _stadiumMessage.value = "${spec.name}: $done/$required ads watched!"
                    }
                }
                .onFailure { err ->
                    _stadiumMessage.value = err.localizedMessage ?: "Could not record ad progress."
                }
            _isStadiumBusy.value = false
        }
    }

    fun refreshOnlineProfile() {
        if (Firebase.auth.currentUser == null) return
        viewModelScope.launch {
            onlineRepo.ensureUserProfile()
                .onSuccess { _onlineProfile.value = it }
                .onFailure { Log.w("PitchVM", "Profile refresh failed: ${it.message}") }
        }
    }

    fun onUserSignedIn() {
        _onlineError.value = null
        refreshOnlineProfile()
    }

    fun onUserSignedOut() {
        cancelOnlineListeners()
        _onlineProfile.value = null
        _onlineMatch.value = null
        _onlineMessages.value = emptyList()
        _unreadChatCount.value = 0
        _chatDrawerOpen.value = false
        _lastMatchEarnedCoin.value = false
        if (_screen.value == AppScreen.PLAYING &&
            (_config.value.mode == GameMode.ONLINE_HOST || _config.value.mode == GameMode.ONLINE_GUEST)
        ) {
            _screen.value = AppScreen.HOME
        }
    }

    fun clearOnlineError() {
        _onlineError.value = null
    }

    fun startQuickMatch(boardMode: BoardMode) {
        if (_isOnlineBusy.value) return
        _onlineError.value = null
        _isOnlineBusy.value = true
        viewModelScope.launch {
            val targetGoals = _preferences.value.matchFormat.targetGoals ?: 5
            onlineRepo.findQuickMatchOrCreate(boardMode, targetGoals)
                .onSuccess { match -> enterOnlineMatchFlow(match) }
                .onFailure { _onlineError.value = it.localizedMessage ?: "Quick match failed." }
            _isOnlineBusy.value = false
        }
    }

    fun createPrivateRoom(boardMode: BoardMode) {
        if (_isOnlineBusy.value) return
        _onlineError.value = null
        _isOnlineBusy.value = true
        viewModelScope.launch {
            val targetGoals = _preferences.value.matchFormat.targetGoals ?: 5
            onlineRepo.createRoom(boardMode, targetGoals)
                .onSuccess { match -> enterOnlineMatchFlow(match) }
                .onFailure { _onlineError.value = it.localizedMessage ?: "Could not create room." }
            _isOnlineBusy.value = false
        }
    }

    fun joinPrivateRoom(rawCode: String) {
        if (_isOnlineBusy.value) return
        _onlineError.value = null
        _isOnlineBusy.value = true
        viewModelScope.launch {
            onlineRepo.joinRoomByCode(rawCode)
                .onSuccess { match -> enterOnlineMatchFlow(match) }
                .onFailure { _onlineError.value = it.localizedMessage ?: "Could not join room." }
            _isOnlineBusy.value = false
        }
    }

    fun cancelWaitingRoom() {
        val current = _onlineMatch.value ?: return
        cancelOnlineListeners()
        _onlineMatch.value = null
        if (current.status == "waiting") {
            viewModelScope.launch {
                onlineRepo.cancelWaitingRoom(current.id)
            }
        }
    }

    private fun enterOnlineMatchFlow(match: OnlineMatchDoc) {
        cancelOnlineListeners()
        _onlineMatch.value = match
        seenReactionIds.clear()
        lastObservedMsgCount = 0
        lastAppliedGuestKickSeq = match.guestKickSeq
        lastAppliedFlickSync = match.flickSync
        _onlineMessages.value = emptyList()
        _unreadChatCount.value = 0

        onlineMatchJob = viewModelScope.launch {
            onlineRepo.observeMatch(match.id)
                .catch { e ->
                    Log.w("PitchVM", "Match stream interrupted: ${e.message}")
                    _onlineError.value = "Connection interrupted. Please check your network and try again."
                }
                .collect { updated ->
                    if (updated == null) {
                        _onlineMatch.value = null
                        return@collect
                    }
                    val prevStatus = _onlineMatch.value?.status
                    _onlineMatch.value = updated

                    if (updated.status == "active" && prevStatus != "active") {
                        launchActiveOnlineGame(updated)
                    } else if (updated.status == "active" && _screen.value == AppScreen.PLAYING) {
                        // Sync flick turns if in Flick Disc mode
                        val sync = updated.flickSync
                        if (_config.value.boardMode == BoardMode.FLICK && sync != null && sync != lastAppliedFlickSync) {
                            lastAppliedFlickSync = sync
                            applyFlickSyncString(sync)
                        }
                    } else if (updated.status == "finished" && _screen.value == AppScreen.PLAYING && _snapshot.value.phase != MatchPhase.FULL_TIME) {
                        finishMatch(updated.homeScore.toInt(), updated.awayScore.toInt(), updated.winnerUid)
                    }
                }
        }

        if (match.status == "active") {
            launchActiveOnlineGame(match)
        }
    }

    private fun launchActiveOnlineGame(match: OnlineMatchDoc) {
        val uid = Firebase.auth.currentUser?.uid
        val isHost = match.hostUid == uid
        val mode = if (isHost) GameMode.ONLINE_HOST else GameMode.ONLINE_GUEST
        val boardMode = BoardMode.fromId(match.boardMode)

        homeSlideDir = 0
        awaySlideDir = 0
        flickAimRotateDir = 0
        statsRecordedForCurrentMatch = false
        _lastMatchEarnedCoin.value = false
        userYawOffset = 0f
        userTiltOffset = 0f
        lastHostPushTimeSec = 0f
        lastGuestPushTimeSec = 0f
        guestKickSeqCounter = match.guestKickSeq
        lastAppliedGuestKickSeq = match.guestKickSeq

        val cfg = MatchConfig(
            mode = mode,
            boardMode = boardMode,
            difficulty = Difficulty.PRO,
            format = MatchFormat.FIRST_TO_5,
            homeFormation = _preferences.value.formation,
            awayFormation = Formation.BALANCED,
            boardTheme = _preferences.value.boardTheme,
            onlineMatchId = match.id,
            onlineRoomCode = match.roomCode,
            homePlayerName = match.hostName,
            awayPlayerName = match.guestName ?: "AWAY"
        )
        _config.value = cfg
        _snapshot.value = buildInitialSnapshot(cfg, Team.HOME).copy(
            phase = MatchPhase.KICKOFF,
            banner = ActiveBanner(BannerType.KICKOFF, "KICK OFF", 1.1f, 1.1f),
            homeScore = match.homeScore.toInt(),
            awayScore = match.awayScore.toInt()
        )
        phaseTimerSec = 1.0f
        _screen.value = AppScreen.PLAYING
        audio.playWhistle(shortBlast = true)

        // Attach live chat & emoji reaction listeners
        onlineMessagesJob?.cancel()
        onlineMessagesJob = viewModelScope.launch {
            onlineRepo.observeMessages(match.id)
                .catch { e ->
                    Log.w("PitchVM", "Chat stream interrupted: ${e.message}")
                }
                .collect { msgs ->
                    if (!_chatDrawerOpen.value && msgs.size > lastObservedMsgCount) {
                        _unreadChatCount.update { it + (msgs.size - lastObservedMsgCount) }
                    }
                    lastObservedMsgCount = msgs.size
                    _onlineMessages.value = msgs
                }
        }

        onlineReactionsJob?.cancel()
        onlineReactionsJob = viewModelScope.launch {
            onlineRepo.observeReactions(match.id)
                .catch { e ->
                    Log.w("PitchVM", "Reaction stream interrupted: ${e.message}")
                }
                .collect { reactions ->
                    reactions.forEach { rx ->
                        if (rx.id.isNotEmpty() && seenReactionIds.add(rx.id)) {
                            val team = if (rx.team == Team.AWAY.name) Team.AWAY else Team.HOME
                            spawnFloatingEmoji(rx.emoji, team)
                        }
                    }
                }
        }
    }

    private fun pushHostSnapshotNow() {
        val match = _onlineMatch.value ?: return
        val snap = _snapshot.value
        lastHostPushTimeSec = simTimeSec
        viewModelScope.launch {
            onlineRepo.pushHostState(
                matchId = match.id,
                ballX = snap.ball.x,
                ballY = snap.ball.y,
                ballZ = snap.ball.z,
                ballVx = snap.ball.vx,
                ballVy = snap.ball.vy,
                homeRodOffsets = snap.homeRods.map { it.offsetY },
                homeRodKick = snap.homeRods.map { it.kickAngleRad },
                awayRodOffsets = snap.awayRods.map { it.offsetY },
                awayRodKick = snap.awayRods.map { it.kickAngleRad },
                homeScore = snap.homeScore,
                awayScore = snap.awayScore
            )
        }
    }

    private fun pushGuestStateNow() {
        val match = _onlineMatch.value ?: return
        val snap = _snapshot.value
        lastGuestPushTimeSec = simTimeSec
        viewModelScope.launch {
            onlineRepo.pushGuestInput(
                matchId = match.id,
                slideDir = awaySlideDir,
                activeRod = snap.activeRodAway,
                kickSeq = guestKickSeqCounter,
                awayRodOffsets = snap.awayRods.map { it.offsetY },
                awayRodKick = snap.awayRods.map { it.kickAngleRad }
            )
        }
    }

    private fun pushFlickSyncState() {
        val match = _onlineMatch.value ?: return
        val snap = _snapshot.value
        val serialized = buildFlickSyncString(snap)
        lastAppliedFlickSync = serialized
        viewModelScope.launch {
            if (_config.value.mode == GameMode.ONLINE_HOST) {
                onlineRepo.pushHostState(
                    matchId = match.id,
                    ballX = snap.ball.x,
                    ballY = snap.ball.y,
                    ballZ = snap.ball.z,
                    ballVx = snap.ball.vx,
                    ballVy = snap.ball.vy,
                    homeRodOffsets = listOf(0f, 0f, 0f, 0f),
                    homeRodKick = listOf(0f, 0f, 0f, 0f),
                    awayRodOffsets = listOf(0f, 0f, 0f, 0f),
                    awayRodKick = listOf(0f, 0f, 0f, 0f),
                    homeScore = snap.homeScore,
                    awayScore = snap.awayScore,
                    flickSync = serialized
                )
            } else {
                onlineRepo.pushGuestInput(
                    matchId = match.id,
                    slideDir = 0,
                    activeRod = 0,
                    kickSeq = guestKickSeqCounter,
                    flickSync = serialized
                )
            }
        }
    }

    private fun buildFlickSyncString(snap: MatchSnapshot): String {
        val pawnsStr = snap.pawns.joinToString(",") {
            "${it.id}:${String.format(Locale.US, "%.2f", it.x)}:${String.format(Locale.US, "%.2f", it.y)}"
        }
        return "${snap.activeTeam.ordinal};${snap.turnCount};${String.format(Locale.US, "%.2f", snap.ball.x)};${String.format(Locale.US, "%.2f", snap.ball.y)};$pawnsStr".take(380)
    }

    private fun applyFlickSyncString(raw: String) {
        val parts = raw.split(";")
        if (parts.size < 5) return
        val teamOrd = parts[0].toIntOrNull() ?: return
        val turn = parts[1].toIntOrNull() ?: return
        val bx = parts[2].toFloatOrNull() ?: return
        val by = parts[3].toFloatOrNull() ?: return
        val coords = parts[4].split(",").mapNotNull { entry ->
            val f = entry.split(":")
            if (f.size == 3) Triple(f[0].toIntOrNull() ?: return@mapNotNull null, f[1].toFloatOrNull() ?: return@mapNotNull null, f[2].toFloatOrNull() ?: return@mapNotNull null)
            else null
        }.associateBy { it.first }

        _snapshot.update { s ->
            if (turn < s.turnCount) s else {
                val activeTeam = Team.entries.getOrElse(teamOrd) { Team.HOME }
                s.copy(
                    activeTeam = activeTeam,
                    turnCount = turn,
                    ball = s.ball.copy(x = bx, y = by, vx = 0f, vy = 0f),
                    pawns = s.pawns.map { p ->
                        val c = coords[p.id]
                        if (c != null) p.copy(x = c.second, y = c.third, vx = 0f, vy = 0f) else p
                    },
                    phase = MatchPhase.READY
                )
            }
        }
    }

    fun sendChatMessage(rawText: String) {
        val match = _onlineMatch.value ?: return
        if (match.memberUids.size != 2) return
        viewModelScope.launch {
            onlineRepo.sendMessage(match.id, match.memberUids, rawText)
        }
    }

    fun sendEmojiReaction(emoji: String) {
        if (emoji !in BoardDimensions.ALLOWED_EMOJIS) return
        val myTeam = localTeam()
        spawnFloatingEmoji(emoji, myTeam)
        emitHaptic(HapticCue.LIGHT_TICK)

        val match = _onlineMatch.value
        if (match != null && match.memberUids.size == 2) {
            viewModelScope.launch {
                onlineRepo.sendReaction(match.id, match.memberUids, myTeam, emoji)
            }
        }
    }

    private fun spawnFloatingEmoji(emoji: String, team: Team) {
        val item = FloatingEmoji(
            id = "${System.nanoTime()}-${Random.nextInt(999)}",
            emoji = emoji,
            team = team,
            progress = 0f,
            xOffsetFraction = Random.nextFloat() * 1.4f - 0.7f
        )
        _floatingEmojis.update { (it + item).takeLast(12) }
    }

    fun setChatDrawerOpen(open: Boolean) {
        _chatDrawerOpen.value = open
        if (open) _unreadChatCount.value = 0
    }

    fun rematch() {
        val c = _config.value
        if (c.mode == GameMode.ONLINE_HOST || c.mode == GameMode.ONLINE_GUEST) {
            returnHome()
            openOnlineLobby()
        } else {
            startMatch(c.mode, c.boardMode, c.difficulty, c.format, c.homeFormation, c.boardTheme)
        }
    }

    fun returnHome() {
        val mode = _config.value.mode
        val match = _onlineMatch.value
        if ((mode == GameMode.ONLINE_HOST || mode == GameMode.ONLINE_GUEST) && match != null && match.status == "active") {
            val myUid = Firebase.auth.currentUser?.uid
            val opponentUid = match.memberUids.firstOrNull { it != myUid }
            viewModelScope.launch {
                onlineRepo.finishMatch(match.id, opponentUid)
            }
        }
        cancelOnlineListeners()
        aiJob?.cancel()
        homeSlideDir = 0
        awaySlideDir = 0
        flickAimRotateDir = 0
        _chatDrawerOpen.value = false
        _onlineMatch.value = null
        _screen.value = AppScreen.HOME
    }

    private fun cancelOnlineListeners() {
        onlineMatchJob?.cancel()
        onlineMessagesJob?.cancel()
        onlineReactionsJob?.cancel()
        onlineMatchJob = null
        onlineMessagesJob = null
        onlineReactionsJob = null
    }

    fun togglePause() {
        _snapshot.update {
            when (it.phase) {
                MatchPhase.PAUSED -> it.copy(phase = phaseBeforePause)
                MatchPhase.READY, MatchPhase.AIMING, MatchPhase.SIMULATING, MatchPhase.AI_THINKING, MatchPhase.KICKOFF -> {
                    phaseBeforePause = if (it.phase == MatchPhase.AIMING) MatchPhase.READY else it.phase
                    it.copy(phase = MatchPhase.PAUSED, aimState = null, isChargingFlick = false)
                }
                else -> it
            }
        }
    }

    fun setCameraPreset(preset: CameraPreset) {
        targetPreset = preset
        userYawOffset = 0f
        userTiltOffset = 0f
        emitHaptic(HapticCue.LIGHT_TICK)
        viewModelScope.launch { repo.setCameraPreset(preset) }
    }

    fun orbitCamera(deltaYaw: Float, deltaTilt: Float) {
        userYawOffset = (userYawOffset + deltaYaw).coerceIn(-48f, 48f)
        userTiltOffset = (userTiltOffset + deltaTilt).coerceIn(-18f, 28f)
    }

    fun setBoardTheme(theme: BoardTheme) {
        _config.update { it.copy(boardTheme = theme) }
        emitHaptic(HapticCue.LIGHT_TICK)
        viewModelScope.launch { repo.setBoardTheme(theme) }
    }

    fun setBoardMode(mode: BoardMode) {
        _config.update { it.copy(boardMode = mode) }
        _snapshot.value = buildInitialSnapshot(_config.value, Team.HOME)
        emitHaptic(HapticCue.LIGHT_TICK)
        viewModelScope.launch { repo.setBoardMode(mode) }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        _preferences.update { it.copy(graphicsQuality = quality) }
        emitHaptic(HapticCue.LIGHT_TICK)
        viewModelScope.launch { repo.setGraphicsQuality(quality) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        audio.enabled = enabled
        _preferences.update { it.copy(soundEnabled = enabled) }
        viewModelScope.launch { repo.setSoundEnabled(enabled) }
    }

    fun setSfxEnabled(enabled: Boolean) {
        audio.sfxEnabled = enabled
        _preferences.update { it.copy(sfxEnabled = enabled) }
        viewModelScope.launch { repo.setSfxEnabled(enabled) }
    }

    fun setWhistleEnabled(enabled: Boolean) {
        audio.whistleEnabled = enabled
        _preferences.update { it.copy(whistleEnabled = enabled) }
        viewModelScope.launch { repo.setWhistleEnabled(enabled) }
    }

    fun setMasterVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audio.masterVolume = v
        _preferences.update { it.copy(masterVolume = v) }
        viewModelScope.launch { repo.setMasterVolume(v) }
    }

    fun setSfxVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audio.sfxVolume = v
        _preferences.update { it.copy(sfxVolume = v) }
        viewModelScope.launch { repo.setSfxVolume(v) }
    }

    fun setWhistleVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        audio.whistleVolume = v
        _preferences.update { it.copy(whistleVolume = v) }
        viewModelScope.launch { repo.setWhistleVolume(v) }
    }

    fun playTestSound() {
        audio.playTestSound()
    }

    fun pauseForSettings() {
        val mode = _config.value.mode
        val isOffline = mode == GameMode.VS_AI || mode == GameMode.PASS_AND_PLAY
        if (_screen.value == AppScreen.PLAYING && isOffline && _snapshot.value.phase != MatchPhase.PAUSED && _snapshot.value.phase != MatchPhase.FULL_TIME) {
            autoPausedForSettings = true
            togglePause()
        }
    }

    fun resumeFromSettings() {
        if (autoPausedForSettings) {
            autoPausedForSettings = false
            if (_snapshot.value.phase == MatchPhase.PAUSED) {
                togglePause()
            }
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _preferences.update { it.copy(hapticsEnabled = enabled) }
        viewModelScope.launch { repo.setHapticsEnabled(enabled) }
    }

    fun resetStats() {
        viewModelScope.launch { repo.resetStats() }
    }

    // ---- Flick Disc Touch Slingshot Aiming ----

    fun canUserAim(): Boolean {
        val s = _snapshot.value
        if (s.boardMode != BoardMode.FLICK) return false
        if (s.phase != MatchPhase.READY && s.phase != MatchPhase.AIMING) return false
        return when (_config.value.mode) {
            GameMode.VS_AI -> s.activeTeam == Team.HOME
            GameMode.PASS_AND_PLAY -> true
            GameMode.ONLINE_HOST -> s.activeTeam == Team.HOME
            GameMode.ONLINE_GUEST -> s.activeTeam == Team.AWAY
        }
    }

    fun tryBeginAim(worldX: Float, worldY: Float): Boolean {
        if (!canUserAim()) return false
        val s = _snapshot.value
        val activePawns = s.pawns.filter { it.team == s.activeTeam }
        val hit = activePawns.minByOrNull { hypot(it.x - worldX, it.y - worldY) } ?: return false
        if (hypot(hit.x - worldX, hit.y - worldY) <= hit.radius * 2.15f) {
            activeAimPawnId = hit.id
            _snapshot.update {
                it.copy(
                    phase = MatchPhase.AIMING,
                    selectedFlickPawnId = hit.id,
                    aimState = AimState(hit.id, if (it.activeTeam == Team.HOME) 1f else -1f, 0f, 0.08f)
                )
            }
            emitHaptic(HapticCue.SELECT)
            return true
        }
        return false
    }

    fun updateAim(worldX: Float, worldY: Float) {
        val pawnId = activeAimPawnId ?: return
        val pawn = _snapshot.value.pawns.firstOrNull { it.id == pawnId } ?: return
        val pullX = pawn.x - worldX
        val pullY = pawn.y - worldY
        val dist = hypot(pullX, pullY)
        if (dist < 0.04f) {
            _snapshot.update { it.copy(aimState = null) }
            return
        }
        val power = ((dist - 0.04f) / BoardDimensions.MAX_PULL_DISTANCE).coerceIn(0f, 1f)
        _snapshot.update {
            it.copy(aimState = AimState(pawnId, pullX / dist, pullY / dist, power))
        }
    }

    fun releaseAim() {
        val pawnId = activeAimPawnId
        activeAimPawnId = null
        val aim = _snapshot.value.aimState
        if (pawnId == null || aim == null || aim.power < 0.09f) {
            _snapshot.update { it.copy(phase = MatchPhase.READY, aimState = null) }
            return
        }
        launchPawn(pawnId, aim.dirX, aim.dirY, aim.power)
    }

    fun cancelAim() {
        activeAimPawnId = null
        if (_snapshot.value.phase == MatchPhase.AIMING) {
            _snapshot.update { it.copy(phase = MatchPhase.READY, aimState = null) }
        }
    }

    private fun launchPawn(pawnId: Int, dirX: Float, dirY: Float, power: Float) {
        val speed = BoardDimensions.MIN_FLICK_SPEED +
            (BoardDimensions.MAX_FLICK_SPEED - BoardDimensions.MIN_FLICK_SPEED) * power
        val team = _snapshot.value.activeTeam
        audio.playDiscFlick(power)
        emitHaptic(HapticCue.FLICK)

        _snapshot.update { snap ->
            val updatedPawns = snap.pawns.map { p ->
                if (p.id == pawnId) p.copy(vx = dirX * speed, vy = dirY * speed, hitFlash = 0.6f) else p
            }
            snap.copy(
                pawns = updatedPawns,
                aimState = null,
                phase = MatchPhase.SIMULATING,
                shotCountHome = snap.shotCountHome + if (team == Team.HOME) 1 else 0,
                shotCountAway = snap.shotCountAway + if (team == Team.AWAY) 1 else 0
            )
        }
    }

    private fun triggerAiTurn() {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val diff = _config.value.difficulty
            delay(diff.thinkDelayMs)
            val snap = _snapshot.value
            if (_screen.value != AppScreen.PLAYING || snap.phase != MatchPhase.AI_THINKING) return@launch
            val decision = FootballAi.chooseShot(snap.pawns, snap.ball, diff) ?: return@launch
            _snapshot.update {
                it.copy(aimState = AimState(decision.pawnId, decision.dirX, decision.dirY, decision.power * 0.85f))
            }
            delay(360L)
            if (_snapshot.value.phase == MatchPhase.AI_THINKING) {
                launchPawn(decision.pawnId, decision.dirX, decision.dirY, decision.power)
            }
        }
    }

    private fun emitHaptic(cue: HapticCue) {
        if (_preferences.value.hapticsEnabled) {
            _haptics.tryEmit(cue)
        }
    }

    private fun buildInitialSnapshot(config: MatchConfig, kickoffTeam: Team): MatchSnapshot {
        val pawns = mutableListOf<Pawn>()
        var nextId = 1

        formationPositions(Team.HOME, config.homeFormation).forEach { (num, x, y) ->
            pawns.add(Pawn(id = nextId++, team = Team.HOME, number = num, x = x, y = y, isGoalkeeper = num == 1))
        }
        formationPositions(Team.AWAY, config.awayFormation).forEach { (num, x, y) ->
            pawns.add(Pawn(id = nextId++, team = Team.AWAY, number = num, x = x, y = y, isGoalkeeper = num == 1))
        }

        val defaultSel = pawns.firstOrNull { it.team == kickoffTeam && it.number == 5 }?.id
            ?: pawns.firstOrNull { it.team == kickoffTeam }?.id

        return MatchSnapshot(
            boardMode = config.boardMode,
            pawns = pawns,
            homeRods = defaultFoosballRods(Team.HOME),
            awayRods = defaultFoosballRods(Team.AWAY),
            activeRodHome = 2,
            activeRodAway = 2,
            selectedFlickPawnId = defaultSel,
            flickAimAngleRad = if (kickoffTeam == Team.HOME) 0f else kotlin.math.PI.toFloat(),
            ball = Ball(x = 0f, y = 0f, z = 0f),
            activeTeam = kickoffTeam,
            phase = MatchPhase.READY,
            remainingSeconds = config.format.durationSeconds ?: 90
        )
    }

    override fun onCleared() {
        cancelOnlineListeners()
        super.onCleared()
    }
}
