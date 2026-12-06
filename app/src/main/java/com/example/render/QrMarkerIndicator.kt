package com.example.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.config.QrConfig
import kotlin.math.sin

class QrMarkerIndicator {
    private var topBottomBar: GlMesh? = null
    private var leftRightBar: GlMesh? = null
    private var centerRing: GlMesh? = null
    private var stemMesh: GlMesh? = null
    private var spawnRing: GlMesh? = null

    private fun ensureMeshes() {
        if (topBottomBar != null) return
        val barThick = 0.004f
        val barLen = QrConfig.QR_MARKER_SIZE_METERS + barThick
        topBottomBar = MeshBuilder.createQuadXZ(barLen, barThick)
        leftRightBar = MeshBuilder.createQuadXZ(barThick, barLen)
        centerRing = MeshBuilder.createRingXZ(0.016f, 0.022f, 32)
        stemMesh = MeshBuilder.createCylinder(
            0.0015f,
            0.0015f,
            QrConfig.AIRCRAFT_SPAWN_VERTICAL_OFFSET_METERS,
            8
        )
        spawnRing = MeshBuilder.createRingXZ(0.024f, 0.030f, 32)
    }

    fun draw(
        viewProjMatrix: FloatArray,
        worldX: Float,
        worldY: Float,
        worldZ: Float,
        yawRad: Float,
        elapsedSec: Float,
        unlitProgram: Int,
        mvpLoc: Int,
        colorLoc: Int,
        posLoc: Int,
        uvLoc: Int
    ) {
        ensureMeshes()

        val base = FloatArray(16)
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, worldX, worldY, worldZ)
        Matrix.rotateM(base, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)

        val local = FloatArray(16)
        val mvp = FloatArray(16)
        val half = QrConfig.QR_MARKER_SIZE_METERS * 0.5f
        val pulse = 1f + sin(elapsedSec * 4.5f) * 0.08f

        GLES30.glUseProgram(unlitProgram)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        fun drawPart(mesh: GlMesh?, x: Float, y: Float, z: Float, scaleXZ: Float, r: Float, g: Float, b: Float, a: Float) {
            if (mesh == null) return
            System.arraycopy(base, 0, local, 0, 16)
            Matrix.translateM(local, 0, x, y, z)
            if (scaleXZ != 1f) Matrix.scaleM(local, 0, scaleXZ, 1f, scaleXZ)
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, local, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvp, 0)
            GLES30.glUniform4f(colorLoc, r, g, b, a)
            mesh.draw(posLoc, -1, uvLoc)
        }

        // Emerald perimeter frame (0x10B981)
        drawPart(topBottomBar, 0f, 0.002f, -half, 1f, 0.063f, 0.725f, 0.506f, 0.95f)
        drawPart(topBottomBar, 0f, 0.002f, half, 1f, 0.063f, 0.725f, 0.506f, 0.95f)
        drawPart(leftRightBar, -half, 0.002f, 0f, 1f, 0.063f, 0.725f, 0.506f, 0.95f)
        drawPart(leftRightBar, half, 0.002f, 0f, 1f, 0.063f, 0.725f, 0.506f, 0.95f)

        // Cyan center ring & vertical stem (0x38BDF8)
        drawPart(centerRing, 0f, 0.003f, 0f, pulse, 0.220f, 0.741f, 0.973f, 0.90f)
        drawPart(stemMesh, 0f, QrConfig.AIRCRAFT_SPAWN_VERTICAL_OFFSET_METERS * 0.5f, 0f, 1f, 0.220f, 0.741f, 0.973f, 0.90f)

        // Elevated pulsing emerald spawn target ring
        drawPart(spawnRing, 0f, QrConfig.AIRCRAFT_SPAWN_VERTICAL_OFFSET_METERS, 0f, pulse, 0.063f, 0.725f, 0.506f, 0.95f)

        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
    }

    fun release() {
        topBottomBar?.release(); topBottomBar = null
        leftRightBar?.release(); leftRightBar = null
        centerRing?.release(); centerRing = null
        stemMesh?.release(); stemMesh = null
        spawnRing?.release(); spawnRing = null
    }
}
