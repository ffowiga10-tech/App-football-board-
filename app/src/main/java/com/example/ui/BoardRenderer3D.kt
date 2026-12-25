package com.example.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.AimState
import com.example.data.Ball
import com.example.data.BoardDimensions
import com.example.data.BoardMode
import com.example.data.BoardPalette
import com.example.data.FoosballRod
import com.example.data.GraphicsQuality
import com.example.data.MatchSnapshot
import com.example.data.Particle
import com.example.data.Pawn
import com.example.data.Team
import com.example.data.Vec3
import com.example.engine.Camera3D
import com.example.engine.PhysicsEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class DrawableItem(
    val depth: Float,
    val draw: DrawScope.() -> Unit
)

/**
 * Full-bleed widescreen landscape 3D tabletop football renderer supporting BOTH:
 * 1) Classic Rod Foosball cabinet inspired by the user's attached photo (blond maple wood sides,
 *    bold glossy red rounded rails, matte black angled legs, recessed ball return, sliding bead
 *    scorekeepers, chrome rods with ribbed black handles, and 22 articulated 3D miniature figures).
 * 2) Tactical Flick Disc board with weighted ceramic discs & bank-shot aim arc.
 */
@Composable
fun BoardCanvas3D(
    snapshot: MatchSnapshot,
    palette: BoardPalette,
    tiltDeg: Float,
    yawDeg: Float,
    zoom: Float,
    pulsePhase: Float,
    localTeam: Team,
    canInteract: Boolean,
    showTurnHalo: Boolean,
    graphicsQuality: GraphicsQuality = GraphicsQuality.BALANCED,
    onCameraUpdated: (Camera3D) -> Unit,
    modifier: Modifier = Modifier
) {
    val renderScale = graphicsQuality.renderScale.coerceIn(0.6f, 1.0f)
    val shadowLevel = graphicsQuality.shadowLevel
    val reflections = graphicsQuality.reflectionsEnabled

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val fullW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val fullH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val canvasModifier = if (renderScale < 0.99f) {
            Modifier
                .requiredSize(maxWidth * renderScale, maxHeight * renderScale)
                .graphicsLayer {
                    scaleX = 1f / renderScale
                    scaleY = 1f / renderScale
                    compositingStrategy = CompositingStrategy.Offscreen
                }
        } else {
            Modifier.fillMaxSize()
        }

        Canvas(modifier = canvasModifier) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val shakeAmp = snapshot.cameraShake * 10f
            val shakeX = sin(pulsePhase * 43f) * shakeAmp
            val shakeY = cos(pulsePhase * 37f) * shakeAmp * 0.7f

            val trackX = snapshot.ball.x * 0.08f
            val trackY = snapshot.ball.y * 0.05f

            val cam = Camera3D(
                viewportW = w,
                viewportH = h,
                tiltDeg = tiltDeg,
                yawDeg = yawDeg,
                zoom = zoom,
                targetX = trackX,
                targetY = trackY,
                shakeX = shakeX * renderScale,
                shakeY = shakeY * renderScale
            )
            // Always report full-viewport Camera3D so touch raycasting stays 100% accurate at any render scale
            val hitCam = if (renderScale < 0.99f) {
                Camera3D(
                    viewportW = fullW,
                    viewportH = fullH,
                    tiltDeg = tiltDeg,
                    yawDeg = yawDeg,
                    zoom = zoom,
                    targetX = trackX,
                    targetY = trackY,
                    shakeX = shakeX,
                    shakeY = shakeY
                )
            } else cam
            onCameraUpdated(hitCam)

            // 1. Floor shadow & ambient lighting under table legs
            drawTableShadowAndGlow(cam, palette, shadowLevel, reflections)

            // 2. Matte black angled A-frame table legs
            if (palette.showLegs) {
                drawTableLegs3D(cam, palette, reflections)
            }

            // 3. Blond maple / wood cabinet walls & recessed black ball-return pocket
            drawCabinetBase(cam, palette, reflections)

            // 4. Emerald mowed turf pitch & crisp white markings
            drawPitchSurface(cam, palette, reflections)

            // 5. Inner lining & rounded top rail caps + sliding bead scorekeepers
            drawCabinetRailsAndScoreBeads(cam, palette, snapshot.homeScore, snapshot.awayScore, reflections)

            // 6. Ball trail & Flick Disc aim overlay on pitch plane
            drawBallTrail(cam, snapshot.ball, palette, graphicsQuality.maxTrailPoints)
            if (snapshot.boardMode == BoardMode.FLICK) {
                val aim = snapshot.aimState
                if (aim != null && canInteract) {
                    snapshot.pawns.firstOrNull { it.id == aim.pawnId }?.let { aimPawn ->
                        drawAimOverlay3D(cam, aimPawn, aim, palette)
                    }
                } else if (snapshot.selectedFlickPawnId != null && canInteract) {
                    snapshot.pawns.firstOrNull { it.id == snapshot.selectedFlickPawnId }?.let { selPawn ->
                        val power = if (snapshot.isChargingFlick) snapshot.flickChargePower.coerceAtLeast(0.14f) else 0.35f
                        drawAimOverlay3D(
                            cam,
                            selPawn,
                            AimState(selPawn.id, cos(snapshot.flickAimAngleRad), sin(snapshot.flickAimAngleRad), power),
                            palette
                        )
                    }
                }
            }

            // 7. Depth-sorted 3D gameplay objects
            val drawables = ArrayList<DrawableItem>(40)

            drawables.add(
                DrawableItem(cam.project(-BoardDimensions.PITCH_HALF_L - BoardDimensions.GOAL_DEPTH * 0.45f, 0f, 0.1f).depth) {
                    drawGoalCage3D(cam, isAway = false, palette = palette, netRipple = snapshot.netRippleHome, pulsePhase = pulsePhase)
                }
            )
            drawables.add(
                DrawableItem(cam.project(BoardDimensions.PITCH_HALF_L + BoardDimensions.GOAL_DEPTH * 0.45f, 0f, 0.1f).depth) {
                    drawGoalCage3D(cam, isAway = true, palette = palette, netRipple = snapshot.netRippleAway, pulsePhase = pulsePhase)
                }
            )

            if (snapshot.boardMode == BoardMode.FOOSBALL) {
                val allRods = snapshot.homeRods + snapshot.awayRods
                for (rod in allRods) {
                    val isActiveRod = canInteract && (
                        (localTeam == Team.HOME && rod.team == Team.HOME && rod.rodIndex == snapshot.activeRodHome) ||
                            (localTeam == Team.AWAY && rod.team == Team.AWAY && rod.rodIndex == snapshot.activeRodAway)
                        )
                    val rodCenter = cam.project(rod.worldX, 0f, BoardDimensions.ROD_HEIGHT_Z)
                    drawables.add(
                        DrawableItem(rodCenter.depth + 0.04f) {
                            drawChromeRodAndHandle(cam, rod, palette, isActiveRod, pulsePhase, shadowLevel, reflections)
                        }
                    )
                    for (baseY in rod.figureBaseYs) {
                        val fy = baseY + rod.offsetY
                        val fProj = cam.project(rod.worldX, fy, BoardDimensions.ROD_HEIGHT_Z * 0.7f)
                        drawables.add(
                            DrawableItem(fProj.depth) {
                                drawFoosballFigure3D(cam, rod, fy, palette, isActiveRod, pulsePhase, shadowLevel, reflections)
                            }
                        )
                    }
                }
            } else {
                for (pawn in snapshot.pawns) {
                    val isSelected = snapshot.aimState?.pawnId == pawn.id || snapshot.selectedFlickPawnId == pawn.id
                    val isActiveTurn = showTurnHalo && pawn.team == snapshot.activeTeam
                    drawables.add(
                        DrawableItem(cam.project(pawn.x, pawn.y, pawn.height * 0.5f).depth) {
                            drawPawn3D(cam, pawn, palette, isSelected, isActiveTurn, pulsePhase, shadowLevel, reflections)
                        }
                    )
                }
            }

            // 3D Soccer ball
            val b = snapshot.ball
            drawables.add(
                DrawableItem(cam.project(b.x, b.y, b.z + b.radius).depth) {
                    drawBall3D(cam, b, shadowLevel, reflections)
                }
            )

            // Confetti & sparks scaled by graphics quality tier
            val maxParticles = (snapshot.particles.size * graphicsQuality.particleScale).toInt().coerceAtLeast(if (snapshot.particles.isEmpty()) 0 else 4)
            val particlesToDraw = if (maxParticles < snapshot.particles.size) snapshot.particles.take(maxParticles) else snapshot.particles
            for (pt in particlesToDraw) {
                drawables.add(
                    DrawableItem(cam.project(pt.x, pt.y, pt.z).depth) {
                        drawParticle3D(cam, pt)
                    }
                )
            }

            drawables.sortByDescending { it.depth }
            for (item in drawables) item.draw(this)

            if (reflections) {
                drawLightingPolish(w, h, shadowLevel)
            }
        }
    }
}

private fun DrawScope.drawTableShadowAndGlow(
    cam: Camera3D,
    palette: BoardPalette,
    shadowLevel: Int,
    reflections: Boolean
) {
    val hl = BoardDimensions.PITCH_HALF_L + BoardDimensions.CABINET_RIM + 0.16f
    val hw = BoardDimensions.PITCH_HALF_W + BoardDimensions.CABINET_RIM + 0.16f
    val z = -BoardDimensions.CABINET_HEIGHT - 0.52f
    if (shadowLevel >= 2) {
        val shOuter = quadPath(cam, Vec3(-hl - 0.12f, -hw - 0.12f, z), Vec3(hl + 0.12f, -hw - 0.12f, z), Vec3(hl + 0.12f, hw + 0.12f, z), Vec3(-hl - 0.12f, hw + 0.12f, z))
        drawPath(shOuter, color = Color.Black.copy(alpha = 0.24f))
    }
    val sh = quadPath(cam, Vec3(-hl, -hw, z), Vec3(hl, -hw, z), Vec3(hl, hw, z), Vec3(-hl, hw, z))
    drawPath(sh, color = Color.Black.copy(alpha = if (shadowLevel == 0) 0.28f else 0.44f))

    if (reflections) {
        val c = cam.project(0f, 0f, -0.05f)
        val r = size.minDimension * if (shadowLevel >= 2) 1.0f else 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.turfLight.copy(alpha = if (shadowLevel >= 2) 0.20f else 0.13f), Color.Transparent),
                center = Offset(c.x, c.y),
                radius = r
            ),
            center = Offset(c.x, c.y),
            radius = r
        )
    }
}

private fun DrawScope.drawTableLegs3D(cam: Camera3D, palette: BoardPalette, reflections: Boolean) {
    val legX = BoardDimensions.PITCH_HALF_L - 0.18f
    val legY = BoardDimensions.PITCH_HALF_W + BoardDimensions.CABINET_RIM - 0.02f
    val zTop = -BoardDimensions.CABINET_HEIGHT + 0.14f
    val zBot = -BoardDimensions.CABINET_HEIGHT - 0.48f
    val topW = 0.16f
    val botW = 0.12f

    val legConfigs = listOf(
        Pair(-legX, -legY),
        Pair(legX, -legY),
        Pair(-legX, legY),
        Pair(legX, legY)
    )
    for ((lx, ly) in legConfigs) {
        val splayX = if (lx < 0) -0.14f else 0.14f
        val path = quadPath(
            cam,
            Vec3(lx - topW * 0.5f, ly, zTop),
            Vec3(lx + topW * 0.5f, ly, zTop),
            Vec3(lx + splayX + botW * 0.5f, ly, zBot),
            Vec3(lx + splayX - botW * 0.5f, ly, zBot)
        )
        drawPath(path, color = palette.legColor)
        if (reflections) {
            drawPath(path, color = Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.5f))
            drawWorldFilledCircle(cam, lx - 0.04f, ly - 0.01f, zTop - 0.06f, 0.018f, Color(0xFFBFC5CE))
            drawWorldFilledCircle(cam, lx + 0.04f, ly - 0.01f, zTop - 0.06f, 0.018f, Color(0xFFBFC5CE))
        }
    }
}

private fun DrawScope.drawCabinetBase(cam: Camera3D, palette: BoardPalette, reflections: Boolean) {
    val hl = BoardDimensions.PITCH_HALF_L + BoardDimensions.CABINET_RIM + 0.08f
    val hw = BoardDimensions.PITCH_HALF_W + BoardDimensions.CABINET_RIM
    val zTop = BoardDimensions.INNER_WALL_HEIGHT
    val zBot = -BoardDimensions.CABINET_HEIGHT

    val faces = listOf(
        Triple(Vec3(-hl, -hw, zBot), Vec3(hl, -hw, zBot), Pair(Vec3(hl, -hw, zTop), Vec3(-hl, -hw, zTop))) to (palette.frameSideFront to true),
        Triple(Vec3(hl, hw, zBot), Vec3(-hl, hw, zBot), Pair(Vec3(-hl, hw, zTop), Vec3(hl, hw, zTop))) to (palette.frameSideLeft to false),
        Triple(Vec3(-hl, hw, zBot), Vec3(-hl, -hw, zBot), Pair(Vec3(-hl, -hw, zTop), Vec3(-hl, hw, zTop))) to (palette.frameSideLeft to false),
        Triple(Vec3(hl, -hw, zBot), Vec3(hl, hw, zBot), Pair(Vec3(hl, hw, zTop), Vec3(hl, -hw, zTop))) to (palette.frameSideRight to false)
    ).sortedByDescending { (pts, _) ->
        cam.project(
            (pts.first.x + pts.second.x + pts.third.first.x + pts.third.second.x) * 0.25f,
            (pts.first.y + pts.second.y + pts.third.first.y + pts.third.second.y) * 0.25f,
            (zTop + zBot) * 0.5f
        ).depth
    }

    for ((pts, style) in faces) {
        val (color, isFront) = style
        val path = quadPath(cam, pts.first, pts.second, pts.third.first, pts.third.second)
        drawPath(path, color = color)
        drawPath(path, color = Color.Black.copy(alpha = 0.22f), style = Stroke(width = 1.4f))

        // Signature recessed black ball-return pocket slot on front maple wood panel (from photo!)
        if (isFront) {
            val slotW = 0.24f
            val slotZ0 = zBot + 0.06f
            val slotZ1 = zBot + 0.20f
            val slot = quadPath(
                cam,
                Vec3(-slotW, -hw - 0.004f, slotZ0),
                Vec3(slotW, -hw - 0.004f, slotZ0),
                Vec3(slotW, -hw - 0.004f, slotZ1),
                Vec3(-slotW, -hw - 0.004f, slotZ1)
            )
            drawPath(slot, color = Color(0xFF1A1D22))
            if (reflections) {
                drawPath(slot, color = Color(0xFF474E59), style = Stroke(width = 2.0f))
            }
        }
    }
}

private fun DrawScope.drawPitchSurface(cam: Camera3D, palette: BoardPalette, reflections: Boolean) {
    val hl = BoardDimensions.PITCH_HALF_L
    val hw = BoardDimensions.PITCH_HALF_W
    val gd = BoardDimensions.GOAL_DEPTH
    val gw = BoardDimensions.GOAL_HALF_W

    val apron = quadPath(cam, Vec3(-hl - gd * 0.85f, -hw - 0.01f, -0.002f), Vec3(hl + gd * 0.85f, -hw - 0.01f, -0.002f), Vec3(hl + gd * 0.85f, hw + 0.01f, -0.002f), Vec3(-hl - gd * 0.85f, hw + 0.01f, -0.002f))
    drawPath(apron, color = palette.turfApron)

    // 10 crisp mowed stripes running vertically across landscape pitch width
    val stripes = 10
    val sw = (hl * 2f) / stripes
    for (i in 0 until stripes) {
        val x0 = -hl + i * sw
        val color = if (i % 2 == 0) palette.turfLight else palette.turfDark
        drawPath(quadPath(cam, Vec3(x0, -hw, 0f), Vec3(x0 + sw, -hw, 0f), Vec3(x0 + sw, hw, 0f), Vec3(x0, hw, 0f)), color = color)
    }

    // Floodlight pool sheen (enabled on Balanced & Quality)
    val cProj = cam.project(0f, 0f, 0f)
    if (reflections) {
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent), Offset(cProj.x, cProj.y), size.minDimension * 0.72f),
            radius = size.minDimension * 0.72f,
            center = Offset(cProj.x, cProj.y)
        )
    }

    val chalk = palette.chalkLine.copy(alpha = 0.90f)
    val lw = (cProj.scale * 0.012f).coerceIn(1.5f, 3.2f)

    // Outer boundary & goal box turf
    drawWorldLine(cam, Vec3(-hl, -hw, 0f), Vec3(hl, -hw, 0f), chalk, lw)
    drawWorldLine(cam, Vec3(-hl, hw, 0f), Vec3(hl, hw, 0f), chalk, lw)
    drawWorldLine(cam, Vec3(-hl, -hw, 0f), Vec3(-hl, hw, 0f), chalk, lw)
    drawWorldLine(cam, Vec3(hl, -hw, 0f), Vec3(hl, hw, 0f), chalk, lw)

    drawPath(quadPath(cam, Vec3(-hl - gd, -gw, 0f), Vec3(-hl, -gw, 0f), Vec3(-hl, gw, 0f), Vec3(-hl - gd, gw, 0f)), color = palette.turfDark)
    drawPath(quadPath(cam, Vec3(hl, -gw, 0f), Vec3(hl + gd, -gw, 0f), Vec3(hl + gd, gw, 0f), Vec3(hl, gw, 0f)), color = palette.turfDark)

    // Halfway line & center circle
    drawWorldLine(cam, Vec3(0f, -hw, 0f), Vec3(0f, hw, 0f), chalk, lw)
    drawWorldCircle(cam, 0f, 0f, 0f, 0.28f, chalk, lw, 40)
    drawWorldFilledCircle(cam, 0f, 0f, 0f, 0.03f, chalk)

    // Penalty & 6-yard boxes left & right
    val penD = 0.44f; val penW = 0.56f
    val sixD = 0.17f; val sixW = 0.34f
    for (sign in listOf(-1f, 1f)) {
        val base = sign * hl
        val penX = base - sign * penD
        val sixX = base - sign * sixD
        drawWorldLine(cam, Vec3(base, -penW, 0f), Vec3(penX, -penW, 0f), chalk, lw)
        drawWorldLine(cam, Vec3(base, penW, 0f), Vec3(penX, penW, 0f), chalk, lw)
        drawWorldLine(cam, Vec3(penX, -penW, 0f), Vec3(penX, penW, 0f), chalk, lw)

        drawWorldLine(cam, Vec3(base, -sixW, 0f), Vec3(sixX, -sixW, 0f), chalk, lw)
        drawWorldLine(cam, Vec3(base, sixW, 0f), Vec3(sixX, sixW, 0f), chalk, lw)
        drawWorldLine(cam, Vec3(sixX, -sixW, 0f), Vec3(sixX, sixW, 0f), chalk, lw)
        drawWorldFilledCircle(cam, base - sign * 0.30f, 0f, 0f, 0.022f, chalk)
    }

    // Team accent goal lines
    drawWorldLine(cam, Vec3(-hl, -gw, 0.002f), Vec3(-hl, gw, 0.002f), palette.homeLight.copy(alpha = 0.65f), lw * 1.4f)
    drawWorldLine(cam, Vec3(hl, -gw, 0.002f), Vec3(hl, gw, 0.002f), palette.awayLight.copy(alpha = 0.65f), lw * 1.4f)
}

private fun DrawScope.drawCabinetRailsAndScoreBeads(
    cam: Camera3D,
    palette: BoardPalette,
    homeScore: Int,
    awayScore: Int,
    reflections: Boolean
) {
    val hl = BoardDimensions.PITCH_HALF_L
    val hw = BoardDimensions.PITCH_HALF_W
    val rim = BoardDimensions.CABINET_RIM
    val ohl = hl + rim + 0.08f
    val ohw = hw + rim
    val z = BoardDimensions.INNER_WALL_HEIGHT
    val gw = BoardDimensions.GOAL_HALF_W

    // Inner vertical wooden linings
    drawPath(quadPath(cam, Vec3(-hl, -hw, 0f), Vec3(hl, -hw, 0f), Vec3(hl, -hw, z), Vec3(-hl, -hw, z)), color = palette.frameInnerWall)
    drawPath(quadPath(cam, Vec3(-hl, hw, 0f), Vec3(hl, hw, 0f), Vec3(hl, hw, z), Vec3(-hl, hw, z)), color = palette.frameInnerWall.copy(alpha = 0.92f))
    for (sign in listOf(-1f, 1f)) {
        val x = sign * hl
        drawPath(quadPath(cam, Vec3(x, -hw, 0f), Vec3(x, -gw, 0f), Vec3(x, -gw, z), Vec3(x, -hw, z)), color = palette.frameSideLeft)
        drawPath(quadPath(cam, Vec3(x, gw, 0f), Vec3(x, hw, 0f), Vec3(x, hw, z), Vec3(x, gw, z)), color = palette.frameSideLeft)
    }

    // Bold glossy red rounded top rails (left, right, front, back!)
    val topRails = listOf(
        quadPath(cam, Vec3(-ohl, -ohw, z), Vec3(ohl, -ohw, z), Vec3(ohl, -hw, z), Vec3(-ohl, -hw, z)),
        quadPath(cam, Vec3(-ohl, hw, z), Vec3(ohl, hw, z), Vec3(ohl, ohw, z), Vec3(-ohl, ohw, z)),
        quadPath(cam, Vec3(-ohl, -ohw, z), Vec3(-hl - 0.14f, -ohw, z), Vec3(-hl - 0.14f, ohw, z), Vec3(-ohl, ohw, z)),
        quadPath(cam, Vec3(hl + 0.14f, -ohw, z), Vec3(ohl, -ohw, z), Vec3(ohl, ohw, z), Vec3(hl + 0.14f, ohw, z))
    )
    for (rail in topRails) {
        drawPath(rail, color = palette.frameTop)
        if (reflections) {
            drawPath(rail, color = palette.frameTopHighlight.copy(alpha = 0.56f), style = Stroke(width = 2.2f))
        }
    }

    drawScoreBeadRack(cam, x = -hl - 0.12f, score = homeScore, beadColor = palette.homePrimary, z = z + 0.045f, reflections = reflections)
    drawScoreBeadRack(cam, x = hl + 0.12f, score = awayScore, beadColor = palette.awayPrimary, z = z + 0.045f, reflections = reflections)
}

private fun DrawScope.drawScoreBeadRack(
    cam: Camera3D,
    x: Float,
    score: Int,
    beadColor: Color,
    z: Float,
    reflections: Boolean
) {
    val y0 = -0.36f
    val y1 = 0.36f
    drawWorldLine(cam, Vec3(x, y0, z), Vec3(x, y1, z), Color(0xFFD0D6DE), 3.2f)
    val maxBeads = 5
    for (i in 0 until maxBeads) {
        val scored = i < score.coerceAtMost(maxBeads)
        val t = if (scored) i * 0.085f else (0.72f - (maxBeads - 1 - i) * 0.085f)
        val by = y0 + t
        drawWorldFilledCircle(cam, x, by, z + 0.008f, 0.036f, if (scored) beadColor else Color(0xFF282D34))
        if (reflections) {
            drawWorldFilledCircle(cam, x, by, z + 0.015f, 0.014f, Color.White.copy(alpha = 0.45f))
        }
    }
}

private fun DrawScope.drawChromeRodAndHandle(
    cam: Camera3D,
    rod: FoosballRod,
    palette: BoardPalette,
    isActive: Boolean,
    pulsePhase: Float,
    shadowLevel: Int,
    reflections: Boolean
) {
    val hw = BoardDimensions.PITCH_HALF_W + BoardDimensions.CABINET_RIM + 0.04f
    val z = BoardDimensions.ROD_HEIGHT_Z
    val x = rod.worldX

    // Handles protrude on Home (bottom/front -Y) and Away (top/back +Y) sides cleanly like real tables!
    val homeHandleEnd = if (rod.team == Team.HOME) -hw - 0.30f else -hw - 0.06f
    val awayHandleEnd = if (rod.team == Team.AWAY) hw + 0.30f else hw + 0.06f

    val pA = cam.projectOffset(x, homeHandleEnd, z)
    val pB = cam.projectOffset(x, awayHandleEnd, z)
    val scale = cam.project(x, 0f, z).scale
    val rodW = (scale * BoardDimensions.ROD_RADIUS * 2.0f).coerceIn(3f, 8f)

    // Shadow line on turf directly under steel rod
    if (shadowLevel >= 1) {
        drawWorldLine(
            cam,
            Vec3(x + 0.03f, -BoardDimensions.PITCH_HALF_W, 0.003f),
            Vec3(x + 0.03f, BoardDimensions.PITCH_HALF_W, 0.003f),
            Color.Black.copy(alpha = if (shadowLevel >= 2) 0.26f else 0.18f),
            rodW * if (shadowLevel >= 2) 0.95f else 0.7f
        )
    }

    // Brushed chrome steel shaft
    drawLine(Color(0xFF3E454F), pA, pB, strokeWidth = rodW + 2f, cap = StrokeCap.Round)
    drawLine(Color(0xFFCBD2DB), pA, pB, strokeWidth = rodW, cap = StrokeCap.Round)
    if (reflections) {
        drawLine(Color.White.copy(alpha = 0.92f), pA, pB, strokeWidth = rodW * 0.32f, cap = StrokeCap.Round)
    }

    // Chrome wall bearing bushings on top of rails
    val bearingR = 0.036f
    drawWorldFilledCircle(cam, x, -BoardDimensions.PITCH_HALF_W - BoardDimensions.CABINET_RIM * 0.5f, z, bearingR, Color(0xFFB5BDC7))
    drawWorldFilledCircle(cam, x, BoardDimensions.PITCH_HALF_W + BoardDimensions.CABINET_RIM * 0.5f, z, bearingR, Color(0xFFB5BDC7))

    // Ribbed black rubber grip handle on owner's side
    val gripStart = if (rod.team == Team.HOME) -hw - 0.02f else hw + 0.02f
    val gripEnd = if (rod.team == Team.HOME) -hw - 0.31f else hw + 0.31f
    val gA = cam.projectOffset(x, gripStart, z)
    val gB = cam.projectOffset(x, gripEnd, z)
    drawLine(if (isActive) palette.accentGold else Color(0xFF15181C), gA, gB, strokeWidth = rodW * 2.55f, cap = StrokeCap.Round)
    drawLine(Color(0xFF282D34), gA, gB, strokeWidth = rodW * 2.0f, cap = StrokeCap.Round)

    if (isActive) {
        val alpha = 0.38f + 0.24f * sin(pulsePhase * 6f)
        drawWorldLine(cam, Vec3(x, -BoardDimensions.PITCH_HALF_W, 0.008f), Vec3(x, BoardDimensions.PITCH_HALF_W, 0.008f), palette.accentGold.copy(alpha = alpha), rodW * 1.8f)
    }
}

private fun DrawScope.drawFoosballFigure3D(
    cam: Camera3D,
    rod: FoosballRod,
    fy: Float,
    palette: BoardPalette,
    isActiveRod: Boolean,
    pulsePhase: Float,
    shadowLevel: Int,
    reflections: Boolean
) {
    val primary = if (rod.team == Team.HOME) palette.homePrimary else palette.awayPrimary
    val light = if (rod.team == Team.HOME) palette.homeLight else palette.awayLight
    val dark = if (rod.team == Team.HOME) palette.homeDark else palette.awayDark
    val attackDir = if (rod.team == Team.HOME) 1f else -1f

    val rx = rod.worldX
    val zRod = BoardDimensions.ROD_HEIGHT_Z
    val swing = sin(rod.kickAngleRad) * attackDir

    // Grounded contact shadow (soft multi-layer on Quality, crisp on Balanced, light on Performance)
    val sh = cam.project(rx + swing * 0.05f + 0.025f, fy - 0.02f, 0.002f)
    if (shadowLevel >= 2) {
        drawOval(
            color = Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(sh.x - sh.scale * 0.068f, sh.y - sh.scale * 0.046f),
            size = Size(sh.scale * 0.136f, sh.scale * 0.092f)
        )
    }
    if (shadowLevel >= 1) {
        drawOval(
            color = Color.Black.copy(alpha = 0.40f),
            topLeft = Offset(sh.x - sh.scale * 0.05f, sh.y - sh.scale * 0.032f),
            size = Size(sh.scale * 0.10f, sh.scale * 0.064f)
        )
    } else {
        drawOval(
            color = Color.Black.copy(alpha = 0.25f),
            topLeft = Offset(sh.x - sh.scale * 0.04f, sh.y - sh.scale * 0.025f),
            size = Size(sh.scale * 0.08f, sh.scale * 0.05f)
        )
    }

    if (isActiveRod) {
        val pulse = 1f + sin(pulsePhase * 6f) * 0.10f
        drawWorldCircle(cam, rx, fy, 0.005f, 0.095f * pulse, palette.accentGold.copy(alpha = 0.65f), 2.5f, 20)
    }

    // Swinging kick foot / leg (from rod height down to pitch plane!)
    val footX = rx + swing * 0.105f
    val footZ = (0.022f + abs(swing) * 0.045f).coerceAtLeast(0.02f)
    val hipP = cam.projectOffset(rx, fy, zRod - 0.02f)
    val footP = cam.projectOffset(footX, fy, footZ)
    val scale = cam.project(rx, fy, zRod).scale
    val legW = (scale * 0.058f).coerceIn(4f, 15f)

    // White shorts + skin/sock leg + black shoe tip
    drawLine(Color.Black.copy(alpha = 0.45f), hipP, footP, strokeWidth = legW + 2f, cap = StrokeCap.Round)
    drawLine(Color(0xFFF3F3EE), hipP, footP, strokeWidth = legW, cap = StrokeCap.Round)
    drawWorldFilledCircle(cam, footX + attackDir * 0.015f, fy, footZ, 0.036f, Color(0xFF1F2329))

    // Broad jersey torso centered on steel rod
    val torsoBot = cam.projectOffset(rx, fy, zRod - 0.025f)
    val torsoTop = cam.projectOffset(rx - swing * 0.025f, fy, zRod + 0.075f)
    drawLine(dark, torsoBot, torsoTop, strokeWidth = legW * 1.38f, cap = StrokeCap.Round)
    drawLine(primary, torsoBot, torsoTop, strokeWidth = legW * 1.22f, cap = StrokeCap.Round)
    if (reflections) {
        drawLine(light, torsoBot, torsoTop, strokeWidth = legW * 0.42f, cap = StrokeCap.Round)
    }

    // Rounded miniature head + hair cap
    val headPos = cam.project(rx - swing * 0.045f, fy, zRod + 0.125f)
    val headR = (headPos.scale * 0.042f).coerceIn(3.5f, 11f)
    drawCircle(Color(0xFFF0C69F), radius = headR, center = Offset(headPos.x, headPos.y))
    drawCircle(Color(0xFF2B201A), radius = headR * 0.72f, center = Offset(headPos.x, headPos.y - headR * 0.34f))
    drawCircle(Color.Black.copy(alpha = 0.35f), radius = headR, center = Offset(headPos.x, headPos.y), style = Stroke(width = 1.1f))
}

private fun DrawScope.drawGoalCage3D(
    cam: Camera3D,
    isAway: Boolean,
    palette: BoardPalette,
    netRipple: Float,
    pulsePhase: Float
) {
    val sign = if (isAway) 1f else -1f
    val xLine = sign * BoardDimensions.PITCH_HALF_L
    val xBack = sign * (BoardDimensions.PITCH_HALF_L + BoardDimensions.GOAL_DEPTH)
    val gw = BoardDimensions.GOAL_HALF_W
    val gh = BoardDimensions.GOAL_HEIGHT
    val netColor = palette.netColor.copy(alpha = 0.50f)
    val scale = cam.project(xLine, 0f, gh * 0.5f).scale
    val postW = (scale * BoardDimensions.POST_RADIUS * 1.9f).coerceIn(3.5f, 10f)
    val netLineW = (scale * 0.006f).coerceIn(0.9f, 2f)

    fun rip(u: Float): Float = if (netRipple <= 0.01f) 0f else sign * netRipple * 0.07f * sin(u * PI.toFloat()) * (0.5f + 0.5f * sin(pulsePhase * 28f + u * 6f))

    val netTint = if (netRipple > 0.05f) palette.accentGold.copy(alpha = 0.22f * netRipple) else Color.White.copy(alpha = 0.06f)
    drawPath(quadPath(cam, Vec3(xBack, -gw, 0f), Vec3(xBack, gw, 0f), Vec3(xBack, gw, gh * 0.92f), Vec3(xBack, -gw, gh * 0.92f)), color = netTint)
    drawPath(quadPath(cam, Vec3(xLine, -gw, 0f), Vec3(xBack, -gw, 0f), Vec3(xBack, -gw, gh * 0.92f), Vec3(xLine, -gw, gh)), color = netTint)
    drawPath(quadPath(cam, Vec3(xLine, gw, 0f), Vec3(xBack, gw, 0f), Vec3(xBack, gw, gh * 0.92f), Vec3(xLine, gw, gh)), color = netTint)
    drawPath(quadPath(cam, Vec3(xLine, -gw, gh), Vec3(xLine, gw, gh), Vec3(xBack, gw, gh * 0.92f), Vec3(xBack, -gw, gh * 0.92f)), color = netTint)

    for (i in 0..8) {
        val u = i.toFloat() / 8f
        val y = -gw + u * gw * 2f
        drawWorldLine(cam, Vec3(xBack + rip(u), y, 0f), Vec3(xBack + rip(u), y, gh * 0.92f), netColor, netLineW)
    }
    for (j in 0..4) {
        val z = (j.toFloat() / 4f) * gh * 0.92f
        drawWorldLine(cam, Vec3(xBack, -gw, z), Vec3(xBack, gw, z), netColor, netLineW)
        drawWorldLine(cam, Vec3(xLine, -gw, z), Vec3(xBack, -gw, z), netColor, netLineW)
        drawWorldLine(cam, Vec3(xLine, gw, z), Vec3(xBack, gw, z), netColor, netLineW)
    }

    val p1b = cam.projectOffset(xLine, -gw, 0f); val p1t = cam.projectOffset(xLine, -gw, gh)
    val p2b = cam.projectOffset(xLine, gw, 0f); val p2t = cam.projectOffset(xLine, gw, gh)
    drawLine(Color.Black.copy(alpha = 0.4f), p1b, p1t, strokeWidth = postW + 2f, cap = StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.4f), p2b, p2t, strokeWidth = postW + 2f, cap = StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.4f), p1t, p2t, strokeWidth = postW + 2f, cap = StrokeCap.Round)
    drawLine(palette.postColor, p1b, p1t, strokeWidth = postW, cap = StrokeCap.Round)
    drawLine(palette.postColor, p2b, p2t, strokeWidth = postW, cap = StrokeCap.Round)
    drawLine(palette.postColor, p1t, p2t, strokeWidth = postW, cap = StrokeCap.Round)
}

private fun DrawScope.drawPawn3D(
    cam: Camera3D,
    pawn: Pawn,
    palette: BoardPalette,
    isSelected: Boolean,
    isActiveTurn: Boolean,
    pulsePhase: Float,
    shadowLevel: Int,
    reflections: Boolean
) {
    val primary = if (pawn.team == Team.HOME) palette.homePrimary else palette.awayPrimary
    val light = if (pawn.team == Team.HOME) palette.homeLight else palette.awayLight
    val dark = if (pawn.team == Team.HOME) palette.homeDark else palette.awayDark
    val lift = if (isSelected) 0.018f else 0f
    val r = pawn.radius; val h = pawn.height

    val sh = cam.project(pawn.x + 0.03f, pawn.y - 0.025f, 0f)
    val (srx, sry) = cam.ellipseRatioAt(pawn.x + 0.03f, pawn.y - 0.025f, 0f, r * 1.12f)
    if (shadowLevel >= 2) {
        drawOval(Color.Black.copy(alpha = 0.20f), Offset(sh.x - srx * 1.25f, sh.y - sry * 1.25f), Size(srx * 2.5f, sry * 2.5f))
    }
    drawOval(Color.Black.copy(alpha = if (shadowLevel == 0) 0.28f else 0.45f), Offset(sh.x - srx, sh.y - sry), Size(srx * 2f, sry * 2f))

    if (isActiveTurn || isSelected) {
        val pulse = 1.0f + sin(pulsePhase * 4.5f) * 0.08f
        drawWorldCircle(cam, pawn.x, pawn.y, 0.004f, r * (if (isSelected) 1.38f else 1.24f * pulse), palette.accentGold, if (isSelected) 4f else 2.5f, 24)
    }

    for (s in 0..5) {
        val t = s / 5f
        val taper = listOf(1.03f, 1.0f, 0.96f, 0.92f, 0.87f, 0.82f)[s]
        val c = when (s) { 0 -> Color(0xFF1A1D1F); 1 -> palette.cornerBrass; 2 -> dark; 3, 4 -> primary; else -> light }
        drawWorldFilledCircle(cam, pawn.x, pawn.y, lift + t * h, r * taper, c)
    }
    val topProj = cam.project(pawn.x, pawn.y, lift + h)
    val (trx, try_) = cam.ellipseRatioAt(pawn.x, pawn.y, lift + h, r * 0.78f)
    if (reflections) {
        drawOval(
            brush = Brush.radialGradient(listOf(if (pawn.hitFlash > 0.1f) Color.White else light, primary, dark), Offset(topProj.x - trx * 0.3f, topProj.y - try_ * 0.3f), trx * 1.45f),
            topLeft = Offset(topProj.x - trx, topProj.y - try_), size = Size(trx * 2f, try_ * 2f)
        )
    } else {
        drawOval(
            color = if (pawn.hitFlash > 0.1f) Color.White else primary,
            topLeft = Offset(topProj.x - trx, topProj.y - try_), size = Size(trx * 2f, try_ * 2f)
        )
    }
    drawWorldCircle(cam, pawn.x, pawn.y, lift + h + 0.002f, r * 0.64f, if (pawn.isGoalkeeper) palette.accentGold else Color.White.copy(alpha = 0.85f), 2f, 22)
    val ts = (topProj.scale * r * 0.96f).coerceIn(10f, 30f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = ts; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD) }
    drawContext.canvas.nativeCanvas.drawText(pawn.number.toString(), topProj.x, topProj.y + ts * 0.35f, paint)
}

private fun DrawScope.drawBall3D(cam: Camera3D, ball: Ball, shadowLevel: Int, reflections: Boolean) {
    val r = ball.radius
    val hf = (ball.z / 0.45f).coerceIn(0f, 1.2f)
    val shProj = cam.project(ball.x + 0.025f + ball.z * 0.16f, ball.y - 0.022f - ball.z * 0.12f, 0.002f)
    val (srx, sry) = cam.ellipseRatioAt(ball.x, ball.y, 0.002f, r * (1f + hf * 0.4f))
    if (shadowLevel >= 2) {
        drawOval(Color.Black.copy(alpha = 0.20f), Offset(shProj.x - srx * 1.35f, shProj.y - sry * 1.35f), Size(srx * 2.7f, sry * 2.7f))
    }
    drawOval(Color.Black.copy(alpha = (0.50f - hf * 0.25f).coerceIn(0.14f, 0.50f)), Offset(shProj.x - srx, shProj.y - sry), Size(srx * 2f, sry * 2f))

    val c = cam.project(ball.x, ball.y, ball.z + r)
    val sr = (c.scale * r).coerceAtLeast(5f)
    if (reflections) {
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, Color(0xFFF3F0E6), Color(0xFFBDB9AD), Color(0xFF5A5851)), Offset(c.x - sr * 0.32f, c.y - sr * 0.34f), sr * 1.4f),
            radius = sr, center = Offset(c.x, c.y)
        )
    } else {
        drawCircle(color = Color(0xFFF2EFE5), radius = sr, center = Offset(c.x, c.y))
    }
    val patches = listOf(Vec3(0f, 0f, 1f), Vec3(0f, 0f, -1f), Vec3(0.894f, 0f, 0.447f), Vec3(0.276f, 0.851f, 0.447f), Vec3(-0.724f, 0.526f, 0.447f), Vec3(-0.724f, -0.526f, 0.447f), Vec3(0.276f, -0.851f, 0.447f))
    val cxr = cos(ball.rotX); val sxr = sin(ball.rotX); val cyr = cos(ball.rotY); val syr = sin(ball.rotY)
    for (d in patches) {
        val y1 = d.y * cxr - d.z * sxr; val z1 = d.y * sxr + d.z * cxr
        val x2 = d.x * cyr + z1 * syr; val z2 = -d.x * syr + z1 * cyr
        val facing = z2 * 0.72f - y1 * 0.68f
        if (facing > 0.12f) {
            val px = c.x + x2 * sr * 0.74f; val py = c.y - (z2 * 0.68f + y1 * 0.58f) * sr * 0.74f
            if (kotlin.math.hypot(px - c.x, py - c.y) < sr * 0.86f) {
                drawCircle(Color(0xFF1E2226).copy(alpha = 0.85f), radius = sr * 0.25f * (0.5f + 0.5f * facing), center = Offset(px, py))
            }
        }
    }
    drawCircle(Color.Black.copy(alpha = 0.26f), radius = sr, center = Offset(c.x, c.y), style = Stroke(width = 1.4f))
}

private fun DrawScope.drawBallTrail(cam: Camera3D, ball: Ball, palette: BoardPalette, maxPoints: Int) {
    val tr = if (ball.trail.size > maxPoints) ball.trail.takeLast(maxPoints) else ball.trail
    if (tr.size < 2) return
    for (i in 1 until tr.size) {
        val a = (i.toFloat() / tr.size) * 0.42f
        drawLine(palette.accentGold.copy(alpha = a), cam.projectOffset(tr[i - 1].x, tr[i - 1].y, tr[i - 1].z), cam.projectOffset(tr[i].x, tr[i].y, tr[i].z), strokeWidth = (i.toFloat() / tr.size) * 7f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawAimOverlay3D(cam: Camera3D, pawn: Pawn, aim: AimState, palette: BoardPalette) {
    val powerColor = Color(
        red = (0.98f * aim.power + 0.38f * (1f - aim.power)).coerceIn(0f, 1f),
        green = (0.45f * aim.power + 0.92f * (1f - aim.power)).coerceIn(0f, 1f),
        blue = (0.28f * aim.power + 0.65f * (1f - aim.power)).coerceIn(0f, 1f),
        alpha = 0.92f
    )
    PhysicsEngine.predictAimDots(pawn, aim.dirX, aim.dirY, aim.power).forEachIndexed { idx, pt ->
        val f = 1f - idx / 14f
        drawWorldFilledCircle(cam, pt.x, pt.y, 0.012f, 0.015f + f * 0.012f, powerColor.copy(alpha = 0.25f + f * 0.6f))
    }
    val tipX = pawn.x + aim.dirX * (0.20f + aim.power * 0.42f)
    val tipY = pawn.y + aim.dirY * (0.20f + aim.power * 0.42f)
    drawWorldLine(cam, Vec3(pawn.x, pawn.y, 0.02f), Vec3(tipX, tipY, 0.02f), powerColor, 6f)
}

private fun DrawScope.drawParticle3D(cam: Camera3D, pt: Particle) {
    val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
    val p = cam.project(pt.x, pt.y, pt.z)
    val r = (p.scale * pt.size).coerceAtLeast(2.2f)
    if (pt.isConfetti) {
        drawRect(pt.color.copy(alpha = alpha), Offset(p.x - r * 0.7f, p.y - r * 0.4f), Size(r * 1.4f, r * (0.4f + 0.6f * abs(cos(pt.spin)))))
    } else {
        drawCircle(pt.color.copy(alpha = alpha), radius = r, center = Offset(p.x, p.y))
    }
}

private fun DrawScope.drawLightingPolish(w: Float, h: Float, shadowLevel: Int) {
    val alpha = if (shadowLevel >= 2) 0.06f else 0.035f
    drawRect(brush = Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), Offset(w * 0.22f, h * 0.14f), w * 0.88f))
}

private fun quadPath(cam: Camera3D, a: Vec3, b: Vec3, c: Vec3, d: Vec3): Path {
    val pa = cam.projectOffset(a.x, a.y, a.z)
    val pb = cam.projectOffset(b.x, b.y, b.z)
    val pc = cam.projectOffset(c.x, c.y, c.z)
    val pd = cam.projectOffset(d.x, d.y, d.z)
    return Path().apply { moveTo(pa.x, pa.y); lineTo(pb.x, pb.y); lineTo(pc.x, pc.y); lineTo(pd.x, pd.y); close() }
}

private fun DrawScope.drawWorldLine(cam: Camera3D, a: Vec3, b: Vec3, color: Color, strokeWidth: Float) {
    drawLine(color, cam.projectOffset(a.x, a.y, a.z), cam.projectOffset(b.x, b.y, b.z), strokeWidth = strokeWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawWorldCircle(cam: Camera3D, cx: Float, cy: Float, cz: Float, radius: Float, color: Color, strokeWidth: Float, segments: Int) {
    val path = Path()
    for (i in 0..segments) {
        val a = (i.toFloat() / segments) * (2f * PI.toFloat())
        val p = cam.projectOffset(cx + cos(a) * radius, cy + sin(a) * radius, cz)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, color = color, style = Stroke(width = strokeWidth))
}

private fun DrawScope.drawWorldFilledCircle(cam: Camera3D, cx: Float, cy: Float, cz: Float, radius: Float, color: Color) {
    val path = Path()
    for (i in 0..20) {
        val a = (i.toFloat() / 20f) * (2f * PI.toFloat())
        val p = cam.projectOffset(cx + cos(a) * radius, cy + sin(a) * radius, cz)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    drawPath(path, color = color)
}
