package com.example.render

import android.opengl.GLES30
import android.opengl.Matrix
import kotlin.math.max
import kotlin.math.sqrt

class LaserProjectileManager {
    private data class ActiveProjectile(
        var posX: Float,
        var posY: Float,
        var posZ: Float,
        val dirX: Float,
        val dirY: Float,
        val dirZ: Float,
        val speed: Float,
        var age: Float,
        val maxAge: Float,
        val rotMatrix: FloatArray
    )

    private val projectiles = mutableListOf<ActiveProjectile>()
    private var coreMesh: GlMesh? = null
    private var outerMesh: GlMesh? = null
    private var trailMesh: GlMesh? = null

    private fun ensureMeshes() {
        if (coreMesh != null) return
        val corePts = listOf(
            0.0001f to -0.036f,
            0.0022f to -0.024f,
            0.0024f to 0.022f,
            0.0008f to 0.036f,
            0.0001f to 0.038f
        )
        coreMesh = MeshBuilder.createPlumeLathe(corePts, 10)

        val outerPts = listOf(
            0.0001f to -0.044f,
            0.0052f to -0.024f,
            0.0056f to 0.022f,
            0.0022f to 0.042f,
            0.0001f to 0.045f
        )
        outerMesh = MeshBuilder.createPlumeLathe(outerPts, 12)

        val trailPts = listOf(
            0.0055f to 0.012f,
            0.0038f to 0.048f,
            0.0002f to 0.095f
        )
        trailMesh = MeshBuilder.createPlumeLathe(trailPts, 10)
    }

    /**
     * Spawns a detached red laser bolt at muzzle world position travelling along muzzle -Z.
     */
    fun fireFromMuzzleWorld(
        muzzleWorldMatrix: FloatArray,
        speed: Float = 3.4f,
        maxAge: Float = 1.5f
    ) {
        val posX = muzzleWorldMatrix[12]
        val posY = muzzleWorldMatrix[13]
        val posZ = muzzleWorldMatrix[14]

        // Muzzle forward is local -Z (negated column 2)
        var dx = -muzzleWorldMatrix[8]
        var dy = -muzzleWorldMatrix[9]
        var dz = -muzzleWorldMatrix[10]
        val len = max(sqrt(dx * dx + dy * dy + dz * dz), 1e-5f)
        dx /= len; dy /= len; dz /= len

        // Build rotation matrix aligning -Z with (dx, dy, dz)
        val rotMat = FloatArray(16)
        Matrix.setLookAtM(rotMat, 0, 0f, 0f, 0f, dx, dy, dz, 0f, 1f, 0f)
        val invRot = FloatArray(16)
        Matrix.invertM(invRot, 0, rotMat, 0)

        projectiles.add(
            ActiveProjectile(
                posX = posX,
                posY = posY,
                posZ = posZ,
                dirX = dx,
                dirY = dy,
                dirZ = dz,
                speed = speed,
                age = 0f,
                maxAge = maxAge,
                rotMatrix = invRot
            )
        )
    }

    fun update(delta: Float) {
        for (i in projectiles.size - 1 downTo 0) {
            val p = projectiles[i]
            p.age += delta
            p.posX += p.dirX * p.speed * delta
            p.posY += p.dirY * p.speed * delta
            p.posZ += p.dirZ * p.speed * delta
            if (p.age >= p.maxAge) {
                projectiles.removeAt(i)
            }
        }
    }

    fun clear() {
        projectiles.clear()
    }

    fun draw(
        viewProjMatrix: FloatArray,
        unlitProgram: Int,
        mvpLoc: Int,
        colorLoc: Int,
        posLoc: Int,
        uvLoc: Int
    ) {
        if (projectiles.isEmpty()) return
        ensureMeshes()

        GLES30.glUseProgram(unlitProgram)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)

        val model = FloatArray(16)
        val mvp = FloatArray(16)

        for (p in projectiles) {
            val fade = if (p.age > p.maxAge * 0.72f) {
                ((1f - (p.age - p.maxAge * 0.72f) / (p.maxAge * 0.28f))).coerceIn(0f, 1f)
            } else {
                1f
            }

            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, p.posX, p.posY, p.posZ)
            Matrix.multiplyMM(model, 0, model, 0, p.rotMatrix, 0)
            Matrix.multiplyMM(mvp, 0, viewProjMatrix, 0, model, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvp, 0)

            // Trail (additive red)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glUniform4f(colorLoc, 1.0f, 0.14f, 0.22f, 0.72f * fade)
            trailMesh?.draw(posLoc, -1, uvLoc)

            // Outer sheath (additive red)
            GLES30.glUniform4f(colorLoc, 1.0f, 0.12f, 0.18f, 0.85f * fade)
            outerMesh?.draw(posLoc, -1, uvLoc)

            // Core bolt (white-hot)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glUniform4f(colorLoc, 1.0f, 0.94f, 0.94f, fade)
            coreMesh?.draw(posLoc, -1, uvLoc)
        }

        GLES30.glDepthMask(true)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun release() {
        coreMesh?.release(); coreMesh = null
        outerMesh?.release(); outerMesh = null
        trailMesh?.release(); trailMesh = null
    }
}
