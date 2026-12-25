package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.data.Ball
import com.example.data.BoardDimensions
import com.example.data.Particle
import com.example.data.Pawn
import com.example.data.Team
import com.example.data.Vec2
import com.example.data.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

sealed interface PhysicsEvent {
    data class PawnKickBall(val intensity: Float, val worldX: Float, val worldY: Float) : PhysicsEvent
    data class PawnHitPawn(val intensity: Float) : PhysicsEvent
    data class WallBounce(val intensity: Float) : PhysicsEvent
    data class PostHit(val intensity: Float, val worldX: Float, val worldY: Float) : PhysicsEvent
    data class BallLand(val intensity: Float) : PhysicsEvent
    data class GoalScored(val scoringTeam: Team, val worldX: Float, val worldY: Float) : PhysicsEvent
}

data class PhysicsStepResult(
    val pawns: List<Pawn>,
    val ball: Ball,
    val particles: List<Particle>,
    val events: List<PhysicsEvent>,
    val netRippleHomeDelta: Float,
    val netRippleAwayDelta: Float,
    val isSettled: Boolean
)

/**
 * Landscape Flick Disc 3D tabletop physics:
 * X = length (-1.50 Home goal left .. +1.50 Away goal right), Y = width (-0.92 .. +0.92).
 */
object PhysicsEngine {
    private const val SUBSTEPS = 6
    private const val PAWN_FRICTION = 2.65f
    private const val BALL_FRICTION = 1.15f
    private const val BALL_AIR_DRAG = 0.38f
    private const val GRAVITY = 5.4f
    private const val WALL_RESTITUTION = 0.80f
    private const val PAWN_RESTITUTION = 0.84f
    private const val BALL_PAWN_RESTITUTION = 0.90f
    private const val POST_RESTITUTION = 0.82f
    private const val PAWN_MASS = 2.6f
    private const val BALL_MASS = 1.0f
    private const val SETTLE_SPEED = 0.045f

    fun step(
        currentPawns: List<Pawn>,
        currentBall: Ball,
        currentParticles: List<Particle>,
        dtSec: Float,
        goalCelebrationOnly: Boolean = false
    ): PhysicsStepResult {
        val clampedDt = dtSec.coerceIn(0.001f, 0.04f)
        val subDt = clampedDt / SUBSTEPS

        val pawns = currentPawns.toMutableList()
        var ball = currentBall
        val particles = currentParticles.toMutableList()
        val events = mutableListOf<PhysicsEvent>()
        var rippleHome = 0f
        var rippleAway = 0f
        var goalTriggered = false

        val hl = BoardDimensions.PITCH_HALF_L // X half-length
        val hw = BoardDimensions.PITCH_HALF_W // Y half-width
        val gw = BoardDimensions.GOAL_HALF_W
        val gd = BoardDimensions.GOAL_DEPTH
        val pr = BoardDimensions.POST_RADIUS
        val cornerCut = BoardDimensions.CORNER_CUT

        val cornerSegments = listOf(
            Triple(-hl + cornerCut, -hw, Pair(-hl, -hw + cornerCut)),
            Triple(hl - cornerCut, -hw, Pair(hl, -hw + cornerCut)),
            Triple(-hl + cornerCut, hw, Pair(-hl, hw - cornerCut)),
            Triple(hl - cornerCut, hw, Pair(hl, hw - cornerCut))
        )

        val posts = listOf(
            Vec2(-hl, -gw),
            Vec2(-hl, gw),
            Vec2(hl, -gw),
            Vec2(hl, gw)
        )

        for (stepIdx in 0 until SUBSTEPS) {
            for (i in pawns.indices) {
                val p = pawns[i]
                var vx = p.vx
                var vy = p.vy
                val nx = p.x + vx * subDt
                val ny = p.y + vy * subDt
                val drag = kotlin.math.exp(-PAWN_FRICTION * subDt)
                vx *= drag
                vy *= drag
                if (hypot(vx, vy) < 0.015f) {
                    vx = 0f
                    vy = 0f
                }
                val flash = (p.hitFlash - subDt * 3.8f).coerceAtLeast(0f)
                pawns[i] = p.copy(x = nx, y = ny, vx = vx, vy = vy, hitFlash = flash)
            }

            var bx = ball.x + ball.vx * subDt
            var by = ball.y + ball.vy * subDt
            var bz = ball.z + ball.vz * subDt
            var bvx = ball.vx
            var bvy = ball.vy
            var bvz = ball.vz

            val speed2d = hypot(bvx, bvy)
            if (bz > 0.002f || bvz > 0.001f) {
                bvz -= GRAVITY * subDt
                val airDrag = kotlin.math.exp(-BALL_AIR_DRAG * subDt)
                bvx *= airDrag
                bvy *= airDrag
                if (bz <= 0f) {
                    bz = 0f
                    if (abs(bvz) > 0.35f) {
                        events.add(PhysicsEvent.BallLand((abs(bvz) / 2.2f).coerceIn(0.15f, 1f)))
                        bvz = -bvz * 0.46f
                    } else {
                        bvz = 0f
                    }
                }
            } else {
                bz = 0f
                bvz = 0f
                val groundDrag = kotlin.math.exp(-BALL_FRICTION * subDt)
                bvx *= groundDrag
                bvy *= groundDrag
                if (speed2d < 0.018f) {
                    bvx = 0f
                    bvy = 0f
                }
            }

            val rotX = ball.rotX + (bvy * subDt / ball.radius)
            val rotY = ball.rotY + (bvx * subDt / ball.radius)

            // Pawn vs walls (X = endlines, Y = sidelines)
            for (i in pawns.indices) {
                val p = pawns[i]
                var px = p.x
                var py = p.y
                var pvx = p.vx
                var pvy = p.vy

                if (py - p.radius < -hw) {
                    py = -hw + p.radius
                    if (pvy < 0f) {
                        val intensity = (abs(pvy) / 3.5f).coerceIn(0.1f, 1f)
                        pvy = -pvy * WALL_RESTITUTION
                        if (intensity > 0.25f) events.add(PhysicsEvent.WallBounce(intensity * 0.7f))
                    }
                } else if (py + p.radius > hw) {
                    py = hw - p.radius
                    if (pvy > 0f) {
                        val intensity = (abs(pvy) / 3.5f).coerceIn(0.1f, 1f)
                        pvy = -pvy * WALL_RESTITUTION
                        if (intensity > 0.25f) events.add(PhysicsEvent.WallBounce(intensity * 0.7f))
                    }
                }

                val maxEnd = if (abs(py) < gw - p.radius * 0.2f) hl + gd * 0.35f else hl
                if (px - p.radius < -maxEnd) {
                    px = -maxEnd + p.radius
                    if (pvx < 0f) pvx = -pvx * WALL_RESTITUTION
                } else if (px + p.radius > maxEnd) {
                    px = maxEnd - p.radius
                    if (pvx > 0f) pvx = -pvx * WALL_RESTITUTION
                }

                for (c in cornerSegments) {
                    val res = collideSegment(px, py, pvx, pvy, p.radius, c.first, c.second, c.third.first, c.third.second, WALL_RESTITUTION)
                    if (res != null) {
                        px = res.x; py = res.y; pvx = res.vx; pvy = res.vy
                    }
                }
                pawns[i] = p.copy(x = px, y = py, vx = pvx, vy = pvy)
            }

            // Ball vs top/bottom red rails (Y bounds)
            val inGoalMouthY = abs(by) < gw - ball.radius * 0.22f
            if (abs(bx) <= hl + ball.radius * 0.3f) {
                if (by - ball.radius < -hw) {
                    by = -hw + ball.radius
                    if (bvy < 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvy) / 3.5f).coerceIn(0.15f, 1f)))
                        bvy = -bvy * WALL_RESTITUTION
                    }
                } else if (by + ball.radius > hw) {
                    by = hw - ball.radius
                    if (bvy > 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvy) / 3.5f).coerceIn(0.15f, 1f)))
                        bvy = -bvy * WALL_RESTITUTION
                    }
                }
            }

            for (c in cornerSegments) {
                val res = collideSegment(bx, by, bvx, bvy, ball.radius, c.first, c.second, c.third.first, c.third.second, WALL_RESTITUTION)
                if (res != null) {
                    bx = res.x; by = res.y; bvx = res.vx; bvy = res.vy
                    if (res.impact > 0.4f) events.add(PhysicsEvent.WallBounce((res.impact / 3.5f).coerceIn(0.15f, 1f)))
                }
            }

            // Ball vs left/right end walls & goal mouths (X bounds)
            if (!inGoalMouthY) {
                if (bx - ball.radius < -hl && bx > -hl - gd * 0.4f) {
                    bx = -hl + ball.radius
                    if (bvx < 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvx) / 3.5f).coerceIn(0.15f, 1f)))
                        bvx = -bvx * WALL_RESTITUTION
                    }
                } else if (bx + ball.radius > hl && bx < hl + gd * 0.4f) {
                    bx = hl - ball.radius
                    if (bvx > 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvx) / 3.5f).coerceIn(0.15f, 1f)))
                        bvx = -bvx * WALL_RESTITUTION
                    }
                }
            } else if (!goalCelebrationOnly && !goalTriggered) {
                if (bx > hl + ball.radius * 0.72f) {
                    goalTriggered = true
                    rippleAway = 1f
                    events.add(PhysicsEvent.GoalScored(Team.HOME, bx, by))
                } else if (bx < -hl - ball.radius * 0.72f) {
                    goalTriggered = true
                    rippleHome = 1f
                    events.add(PhysicsEvent.GoalScored(Team.AWAY, bx, by))
                }
            }

            // Net cages left & right
            if (bx > hl) {
                if (by - ball.radius < -gw) { by = -gw + ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleAway = maxOf(rippleAway, 0.55f) }
                else if (by + ball.radius > gw) { by = gw - ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleAway = maxOf(rippleAway, 0.55f) }
                if (bx + ball.radius > hl + gd) { bx = hl + gd - ball.radius; bvx = -bvx * 0.25f; bvy *= 0.62f; rippleAway = 1f }
            } else if (bx < -hl) {
                if (by - ball.radius < -gw) { by = -gw + ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleHome = maxOf(rippleHome, 0.55f) }
                else if (by + ball.radius > gw) { by = gw - ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleHome = maxOf(rippleHome, 0.55f) }
                if (bx - ball.radius < -hl - gd) { bx = -hl - gd + ball.radius; bvx = -bvx * 0.25f; bvy *= 0.62f; rippleHome = 1f }
            }

            // Goalposts
            for (post in posts) {
                val dx = bx - post.x
                val dy = by - post.y
                val dist = hypot(dx, dy)
                val minDist = ball.radius + pr
                if (dist < minDist && dist > 1e-5f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    bx = post.x + nx * minDist
                    by = post.y + ny * minDist
                    val vn = bvx * nx + bvy * ny
                    if (vn < 0f) {
                        val intensity = (abs(vn) / 3.2f).coerceIn(0.25f, 1f)
                        bvx -= (1f + POST_RESTITUTION) * vn * nx
                        bvy -= (1f + POST_RESTITUTION) * vn * ny
                        bvz = maxOf(bvz, 0.45f * intensity)
                        events.add(PhysicsEvent.PostHit(intensity, post.x, post.y))
                        spawnSparks(particles, post.x, post.y, 0.10f, Color(0xFFFFD878), 8)
                    }
                }
            }

            // Pawn vs Pawn collisions
            for (i in 0 until pawns.size) {
                for (j in i + 1 until pawns.size) {
                    val a = pawns[i]
                    val b = pawns[j]
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val dist = hypot(dx, dy)
                    val minDist = a.radius + b.radius
                    if (dist < minDist && dist > 1e-5f) {
                        val nx = dx / dist
                        val ny = dy / dist
                        val overlap = (minDist - dist) * 0.5f
                        val ax = a.x - nx * overlap
                        val ay = a.y - ny * overlap
                        val bpx = b.x + nx * overlap
                        val bpy = b.y + ny * overlap
                        val rvx = b.vx - a.vx
                        val rvy = b.vy - a.vy
                        val vn = rvx * nx + rvy * ny
                        var avx = a.vx; var avy = a.vy; var bpvx = b.vx; var bpvy = b.vy
                        var flashA = a.hitFlash; var flashB = b.hitFlash
                        if (vn < 0f) {
                            val impulse = -(1f + PAWN_RESTITUTION) * vn / (1f / PAWN_MASS + 1f / PAWN_MASS)
                            avx -= (impulse * nx) / PAWN_MASS
                            avy -= (impulse * ny) / PAWN_MASS
                            bpvx += (impulse * nx) / PAWN_MASS
                            bpvy += (impulse * ny) / PAWN_MASS
                            val intensity = (abs(vn) / 3.5f).coerceIn(0.1f, 1f)
                            if (intensity > 0.2f) {
                                events.add(PhysicsEvent.PawnHitPawn(intensity))
                                flashA = intensity * 0.6f
                                flashB = intensity * 0.6f
                            }
                        }
                        pawns[i] = a.copy(x = ax, y = ay, vx = avx, vy = avy, hitFlash = flashA)
                        pawns[j] = b.copy(x = bpx, y = bpy, vx = bpvx, vy = bpvy, hitFlash = flashB)
                    }
                }
            }

            // Pawn vs Ball collisions
            for (i in pawns.indices) {
                val p = pawns[i]
                val dx = bx - p.x
                val dy = by - p.y
                val dist = hypot(dx, dy)
                val minDist = p.radius + ball.radius
                if (dist < minDist && dist > 1e-5f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = minDist - dist
                    val pShare = BALL_MASS / (PAWN_MASS + BALL_MASS)
                    val bShare = PAWN_MASS / (PAWN_MASS + BALL_MASS)
                    val px = p.x - nx * overlap * pShare
                    val py = p.y - ny * overlap * pShare
                    bx += nx * overlap * bShare
                    by += ny * overlap * bShare

                    val rvx = bvx - p.vx
                    val rvy = bvy - p.vy
                    val vn = rvx * nx + rvy * ny
                    var pvx = p.vx; var pvy = p.vy; var flash = p.hitFlash
                    if (vn < 0f) {
                        val impulse = -(1f + BALL_PAWN_RESTITUTION) * vn / (1f / PAWN_MASS + 1f / BALL_MASS)
                        pvx -= (impulse * nx) / PAWN_MASS
                        pvy -= (impulse * ny) / PAWN_MASS
                        bvx += (impulse * nx) / BALL_MASS
                        bvy += (impulse * ny) / BALL_MASS
                        val impactPower = abs(vn)
                        if (impactPower > 1.35f) {
                            bvz = maxOf(bvz, ((impactPower - 1.1f) * 0.42f).coerceAtMost(1.38f))
                        }
                        val intensity = (impactPower / 3.2f).coerceIn(0.18f, 1f)
                        events.add(PhysicsEvent.PawnKickBall(intensity, bx, by))
                        flash = 1f
                        if (intensity > 0.42f) {
                            spawnSparks(particles, bx - nx * ball.radius, by - ny * ball.radius, 0.04f, Color(0xFFF6E7B0), 6)
                        }
                    }
                    pawns[i] = p.copy(x = px, y = py, vx = pvx, vy = pvy, hitFlash = flash)
                }
            }

            ball = ball.copy(x = bx, y = by, z = bz, vx = bvx, vy = bvy, vz = bvz, rotX = rotX, rotY = rotY)
        }

        val ballSpeed = hypot(ball.vx, ball.vy)
        val newTrail = if (ballSpeed > 0.7f) {
            (ball.trail + Vec3(ball.x, ball.y, ball.z + ball.radius * 0.9f)).takeLast(12)
        } else if (ball.trail.isNotEmpty()) {
            ball.trail.drop(1)
        } else {
            emptyList()
        }
        ball = ball.copy(trail = newTrail)

        val iter = particles.listIterator()
        while (iter.hasNext()) {
            val pt = iter.next()
            val newLife = pt.life - clampedDt
            if (newLife <= 0f) {
                iter.remove()
            } else {
                val grav = if (pt.isConfetti) 1.55f else 4.2f
                val drag = if (pt.isConfetti) 0.94f else 0.97f
                val nVz = (pt.vz - grav * clampedDt) * drag
                val flutter = if (pt.isConfetti) sin(pt.spin + newLife * 11f) * 0.45f * clampedDt else 0f
                val nZ = (pt.z + nVz * clampedDt).coerceAtLeast(0f)
                iter.set(
                    pt.copy(
                        x = pt.x + pt.vx * clampedDt + flutter,
                        y = pt.y + pt.vy * clampedDt,
                        z = nZ,
                        vx = pt.vx * drag,
                        vy = pt.vy * drag,
                        vz = if (nZ <= 0f && pt.isConfetti) 0f else nVz,
                        life = newLife,
                        spin = pt.spin + clampedDt * 6f
                    )
                )
            }
        }

        val maxPawnSpeed = pawns.maxOfOrNull { hypot(it.vx, it.vy) } ?: 0f
        val settled = maxPawnSpeed < SETTLE_SPEED && ballSpeed < SETTLE_SPEED && ball.z < 0.02f && abs(ball.vz) < 0.05f

        return PhysicsStepResult(pawns, ball, particles, events, rippleHome, rippleAway, settled)
    }

    private data class SegHit(val x: Float, val y: Float, val vx: Float, val vy: Float, val impact: Float)

    private fun collideSegment(
        px: Float, py: Float, vx: Float, vy: Float, radius: Float,
        ax: Float, ay: Float, bx: Float, by: Float, restitution: Float
    ): SegHit? {
        val abx = bx - ax; val aby = by - ay
        val abLenSq = abx * abx + aby * aby
        if (abLenSq < 1e-6f) return null
        val t = (((px - ax) * abx + (py - ay) * aby) / abLenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t; val cy = ay + aby * t
        val dx = px - cx; val dy = py - cy
        val dist = hypot(dx, dy)
        if (dist >= radius || dist < 1e-6f) return null
        val nx = dx / dist; val ny = dy / dist
        val vn = vx * nx + vy * ny
        if (vn >= 0f) return SegHit(cx + nx * radius, cy + ny * radius, vx, vy, 0f)
        return SegHit(cx + nx * radius, cy + ny * radius, vx - (1f + restitution) * vn * nx, vy - (1f + restitution) * vn * ny, abs(vn))
    }

    fun spawnSparks(target: MutableList<Particle>, x: Float, y: Float, z: Float, color: Color, count: Int) {
        repeat(count) {
            val angle = Random.nextFloat() * 6.283f
            val speed = 0.55f + Random.nextFloat() * 1.4f
            target.add(
                Particle(x, y, z, cos(angle) * speed, sin(angle) * speed, 0.7f + Random.nextFloat() * 1.4f, color, 0.018f + Random.nextFloat() * 0.018f, 0.30f + Random.nextFloat() * 0.25f, 0.55f)
            )
        }
    }

    fun spawnGoalConfetti(goalX: Float, goalY: Float, teamColor: Color): List<Particle> {
        val palette = listOf(teamColor, Color(0xFFF6D98C), Color(0xFFF4F1E8), Color(0xFF53E09C))
        return List(44) { i ->
            val angle = Random.nextFloat() * 6.283f
            val speed = 0.45f + Random.nextFloat() * 1.8f
            Particle(
                x = goalX.coerceIn(-BoardDimensions.PITCH_HALF_L, BoardDimensions.PITCH_HALF_L),
                y = goalY.coerceIn(-BoardDimensions.PITCH_HALF_W, BoardDimensions.PITCH_HALF_W),
                z = 0.14f + Random.nextFloat() * 0.26f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                vz = 1.6f + Random.nextFloat() * 1.6f,
                color = palette[i % palette.size],
                size = 0.026f + Random.nextFloat() * 0.022f,
                life = 1.5f + Random.nextFloat() * 0.9f,
                maxLife = 2.4f,
                isConfetti = true,
                spin = Random.nextFloat() * 6.28f
            )
        }
    }

    fun predictAimDots(pawn: Pawn, dirX: Float, dirY: Float, power: Float): List<Vec2> {
        val dots = mutableListOf<Vec2>()
        val speed = BoardDimensions.MIN_FLICK_SPEED + (BoardDimensions.MAX_FLICK_SPEED - BoardDimensions.MIN_FLICK_SPEED) * power
        var x = pawn.x; var y = pawn.y
        var vx = dirX * speed; var vy = dirY * speed
        val hl = BoardDimensions.PITCH_HALF_L - pawn.radius
        val hw = BoardDimensions.PITCH_HALF_W - pawn.radius
        val dt = 0.028f
        val maxDots = (6 + (power * 8).toInt()).coerceIn(5, 14)

        for (i in 0 until maxDots) {
            x += vx * dt; y += vy * dt
            if (x < -hl) { x = -hl + (-hl - x); vx = -vx * WALL_RESTITUTION }
            else if (x > hl) { x = hl - (x - hl); vx = -vx * WALL_RESTITUTION }
            if (y < -hw) { y = -hw + (-hw - y); vy = -vy * WALL_RESTITUTION }
            else if (y > hw) { y = hw - (y - hw); vy = -vy * WALL_RESTITUTION }
            val drag = kotlin.math.exp(-PAWN_FRICTION * dt)
            vx *= drag; vy *= drag
            dots.add(Vec2(x, y))
        }
        return dots
    }

    fun angleOf(dx: Float, dy: Float): Float = atan2(dy, dx)
}
