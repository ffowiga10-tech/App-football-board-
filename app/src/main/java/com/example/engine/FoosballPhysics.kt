package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.data.Ball
import com.example.data.BoardDimensions
import com.example.data.Difficulty
import com.example.data.FoosballRod
import com.example.data.Particle
import com.example.data.Team
import com.example.data.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class FoosballStepResult(
    val homeRods: List<FoosballRod>,
    val awayRods: List<FoosballRod>,
    val ball: Ball,
    val particles: List<Particle>,
    val events: List<PhysicsEvent>,
    val netRippleHomeDelta: Float,
    val netRippleAwayDelta: Float
)

/**
 * Real-time classic 8-rod foosball physics simulation in landscape orientation:
 * X = length (Home goal left -1.50, Away goal right +1.50), Y = width (-0.92..+0.92).
 */
object FoosballPhysics {
    private const val SUBSTEPS = 6
    private const val ROD_SLIDE_SPEED = 1.65f
    private const val BALL_FRICTION = 0.22f
    private const val GRAVITY = 5.4f
    private const val RAIL_RESTITUTION = 0.84f
    private const val KICK_SPEED_BOOST = 3.85f
    private const val MAX_BALL_SPEED = 4.65f

    fun step(
        homeRodsIn: List<FoosballRod>,
        awayRodsIn: List<FoosballRod>,
        homeSlideDir: Int,
        homeActiveRod: Int,
        awaySlideDir: Int,
        awayActiveRod: Int,
        ballIn: Ball,
        particlesIn: List<Particle>,
        dtSec: Float,
        goalCelebrationOnly: Boolean = false
    ): FoosballStepResult {
        val dt = dtSec.coerceIn(0.001f, 0.04f)
        val subDt = dt / SUBSTEPS

        val homeRods = homeRodsIn.toMutableList()
        val awayRods = awayRodsIn.toMutableList()
        val particles = particlesIn.toMutableList()
        val events = mutableListOf<PhysicsEvent>()
        var ball = ballIn
        var rippleHome = 0f
        var rippleAway = 0f
        var goalTriggered = false

        val hl = BoardDimensions.PITCH_HALF_L // X half-length
        val hw = BoardDimensions.PITCH_HALF_W // Y half-width
        val gw = BoardDimensions.GOAL_HALF_W
        val gd = BoardDimensions.GOAL_DEPTH
        val pr = BoardDimensions.POST_RADIUS

        for (step in 0 until SUBSTEPS) {
            // 1. Slide active rods & animate kick swings
            updateRods(homeRods, homeActiveRod, homeSlideDir, subDt)
            updateRods(awayRods, awayActiveRod, awaySlideDir, subDt)

            // 2. Move ball
            var bx = ball.x + ball.vx * subDt
            var by = ball.y + ball.vy * subDt
            var bz = ball.z + ball.vz * subDt
            var bvx = ball.vx
            var bvy = ball.vy
            var bvz = ball.vz

            if (bz > 0.002f || bvz > 0.001f) {
                bvz -= GRAVITY * subDt
                if (bz <= 0f) {
                    bz = 0f
                    if (abs(bvz) > 0.35f) {
                        events.add(PhysicsEvent.BallLand((abs(bvz) / 2.2f).coerceIn(0.15f, 1f)))
                        bvz = -bvz * 0.42f
                    } else {
                        bvz = 0f
                    }
                }
            } else {
                val drag = kotlin.math.exp(-BALL_FRICTION * subDt)
                bvx *= drag
                bvy *= drag
            }

            // Clamp maximum velocity for snappy readable arcade play
            val speed = hypot(bvx, bvy)
            if (speed > MAX_BALL_SPEED) {
                val scale = MAX_BALL_SPEED / speed
                bvx *= scale
                bvy *= scale
            }

            // 3. Top & bottom red rails (Y bounds)
            if (abs(bx) <= hl + ball.radius * 0.3f) {
                if (by - ball.radius < -hw) {
                    by = -hw + ball.radius
                    if (bvy < 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvy) / 3.5f).coerceIn(0.15f, 1f)))
                        bvy = -bvy * RAIL_RESTITUTION
                    }
                } else if (by + ball.radius > hw) {
                    by = hw - ball.radius
                    if (bvy > 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvy) / 3.5f).coerceIn(0.15f, 1f)))
                        bvy = -bvy * RAIL_RESTITUTION
                    }
                }
            }

            // 4. Left & right end walls + goal mouths (X bounds)
            val inGoalMouthY = abs(by) < gw - ball.radius * 0.22f
            if (!inGoalMouthY) {
                if (bx - ball.radius < -hl && bx > -hl - gd * 0.45f) {
                    bx = -hl + ball.radius
                    if (bvx < 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvx) / 3.5f).coerceIn(0.15f, 1f)))
                        bvx = -bvx * RAIL_RESTITUTION
                    }
                } else if (bx + ball.radius > hl && bx < hl + gd * 0.45f) {
                    bx = hl - ball.radius
                    if (bvx > 0f) {
                        events.add(PhysicsEvent.WallBounce((abs(bvx) / 3.5f).coerceIn(0.15f, 1f)))
                        bvx = -bvx * RAIL_RESTITUTION
                    }
                }
            } else if (!goalCelebrationOnly && !goalTriggered) {
                // Home attacks right (+hl), Away attacks left (-hl)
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

            // Goal cage containment (left & right nets)
            if (bx > hl) {
                if (by - ball.radius < -gw) {
                    by = -gw + ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleAway = maxOf(rippleAway, 0.55f)
                } else if (by + ball.radius > gw) {
                    by = gw - ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleAway = maxOf(rippleAway, 0.55f)
                }
                if (bx + ball.radius > hl + gd) {
                    bx = hl + gd - ball.radius; bvx = -bvx * 0.25f; bvy *= 0.62f; rippleAway = 1f
                }
            } else if (bx < -hl) {
                if (by - ball.radius < -gw) {
                    by = -gw + ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleHome = maxOf(rippleHome, 0.55f)
                } else if (by + ball.radius > gw) {
                    by = gw - ball.radius; bvy = -bvy * 0.35f; bvx *= 0.65f; rippleHome = maxOf(rippleHome, 0.55f)
                }
                if (bx - ball.radius < -hl - gd) {
                    bx = -hl - gd + ball.radius; bvx = -bvx * 0.25f; bvy *= 0.62f; rippleHome = 1f
                }
            }

            // 5. Goalposts (cylinders at ±hl, ±gw)
            val posts = listOf(Pair(-hl, -gw), Pair(-hl, gw), Pair(hl, -gw), Pair(hl, gw))
            for ((px, py) in posts) {
                val dx = bx - px
                val dy = by - py
                val dist = hypot(dx, dy)
                val minDist = ball.radius + pr
                if (dist < minDist && dist > 1e-5f) {
                    val nx = dx / dist
                    val ny = dy / dist
                    bx = px + nx * minDist
                    by = py + ny * minDist
                    val vn = bvx * nx + bvy * ny
                    if (vn < 0f) {
                        val intensity = (abs(vn) / 3.2f).coerceIn(0.25f, 1f)
                        bvx -= 1.82f * vn * nx
                        bvy -= 1.82f * vn * ny
                        bvz = maxOf(bvz, 0.42f * intensity)
                        events.add(PhysicsEvent.PostHit(intensity, px, py))
                        PhysicsEngine.spawnSparks(particles, px, py, 0.1f, Color(0xFFFFD878), 7)
                    }
                }
            }

            // 6. Collide ball with all 22 miniature foosball players mounted on the 8 rods!
            val allRods = homeRods + awayRods
            for (rod in allRods) {
                val attackDir = if (rod.team == Team.HOME) 1f else -1f
                val isKicking = rod.kickTimer > 0.04f && rod.kickTimer < BoardDimensions.KICK_DURATION_SEC - 0.03f
                val footOffsetX = sin(rod.kickAngleRad) * 0.085f * attackDir

                for (baseY in rod.figureBaseYs) {
                    val fy = baseY + rod.offsetY
                    val fx = rod.worldX + footOffsetX
                    val dx = bx - fx
                    val dy = by - fy
                    val rx = BoardDimensions.FIGURE_HIT_RADIUS_X + ball.radius
                    val ry = BoardDimensions.FIGURE_HIT_RADIUS_Y + ball.radius

                    if (abs(dx) < rx && abs(dy) < ry) {
                        val normDist = hypot(dx / rx, dy / ry)
                        if (normDist < 1f && normDist > 1e-5f) {
                            val nx = (dx / rx) / normDist
                            val ny = (dy / ry) / normDist
                            bx = fx + nx * rx
                            by = fy + ny * ry

                            if (isKicking) {
                                // Crisp powerful kick forward toward rival goal with angled bank spin!
                                val kickAngleY = ((dy / ry) * 1.15f + rod.lastVelY * 0.25f).coerceIn(-1.2f, 1.2f)
                                bvx = attackDir * KICK_SPEED_BOOST
                                bvy = kickAngleY * 2.15f
                                bvz = maxOf(bvz, 0.65f)
                                events.add(PhysicsEvent.PawnKickBall(0.95f, bx, by))
                                PhysicsEngine.spawnSparks(particles, bx, by, 0.05f, Color(0xFFF6E7B0), 6)
                            } else {
                                // Firm block / redirect with subtle rod slide deflection
                                val vn = bvx * nx + bvy * ny
                                if (vn < 0f) {
                                    bvx -= 1.65f * vn * nx
                                    bvy -= 1.65f * vn * ny
                                }
                                bvy += rod.lastVelY * 0.45f
                                if (abs(bvx) < 0.25f && abs(bvy) < 0.25f) {
                                    bvx += attackDir * 0.35f
                                }
                                events.add(PhysicsEvent.PawnKickBall(0.45f, bx, by))
                            }
                        }
                    }
                }
            }

            // Gently prevent dead-spot stall right between rods out of reach
            if (!goalCelebrationOnly && hypot(bvx, bvy) < 0.06f && abs(bx) < hl * 0.96f) {
                val nearestHome = homeRods.any { abs(it.worldX - bx) < 0.16f }
                val nearestAway = awayRods.any { abs(it.worldX - bx) < 0.16f }
                if (!nearestHome && !nearestAway) {
                    bvx += (if (bx > 0) -0.18f else 0.18f) * subDt * 6f
                }
            }

            // Roll rotation matching landscape X/Y movement
            val rotX = ball.rotX + (bvy * subDt / ball.radius)
            val rotY = ball.rotY + (bvx * subDt / ball.radius)

            ball = ball.copy(
                x = bx,
                y = by,
                z = bz,
                vx = bvx,
                vy = bvy,
                vz = bvz,
                rotX = rotX,
                rotY = rotY
            )
        }

        // Update trail
        val bSpeed = hypot(ball.vx, ball.vy)
        val newTrail = if (bSpeed > 0.7f) {
            (ball.trail + Vec3(ball.x, ball.y, ball.z + ball.radius * 0.9f)).takeLast(12)
        } else if (ball.trail.isNotEmpty()) {
            ball.trail.drop(1)
        } else {
            emptyList()
        }
        ball = ball.copy(trail = newTrail)

        // Update particles
        val iter = particles.listIterator()
        while (iter.hasNext()) {
            val pt = iter.next()
            val newLife = pt.life - dt
            if (newLife <= 0f) {
                iter.remove()
            } else {
                val grav = if (pt.isConfetti) 1.55f else 4.2f
                val drag = if (pt.isConfetti) 0.94f else 0.97f
                val nVz = (pt.vz - grav * dt) * drag
                val flutter = if (pt.isConfetti) sin(pt.spin + newLife * 11f) * 0.45f * dt else 0f
                val nZ = (pt.z + nVz * dt).coerceAtLeast(0f)
                iter.set(
                    pt.copy(
                        x = pt.x + pt.vx * dt + flutter,
                        y = pt.y + pt.vy * dt,
                        z = nZ,
                        vx = pt.vx * drag,
                        vy = pt.vy * drag,
                        vz = if (nZ <= 0f && pt.isConfetti) 0f else nVz,
                        life = newLife,
                        spin = pt.spin + dt * 6f
                    )
                )
            }
        }

        return FoosballStepResult(
            homeRods = homeRods,
            awayRods = awayRods,
            ball = ball,
            particles = particles,
            events = events,
            netRippleHomeDelta = rippleHome,
            netRippleAwayDelta = rippleAway
        )
    }

    private fun updateRods(
        rods: MutableList<FoosballRod>,
        activeIndex: Int,
        slideDir: Int,
        dt: Float
    ) {
        for (i in rods.indices) {
            val r = rods[i]
            val velY = if (i == activeIndex) slideDir * ROD_SLIDE_SPEED else 0f
            val nextOffset = (r.offsetY + velY * dt).coerceIn(-r.maxSlideY, r.maxSlideY)
            val nextTimer = (r.kickTimer - dt).coerceAtLeast(0f)
            val kickPhase = if (nextTimer > 0f) {
                val progress = 1f - (nextTimer / BoardDimensions.KICK_DURATION_SEC)
                // Crisp backswing -> snap forward -> return
                sin(progress * PI.toFloat()) * 1.18f
            } else {
                0f
            }
            rods[i] = r.copy(
                offsetY = nextOffset,
                kickTimer = nextTimer,
                kickAngleRad = kickPhase,
                lastVelY = velY
            )
        }
    }

    /** Compute smart AI rod selection, slide direction, and kick trigger for Away (Blue) rods. */
    fun computeAiInput(
        awayRods: List<FoosballRod>,
        ball: Ball,
        difficulty: Difficulty
    ): Triple<Int, Int, Boolean> {
        // Choose closest rod facing the ball (prefer rods slightly behind/right of ball to attack left)
        val bestRod = awayRods.minByOrNull { rod ->
            val dx = rod.worldX - ball.x
            if (dx >= -0.10f) abs(dx) else abs(dx) + 1.2f
        } ?: return Triple(2, 0, false)

        val nearestFigOffset = bestRod.figureBaseYs
            .minByOrNull { abs((it + bestRod.offsetY) - ball.y) } ?: 0f
        val figY = nearestFigOffset + bestRod.offsetY
        val dy = ball.y - figY

        val deadZone = when (difficulty) {
            Difficulty.ROOKIE -> 0.14f
            Difficulty.PRO -> 0.07f
            Difficulty.LEGEND -> 0.03f
        }
        val slideDir = when {
            dy > deadZone -> 1
            dy < -deadZone -> -1
            else -> 0
        }

        val kickChance = when (difficulty) {
            Difficulty.ROOKIE -> 0.18f
            Difficulty.PRO -> 0.55f
            Difficulty.LEGEND -> 0.92f
        }
        val shouldKick = bestRod.kickTimer <= 0f &&
            abs(bestRod.worldX - ball.x) < 0.22f &&
            abs(dy) < 0.16f &&
            Random.nextFloat() < kickChance

        return Triple(bestRod.rodIndex, slideDir, shouldKick)
    }
}
