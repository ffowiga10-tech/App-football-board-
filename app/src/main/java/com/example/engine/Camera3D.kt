package com.example.engine

import androidx.compose.ui.geometry.Offset
import com.example.data.Vec2
import com.example.data.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class ProjectedPoint(
    val x: Float,
    val y: Float,
    val depth: Float,
    val scale: Float
)

/**
 * Real perspective 3D camera tuned for widescreen landscape tabletop football POV.
 * X runs left-to-right (Home left -> Away right), Y runs front-to-back, Z is height.
 */
class Camera3D(
    val viewportW: Float,
    val viewportH: Float,
    tiltDeg: Float,
    yawDeg: Float,
    val zoom: Float = 1f,
    val targetX: Float = 0f,
    val targetY: Float = 0f,
    val shakeX: Float = 0f,
    val shakeY: Float = 0f
) {
    private val yawRad = yawDeg * (PI.toFloat() / 180f)
    private val tiltRad = tiltDeg.coerceIn(18f, 88f) * (PI.toFloat() / 180f)

    // Wide landscape focal fit keeping both chrome rod handles, red rails, and black legs framed
    private val baseDim = min(viewportW * 0.44f, viewportH * 0.86f)
    private val camDist = 4.65f / zoom.coerceIn(0.6f, 1.5f)
    private val focal = baseDim * 1.52f

    private val cosY = cos(yawRad)
    private val sinY = sin(yawRad)
    private val cosT = cos(tiltRad)
    private val sinT = sin(tiltRad)

    val camPosX = targetX + camDist * sinY * cosT
    val camPosY = targetY - camDist * cosY * cosT
    val camPosZ = camDist * sinT

    private val rightX = cosY
    private val rightY = sinY
    private val rightZ = 0f

    private val fwdX = -sinY * cosT
    private val fwdY = cosY * cosT
    private val fwdZ = -sinT

    private val upX = -sinY * sinT
    private val upY = cosY * sinT
    private val upZ = cosT

    private val centerX = viewportW * 0.5f + shakeX
    private val centerY = viewportH * 0.49f + shakeY

    fun project(worldX: Float, worldY: Float, worldZ: Float): ProjectedPoint {
        val dx = worldX - camPosX
        val dy = worldY - camPosY
        val dz = worldZ - camPosZ

        val cx = dx * rightX + dy * rightY + dz * rightZ
        val cy = dx * upX + dy * upY + dz * upZ
        val cz = (dx * fwdX + dy * fwdY + dz * fwdZ).coerceAtLeast(0.25f)

        val pScale = focal / cz
        return ProjectedPoint(
            x = centerX + cx * pScale,
            y = centerY - cy * pScale,
            depth = cz,
            scale = pScale
        )
    }

    fun project(p: Vec3): ProjectedPoint = project(p.x, p.y, p.z)

    fun screenToPlane(sx: Float, sy: Float, planeZ: Float = 0f): Vec2? {
        val nx = (sx - centerX) / focal
        val ny = -(sy - centerY) / focal

        val dirX = fwdX + nx * rightX + ny * upX
        val dirY = fwdY + nx * rightY + ny * upY
        val dirZ = fwdZ + nx * rightZ + ny * upZ

        if (kotlin.math.abs(dirZ) < 1e-4f) return null
        val t = (planeZ - camPosZ) / dirZ
        if (t <= 0f) return null
        return Vec2(camPosX + dirX * t, camPosY + dirY * t)
    }

    fun projectOffset(worldX: Float, worldY: Float, worldZ: Float): Offset {
        val p = project(worldX, worldY, worldZ)
        return Offset(p.x, p.y)
    }

    fun ellipseRatioAt(worldX: Float, worldY: Float, worldZ: Float, radius: Float): Pair<Float, Float> {
        val c = project(worldX, worldY, worldZ)
        val px = project(worldX + radius * rightX, worldY + radius * rightY, worldZ)
        val rx = kotlin.math.hypot(px.x - c.x, px.y - c.y)
        val py = project(worldX + radius * (-sinY), worldY + radius * cosY, worldZ)
        val ry = kotlin.math.hypot(py.x - c.x, py.y - c.y)
        return rx to ry.coerceAtLeast(rx * 0.22f)
    }
}
