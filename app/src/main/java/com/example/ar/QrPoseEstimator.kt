package com.example.ar

import android.graphics.Point
import android.opengl.Matrix
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

data class QrCornerPoints(
    val topLeft: Point,
    val topRight: Point,
    val bottomRight: Point,
    val bottomLeft: Point
)

data class QrPoseEstimate(
    val worldX: Float,
    val worldY: Float,
    val worldZ: Float,
    val worldYawRad: Float,
    val distanceMeters: Float,
    val reprojectionError: Float
)

object QrPoseEstimator {

    private fun solve8x8(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = 8
        val m = Array(n) { r ->
            DoubleArray(n + 1).apply {
                for (c in 0 until n) this[c] = a[r][c]
                this[n] = b[r]
            }
        }

        for (col in 0 until n) {
            var pivotRow = col
            var maxVal = abs(m[col][col])
            for (row in col + 1 until n) {
                val v = abs(m[row][col])
                if (v > maxVal) {
                    maxVal = v
                    pivotRow = row
                }
            }
            if (maxVal < 1e-10) return null

            if (pivotRow != col) {
                val tmp = m[col]
                m[col] = m[pivotRow]
                m[pivotRow] = tmp
            }

            val pivot = m[col][col]
            for (j in col..n) {
                m[col][j] /= pivot
            }

            for (row in 0 until n) {
                if (row == col) continue
                val factor = m[row][col]
                if (abs(factor) < 1e-12) continue
                for (j in col..n) {
                    m[row][j] -= factor * m[col][j]
                }
            }
        }

        return DoubleArray(n) { r -> m[r][n] }
    }

    /**
     * Estimates 3D physical position and horizontal yaw of a printed square QR code
     * in ARCore world space from its 4 detected corners, camera image intrinsics,
     * and the physical camera-to-world matrix (Pose.toMatrix).
     */
    fun estimateMarkerPose(
        corners: QrCornerPoints,
        fx: Float,
        fy: Float,
        cx: Float,
        cy: Float,
        cameraToWorldMatrix: FloatArray,
        markerSizeMeters: Float
    ): QrPoseEstimate? {
        if (fx < 10f || fy < 10f || markerSizeMeters <= 0f) return null

        fun toNorm(pt: Point): Pair<Double, Double> {
            val u = (pt.x.toDouble() - cx.toDouble()) / fx.toDouble()
            val v = (cy.toDouble() - pt.y.toDouble()) / fy.toDouble()
            return u to v
        }

        val half = markerSizeMeters * 0.5
        val modelPts = arrayOf(
            -half to half,
            half to half,
            half to -half,
            -half to -half
        )

        val imgPts = arrayOf(
            toNorm(corners.topLeft),
            toNorm(corners.topRight),
            toNorm(corners.bottomRight),
            toNorm(corners.bottomLeft)
        )

        val a = Array(8) { DoubleArray(8) }
        val b = DoubleArray(8)

        for (i in 0 until 4) {
            val (mx, my) = modelPts[i]
            val (u, v) = imgPts[i]
            val r0 = i * 2
            a[r0][0] = mx
            a[r0][1] = my
            a[r0][2] = 1.0
            a[r0][6] = -u * mx
            a[r0][7] = -u * my
            b[r0] = u

            val r1 = r0 + 1
            a[r1][3] = mx
            a[r1][4] = my
            a[r1][5] = 1.0
            a[r1][6] = -v * mx
            a[r1][7] = -v * my
            b[r1] = v
        }

        val h = solve8x8(a, b) ?: return null

        val c1x = h[0]
        val c1y = h[3]
        val c1z = h[6]

        val c2x = h[1]
        val c2y = h[4]
        val c2z = h[7]

        val c3x = h[2]
        val c3y = h[5]
        val c3z = 1.0

        val norm1 = sqrt(c1x * c1x + c1y * c1y + c1z * c1z)
        val norm2 = sqrt(c2x * c2x + c2y * c2y + c2z * c2z)
        if (norm1 < 1e-6 || norm2 < 1e-6) return null

        val scale = 1.0 / sqrt(norm1 * norm2)

        val tx = c3x * scale
        val ty = c3y * scale
        val tz = -c3z * scale

        val dist = sqrt(tx * tx + ty * ty + tz * tz)
        if (!dist.isFinite() || dist < 0.12 || dist > 4.5) return null

        var r1x = c1x * scale
        var r1y = c1y * scale
        var r1z = -c1z * scale
        val r1LenSq = r1x * r1x + r1y * r1y + r1z * r1z
        if (r1LenSq < 1e-8) return null
        val invR1 = 1.0 / sqrt(r1LenSq)
        r1x *= invR1
        r1y *= invR1
        r1z *= invR1

        val r2RawX = c2x * scale
        val r2RawY = c2y * scale
        val r2RawZ = -c2z * scale
        if (r2RawX * r2RawX + r2RawY * r2RawY + r2RawZ * r2RawZ < 1e-8) return null

        // r3 = normalize(r1 x r2Raw)
        var r3x = r1y * r2RawZ - r1z * r2RawY
        var r3y = r1z * r2RawX - r1x * r2RawZ
        var r3z = r1x * r2RawY - r1y * r2RawX
        val r3LenSq = r3x * r3x + r3y * r3y + r3z * r3z
        if (r3LenSq < 1e-8) return null
        val invR3 = 1.0 / sqrt(r3LenSq)
        r3x *= invR3
        r3y *= invR3
        r3z *= invR3

        // r2 = normalize(r3 x r1)
        var r2x = r3y * r1z - r3z * r1y
        var r2y = r3z * r1x - r3x * r1z
        var r2z = r3x * r1y - r3y * r1x
        val invR2 = 1.0 / sqrt(r2x * r2x + r2y * r2y + r2z * r2z)
        r2x *= invR2
        r2y *= invR2
        r2z *= invR2

        var totalErr = 0.0
        for (i in 0 until 4) {
            val (mx, my) = modelPts[i]
            val px = r1x * mx + r2x * my + tx
            val py = r1y * mx + r2y * my + ty
            val pz = r1z * mx + r2z * my + tz
            if (pz >= -0.05) return null
            val predU = px / -pz
            val predV = py / -pz
            totalErr += hypot(predU - imgPts[i].first, predV - imgPts[i].second)
        }
        val reprojErr = (totalErr * 0.25).toFloat()
        if (reprojErr > 0.08f) return null

        // Column-major 4x4 marker-to-camera matrix
        val markerCam = floatArrayOf(
            r1x.toFloat(), r1y.toFloat(), r1z.toFloat(), 0f,
            r2x.toFloat(), r2y.toFloat(), r2z.toFloat(), 0f,
            r3x.toFloat(), r3y.toFloat(), r3z.toFloat(), 0f,
            tx.toFloat(), ty.toFloat(), tz.toFloat(), 1f
        )

        val markerWorld = FloatArray(16)
        Matrix.multiplyMM(markerWorld, 0, cameraToWorldMatrix, 0, markerCam, 0)

        val worldX = markerWorld[12]
        val worldY = markerWorld[13]
        val worldZ = markerWorld[14]

        // Marker +Y_m (column 1 of markerWorld) projected onto XZ plane gives aircraft forward heading
        val fwdX = markerWorld[4]
        val fwdZ = markerWorld[6]
        val fwdLenSq = fwdX * fwdX + fwdZ * fwdZ
        var worldYawRad = 0f
        if (fwdLenSq > 1e-4f) {
            val invFwd = 1f / sqrt(fwdLenSq)
            val nx = fwdX * invFwd
            val nz = fwdZ * invFwd
            worldYawRad = atan2(-nx, -nz)
        }

        return QrPoseEstimate(
            worldX = worldX,
            worldY = worldY,
            worldZ = worldZ,
            worldYawRad = worldYawRad,
            distanceMeters = dist.toFloat(),
            reprojectionError = reprojErr
        )
    }
}
