package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pitchDataStore by preferencesDataStore(name = "pitch_3d_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SOUND = booleanPreferencesKey("sound_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val CAMERA = stringPreferencesKey("camera_preset")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val BOARD_MODE = stringPreferencesKey("board_mode")
        val FORMATION = stringPreferencesKey("formation")
        val DIFFICULTY = stringPreferencesKey("difficulty")
        val FORMAT = stringPreferencesKey("match_format")

        val MATCHES_PLAYED = intPreferencesKey("stat_matches")
        val WINS = intPreferencesKey("stat_wins")
        val GOALS_SCORED = intPreferencesKey("stat_goals_scored")
        val GOALS_CONCEDED = intPreferencesKey("stat_goals_conceded")
        val CURRENT_STREAK = intPreferencesKey("stat_current_streak")
        val BEST_STREAK = intPreferencesKey("stat_best_streak")
    }

    val preferencesFlow: Flow<UserPreferences> = context.pitchDataStore.data.map { prefs ->
        UserPreferences(
            soundEnabled = prefs[Keys.SOUND] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            cameraPreset = prefs[Keys.CAMERA]?.let { name ->
                CameraPreset.entries.firstOrNull { it.name == name }
            } ?: CameraPreset.BROADCAST,
            boardTheme = prefs[Keys.BOARD_THEME]?.let { name ->
                BoardTheme.entries.firstOrNull { it.name == name }
            } ?: BoardTheme.CLASSIC,
            boardMode = prefs[Keys.BOARD_MODE]?.let { name ->
                BoardMode.entries.firstOrNull { it.name == name }
            } ?: BoardMode.FOOSBALL,
            formation = prefs[Keys.FORMATION]?.let { name ->
                Formation.entries.firstOrNull { it.name == name }
            } ?: Formation.BALANCED,
            difficulty = prefs[Keys.DIFFICULTY]?.let { name ->
                Difficulty.entries.firstOrNull { it.name == name }
            } ?: Difficulty.PRO,
            matchFormat = prefs[Keys.FORMAT]?.let { name ->
                MatchFormat.entries.firstOrNull { it.name == name }
            } ?: MatchFormat.FIRST_TO_5
        )
    }

    val statsFlow: Flow<ClubStats> = context.pitchDataStore.data.map { prefs ->
        ClubStats(
            matchesPlayed = prefs[Keys.MATCHES_PLAYED] ?: 0,
            wins = prefs[Keys.WINS] ?: 0,
            goalsScored = prefs[Keys.GOALS_SCORED] ?: 0,
            goalsConceded = prefs[Keys.GOALS_CONCEDED] ?: 0,
            currentStreak = prefs[Keys.CURRENT_STREAK] ?: 0,
            bestStreak = prefs[Keys.BEST_STREAK] ?: 0
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.pitchDataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.pitchDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setCameraPreset(preset: CameraPreset) {
        context.pitchDataStore.edit { it[Keys.CAMERA] = preset.name }
    }

    suspend fun setBoardTheme(theme: BoardTheme) {
        context.pitchDataStore.edit { it[Keys.BOARD_THEME] = theme.name }
    }

    suspend fun setBoardMode(mode: BoardMode) {
        context.pitchDataStore.edit { it[Keys.BOARD_MODE] = mode.name }
    }

    suspend fun setFormation(formation: Formation) {
        context.pitchDataStore.edit { it[Keys.FORMATION] = formation.name }
    }

    suspend fun setDifficulty(difficulty: Difficulty) {
        context.pitchDataStore.edit { it[Keys.DIFFICULTY] = difficulty.name }
    }

    suspend fun setMatchFormat(format: MatchFormat) {
        context.pitchDataStore.edit { it[Keys.FORMAT] = format.name }
    }

    suspend fun recordMatchResult(homeGoals: Int, awayGoals: Int, trackStreak: Boolean) {
        context.pitchDataStore.edit { prefs ->
            prefs[Keys.MATCHES_PLAYED] = (prefs[Keys.MATCHES_PLAYED] ?: 0) + 1
            prefs[Keys.GOALS_SCORED] = (prefs[Keys.GOALS_SCORED] ?: 0) + homeGoals
            prefs[Keys.GOALS_CONCEDED] = (prefs[Keys.GOALS_CONCEDED] ?: 0) + awayGoals
            if (trackStreak) {
                if (homeGoals > awayGoals) {
                    val streak = (prefs[Keys.CURRENT_STREAK] ?: 0) + 1
                    prefs[Keys.WINS] = (prefs[Keys.WINS] ?: 0) + 1
                    prefs[Keys.CURRENT_STREAK] = streak
                    prefs[Keys.BEST_STREAK] = maxOf(prefs[Keys.BEST_STREAK] ?: 0, streak)
                } else if (homeGoals < awayGoals) {
                    prefs[Keys.CURRENT_STREAK] = 0
                }
            }
        }
    }

    suspend fun resetStats() {
        context.pitchDataStore.edit { prefs ->
            prefs[Keys.MATCHES_PLAYED] = 0
            prefs[Keys.WINS] = 0
            prefs[Keys.GOALS_SCORED] = 0
            prefs[Keys.GOALS_CONCEDED] = 0
            prefs[Keys.CURRENT_STREAK] = 0
            prefs[Keys.BEST_STREAK] = 0
        }
    }
}
