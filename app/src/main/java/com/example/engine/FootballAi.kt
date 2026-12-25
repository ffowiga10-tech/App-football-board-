package com.example.engine

import com.example.data.Ball
import com.example.data.BoardDimensions
import com.example.data.Difficulty
import com.example.data.Pawn
import com.example.data.Team
import com.example.data.Vec2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class AiDecision(
    val pawnId: Int,
    val dirX: Float,
    val dirY: Float,
    val power: Float
)

/** Landscape Flick Disc AI shooting Away (right) toward Home goal (-PITCH_HALF_L, 0). */
object FootballAi {

    fun chooseShot(
        pawns: List<Pawn>,
        ball: Ball,
        difficulty: Difficulty
    ): AiDecision? {
        val aiPawns = pawns.filter { it.team == Team.AWAY }
        if (aiPawns.isEmpty()) return null

        val targetGoalX = -BoardDimensions.PITCH_HALF_L
        val goalHalfW = BoardDimensions.GOAL_HALF_W * 0.68f
        val hw = BoardDimensions.PITCH_HALF_W

        val targets = mutableListOf(
            Vec2(targetGoalX, 0f),
            Vec2(targetGoalX, -goalHalfW),
            Vec2(targetGoalX, goalHalfW)
        )
        if (difficulty != Difficulty.ROOKIE) {
            targets.add(Vec2(targetGoalX, -hw * 2f))
            targets.add(Vec2(targetGoalX, hw * 2f))
        }

        var bestScore = Float.NEGATIVE_INFINITY
        var bestDecision: AiDecision? = null
        val ballPos = Vec2(ball.x, ball.y)
        val dangerZone = ball.x > 0.72f

        for (pawn in aiPawns) {
            val pawnPos = Vec2(pawn.x, pawn.y)
            val keeperPenalty = if (pawn.isGoalkeeper && !dangerZone) -0.95f else 0f
            for (target in targets) {
                val ballToTarget = target - ballPos
                val targetDist = ballToTarget.length().coerceAtLeast(0.05f)
                val hitDir = ballToTarget * (1f / targetDist)
                val contactDist = pawn.radius + ball.radius * 0.92f
                val idealHitPoint = ballPos - hitDir * contactDist
                val pawnToHit = idealHitPoint - pawnPos
                val approachDist = pawnToHit.length().coerceAtLeast(0.05f)
                val approachDir = pawnToHit * (1f / approachDist)
                val alignment = approachDir.dot(hitDir)

                var score = alignment * 1.9f - approachDist * 0.7f + keeperPenalty
                val blocked = pawns.any { other ->
                    other.id != pawn.id && segmentDistance(pawnPos, idealHitPoint, Vec2(other.x, other.y)) < (pawn.radius + other.radius * 0.85f)
                }
                if (blocked) score -= 1.35f
                if (kotlin.math.abs(target.y) > hw) score -= 0.48f
                if (hitDir.x > 0.15f) score -= 2.4f
                if (dangerZone && pawn.x > ball.x && hitDir.x < -0.35f) score += 0.95f

                val basePower = (0.58f + (approachDist + targetDist * 0.35f) * 0.24f).coerceIn(0.45f, 1.0f)
                if (score > bestScore) {
                    bestScore = score
                    bestDecision = AiDecision(pawn.id, approachDir.x, approachDir.y, (basePower * difficulty.powerScale).coerceIn(0.38f, 1f))
                }
            }
        }

        val chosen = bestDecision ?: run {
            val fallback = aiPawns.minByOrNull { hypot(it.x - ball.x, it.y - ball.y) } ?: return null
            val dir = (ballPos - Vec2(fallback.x, fallback.y)).normalized()
            AiDecision(fallback.id, dir.x, dir.y, 0.72f)
        }

        val noise = (Random.nextFloat() * 2f - 1f) * difficulty.accuracyNoiseRad
        val c = cos(noise); val s = sin(noise)
        val rx = chosen.dirX * c - chosen.dirY * s
        val ry = chosen.dirX * s + chosen.dirY * c
        val len = hypot(rx, ry).coerceAtLeast(1e-5f)
        val powerJitter = (Random.nextFloat() - 0.5f) * (difficulty.accuracyNoiseRad * 0.45f)
        return chosen.copy(dirX = rx / len, dirY = ry / len, power = (chosen.power + powerJitter).coerceIn(0.36f, 1f))
    }

    private fun segmentDistance(a: Vec2, b: Vec2, p: Vec2): Float {
        val ab = b - a
        val lenSq = ab.lengthSq()
        if (lenSq < 1e-6f) return (p - a).length()
        val t = ((p - a).dot(ab) / lenSq).coerceIn(0f, 1f)
        return (p - (a + ab * t)).length()
    }
}
