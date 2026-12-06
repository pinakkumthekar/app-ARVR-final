package com.example.render

import android.opengl.GLES30
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class BrickMaterial(
    var r: Float,
    var g: Float,
    var b: Float,
    var alpha: Float = 1f,
    var roughness: Float = 0.30f,
    var metalness: Float = 0.05f,
    var emissiveR: Float = 0f,
    var emissiveG: Float = 0f,
    var emissiveB: Float = 0f,
    var emissiveIntensity: Float = 0f,
    var isAdditive: Boolean = false,
    var isDoubleSided: Boolean = false
)

class GlMesh(
    vertices: FloatArray,
    normals: FloatArray,
    uvs: FloatArray
) {
    val vertexCount: Int = vertices.size / 3
    private val vboIds = IntArray(3)
    private var uploaded = false

    private val posBuf: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(vertices)
            position(0)
        }
    private val normBuf: FloatBuffer = ByteBuffer.allocateDirect(normals.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(normals)
            position(0)
        }
    private val uvBuf: FloatBuffer = ByteBuffer.allocateDirect(uvs.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(uvs)
            position(0)
        }

    fun ensureUploaded() {
        if (uploaded) return
        GLES30.glGenBuffers(3, vboIds, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, posBuf.capacity() * 4, posBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[1])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, normBuf.capacity() * 4, normBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[2])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, uvBuf.capacity() * 4, uvBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        uploaded = true
    }

    fun draw(posLoc: Int, normLoc: Int, uvLoc: Int) {
        if (vertexCount <= 0) return
        ensureUploaded()

        if (posLoc >= 0) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[0])
            GLES30.glEnableVertexAttribArray(posLoc)
            GLES30.glVertexAttribPointer(posLoc, 3, GLES30.GL_FLOAT, false, 0, 0)
        }
        if (normLoc >= 0) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[1])
            GLES30.glEnableVertexAttribArray(normLoc)
            GLES30.glVertexAttribPointer(normLoc, 3, GLES30.GL_FLOAT, false, 0, 0)
        }
        if (uvLoc >= 0) {
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboIds[2])
            GLES30.glEnableVertexAttribArray(uvLoc)
            GLES30.glVertexAttribPointer(uvLoc, 2, GLES30.GL_FLOAT, false, 0, 0)
        }

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)

        if (posLoc >= 0) GLES30.glDisableVertexAttribArray(posLoc)
        if (normLoc >= 0) GLES30.glDisableVertexAttribArray(normLoc)
        if (uvLoc >= 0) GLES30.glDisableVertexAttribArray(uvLoc)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun release() {
        if (uploaded) {
            GLES30.glDeleteBuffers(3, vboIds, 0)
            uploaded = false
        }
    }
}

class MeshNode(
    val name: String,
    val mesh: GlMesh? = null,
    val material: BrickMaterial? = null
) {
    var posX = 0f
    var posY = 0f
    var posZ = 0f
    var rotXDeg = 0f
    var rotYDeg = 0f
    var rotZDeg = 0f
    var scaleX = 1f
    var scaleY = 1f
    var scaleZ = 1f
    var visible = true
    val children = mutableListOf<MeshNode>()

    val localMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    val worldMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    fun setPosition(x: Float, y: Float, z: Float) {
        posX = x; posY = y; posZ = z
    }

    fun setRotationDeg(rx: Float, ry: Float, rz: Float) {
        rotXDeg = rx; rotYDeg = ry; rotZDeg = rz
    }

    fun setScale(sx: Float, sy: Float, sz: Float) {
        scaleX = sx; scaleY = sy; scaleZ = sz
    }

    fun add(child: MeshNode): MeshNode {
        children.add(child)
        return child
    }

    fun updateWorldMatrices(parentWorld: FloatArray?) {
        Matrix.setIdentityM(localMatrix, 0)
        Matrix.translateM(localMatrix, 0, posX, posY, posZ)
        // YXZ rotation order matching Three.js flightRigGroup
        if (rotYDeg != 0f) Matrix.rotateM(localMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (rotXDeg != 0f) Matrix.rotateM(localMatrix, 0, rotXDeg, 1f, 0f, 0f)
        if (rotZDeg != 0f) Matrix.rotateM(localMatrix, 0, rotZDeg, 0f, 0f, 1f)
        if (scaleX != 1f || scaleY != 1f || scaleZ != 1f) {
            Matrix.scaleM(localMatrix, 0, scaleX, scaleY, scaleZ)
        }

        if (parentWorld != null) {
            Matrix.multiplyMM(worldMatrix, 0, parentWorld, 0, localMatrix, 0)
        } else {
            System.arraycopy(localMatrix, 0, worldMatrix, 0, 16)
        }

        for (i in 0 until children.size) {
            children[i].updateWorldMatrices(worldMatrix)
        }
    }

    fun findByName(target: String): MeshNode? {
        if (name == target) return this
        for (child in children) {
            val found = child.findByName(target)
            if (found != null) return found
        }
        return null
    }
}

object GlProgramUtils {
    fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            throw RuntimeException("Shader compile error: $log")
        }
        return shader
    }

    fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)
            throw RuntimeException("Program link error: $log")
        }
        return program
    }
}

object MeshBuilder {
    private class Builder {
        val pos = ArrayList<Float>(512)
        val norm = ArrayList<Float>(512)
        val uv = ArrayList<Float>(384)

        fun addTri(
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            pos.add(x0); pos.add(y0); pos.add(z0)
            pos.add(x1); pos.add(y1); pos.add(z1)
            pos.add(x2); pos.add(y2); pos.add(z2)
            norm.add(nx); norm.add(ny); norm.add(nz)
            norm.add(nx); norm.add(ny); norm.add(nz)
            norm.add(nx); norm.add(ny); norm.add(nz)
            uv.add(u0); uv.add(v0)
            uv.add(u1); uv.add(v1)
            uv.add(u2); uv.add(v2)
        }

        fun addTriWithNormals(
            x0: Float, y0: Float, z0: Float, nx0: Float, ny0: Float, nz0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float, u2: Float, v2: Float
        ) {
            pos.add(x0); pos.add(y0); pos.add(z0)
            pos.add(x1); pos.add(y1); pos.add(z1)
            pos.add(x2); pos.add(y2); pos.add(z2)
            norm.add(nx0); norm.add(ny0); norm.add(nz0)
            norm.add(nx1); norm.add(ny1); norm.add(nz1)
            norm.add(nx2); norm.add(ny2); norm.add(nz2)
            uv.add(u0); uv.add(v0)
            uv.add(u1); uv.add(v1)
            uv.add(u2); uv.add(v2)
        }

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            addTri(x0, y0, z0, 0f, 0f, x1, y1, z1, 1f, 0f, x2, y2, z2, 1f, 1f, nx, ny, nz)
            addTri(x0, y0, z0, 0f, 0f, x2, y2, z2, 1f, 1f, x3, y3, z3, 0f, 1f, nx, ny, nz)
        }

        fun build(): GlMesh = GlMesh(pos.toFloatArray(), norm.toFloatArray(), uv.toFloatArray())
    }

    fun createBox(w: Float, h: Float, d: Float): GlMesh {
        val hw = w * 0.5f; val hh = h * 0.5f; val hd = d * 0.5f
        val b = Builder()
        // +Z front
        b.addQuad(-hw, -hh, hd, hw, -hh, hd, hw, hh, hd, -hw, hh, hd, 0f, 0f, 1f)
        // -Z back
        b.addQuad(hw, -hh, -hd, -hw, -hh, -hd, -hw, hh, -hd, hw, hh, -hd, 0f, 0f, -1f)
        // +Y top
        b.addQuad(-hw, hh, hd, hw, hh, hd, hw, hh, -hd, -hw, hh, -hd, 0f, 1f, 0f)
        // -Y bottom
        b.addQuad(-hw, -hh, -hd, hw, -hh, -hd, hw, -hh, hd, -hw, -hh, hd, 0f, -1f, 0f)
        // +X right
        b.addQuad(hw, -hh, hd, hw, -hh, -hd, hw, hh, -hd, hw, hh, hd, 1f, 0f, 0f)
        // -X left
        b.addQuad(-hw, -hh, -hd, -hw, -hh, hd, -hw, hh, hd, -hw, hh, -hd, -1f, 0f, 0f)
        return b.build()
    }

    fun createCylinder(
        radiusTop: Float,
        radiusBottom: Float,
        height: Float,
        segments: Int = 16,
        rotateX90: Boolean = false,
        rotateZ90: Boolean = false
    ): GlMesh {
        val b = Builder()
        val hh = height * 0.5f

        fun xform(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
            var rx = x; var ry = y; var rz = z
            if (rotateX90) {
                val ny = -rz; val nz = ry; ry = ny; rz = nz
            }
            if (rotateZ90) {
                val nx = -ry; val ny = rx; rx = nx; ry = ny
            }
            return Triple(rx, ry, rz)
        }

        val slope = (radiusBottom - radiusTop) / max(height, 1e-5f)
        val nLen = sqrt(1f + slope * slope)

        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

            val p00 = xform(radiusBottom * c0, -hh, radiusBottom * s0)
            val p10 = xform(radiusBottom * c1, -hh, radiusBottom * s1)
            val p11 = xform(radiusTop * c1, hh, radiusTop * s1)
            val p01 = xform(radiusTop * c0, hh, radiusTop * s0)

            val n0 = xform(c0 / nLen, slope / nLen, s0 / nLen)
            val n1 = xform(c1 / nLen, slope / nLen, s1 / nLen)

            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            b.addTriWithNormals(
                p00.first, p00.second, p00.third, n0.first, n0.second, n0.third, u0, 0f,
                p11.first, p11.second, p11.third, n1.first, n1.second, n1.third, u1, 1f,
                p10.first, p10.second, p10.third, n1.first, n1.second, n1.third, u1, 0f
            )
            b.addTriWithNormals(
                p00.first, p00.second, p00.third, n0.first, n0.second, n0.third, u0, 0f,
                p01.first, p01.second, p01.third, n0.first, n0.second, n0.third, u0, 1f,
                p11.first, p11.second, p11.third, n1.first, n1.second, n1.third, u1, 1f
            )

            if (radiusTop > 1e-5f) {
                val tc = xform(0f, hh, 0f)
                val tn = xform(0f, 1f, 0f)
                b.addTri(
                    tc.first, tc.second, tc.third, 0.5f, 0.5f,
                    p01.first, p01.second, p01.third, 0f, 0f,
                    p11.first, p11.second, p11.third, 1f, 0f,
                    tn.first, tn.second, tn.third
                )
            }
            if (radiusBottom > 1e-5f) {
                val bc = xform(0f, -hh, 0f)
                val bn = xform(0f, -1f, 0f)
                b.addTri(
                    bc.first, bc.second, bc.third, 0.5f, 0.5f,
                    p10.first, p10.second, p10.third, 1f, 0f,
                    p00.first, p00.second, p00.third, 0f, 0f,
                    bn.first, bn.second, bn.third
                )
            }
        }
        return b.build()
    }

    /**
     * Merges many stud cylinders into a single GlMesh for fast single-draw-call rendering.
     */
    fun createMergedStuds(positions: List<Triple<Float, Float, Float>>, studR: Float, studH: Float): GlMesh? {
        if (positions.isEmpty()) return null
        val b = Builder()
        val segs = 12
        for ((sx, sy, sz) in positions) {
            val yBot = sy
            val yTop = sy + studH
            for (i in 0 until segs) {
                val a0 = (i.toDouble() / segs) * 2.0 * PI
                val a1 = ((i + 1).toDouble() / segs) * 2.0 * PI
                val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
                val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()

                val x0 = sx + studR * c0; val z0 = sz + studR * s0
                val x1 = sx + studR * c1; val z1 = sz + studR * s1

                b.addTriWithNormals(
                    x0, yBot, z0, c0, 0f, s0, 0f, 0f,
                    x1, yTop, z1, c1, 0f, s1, 1f, 1f,
                    x1, yBot, z1, c1, 0f, s1, 1f, 0f
                )
                b.addTriWithNormals(
                    x0, yBot, z0, c0, 0f, s0, 0f, 0f,
                    x0, yTop, z0, c0, 0f, s0, 0f, 1f,
                    x1, yTop, z1, c1, 0f, s1, 1f, 1f
                )
                b.addTri(
                    sx, yTop, sz, 0.5f, 0.5f,
                    x0, yTop, z0, 0f, 0f,
                    x1, yTop, z1, 1f, 0f,
                    0f, 1f, 0f
                )
            }
        }
        return b.build()
    }

    /**
     * Extrudes a convex/simple 2D polygon on XZ (matching Three.js shapePts where shape.y maps to -Z)
     * from yBottom to yBottom + thickness.
     */
    fun createFlatExtrudedPlate(
        shapePts: List<Pair<Float, Float>>,
        thickness: Float,
        yBottom: Float,
        mirrorSide: Int = 1
    ): GlMesh {
        val pts = shapePts.map { (sx, sy) -> (sx * mirrorSide) to (-sy) }
        val n = pts.size
        if (n < 3) return createBox(0.01f, thickness, 0.01f)

        // Ensure CCW order in XZ (looking down +Y, area < 0 means CCW in (x, -z))
        var signedArea = 0f
        for (i in 0 until n) {
            val (x0, z0) = pts[i]
            val (x1, z1) = pts[(i + 1) % n]
            signedArea += (x0 * z1 - x1 * z0)
        }
        val ordered = if (signedArea > 0f) pts.reversed() else pts

        val b = Builder()
        val yTop = yBottom + thickness

        // Fan triangulate top & bottom from centroid (all wing/nose plates are convex or star-shaped)
        var cx = 0f; var cz = 0f
        for ((x, z) in ordered) { cx += x; cz += z }
        cx /= n; cz /= n

        for (i in 0 until n) {
            val (x0, z0) = ordered[i]
            val (x1, z1) = ordered[(i + 1) % n]

            // Top face (+Y)
            b.addTri(cx, yTop, cz, 0.5f, 0.5f, x0, yTop, z0, 0f, 0f, x1, yTop, z1, 1f, 0f, 0f, 1f, 0f)
            // Bottom face (-Y)
            b.addTri(cx, yBottom, cz, 0.5f, 0.5f, x1, yBottom, z1, 1f, 0f, x0, yBottom, z0, 0f, 0f, 0f, -1f, 0f)

            // Side wall
            val ex = x1 - x0; val ez = z1 - z0
            val len = max(sqrt(ex * ex + ez * ez), 1e-5f)
            val nx = -ez / len; val nz = ex / len
            b.addQuad(
                x0, yBottom, z0,
                x1, yBottom, z1,
                x1, yTop, z1,
                x0, yTop, z0,
                nx, 0f, nz
            )
        }
        return b.build()
    }

    /**
     * Extrudes a 2D profile in YZ along X centered at x = 0 (used for cockpit canopy and tail fin).
     */
    fun createProfileExtrudedX(
        profilePts: List<Pair<Float, Float>>, // (z, y) pairs
        widthX: Float,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        offsetZ: Float = 0f
    ): GlMesh {
        val n = profilePts.size
        if (n < 3) return createBox(widthX, 0.01f, 0.01f)
        val b = Builder()
        val hx = widthX * 0.5f
        val xL = -hx + offsetX
        val xR = hx + offsetX

        var cz = 0f; var cy = 0f
        for ((pz, py) in profilePts) { cz += pz; cy += py }
        cz = cz / n + offsetZ
        cy = cy / n + offsetY

        for (i in 0 until n) {
            val p0 = profilePts[i]
            val p1 = profilePts[(i + 1) % n]
            val z0 = p0.first + offsetZ; val y0 = p0.second + offsetY
            val z1 = p1.first + offsetZ; val y1 = p1.second + offsetY

            b.addTri(xR, cy, cz, 0.5f, 0.5f, xR, y0, z0, 0f, 0f, xR, y1, z1, 1f, 0f, 1f, 0f, 0f)
            b.addTri(xL, cy, cz, 0.5f, 0.5f, xL, y1, z1, 1f, 0f, xL, y0, z0, 0f, 0f, -1f, 0f, 0f)

            val dz = z1 - z0; val dy = y1 - y0
            val len = max(sqrt(dz * dz + dy * dy), 1e-5f)
            val ny = dz / len; val nz = -dy / len
            b.addQuad(
                xL, y0, z0,
                xR, y0, z0,
                xR, y1, z1,
                xL, y1, z1,
                0f, ny, nz
            )
        }
        return b.build()
    }

    fun createRingXZ(innerR: Float, outerR: Float, segments: Int = 36): GlMesh {
        val b = Builder()
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            b.addQuad(
                innerR * c0, 0f, innerR * s0,
                outerR * c0, 0f, outerR * s0,
                outerR * c1, 0f, outerR * s1,
                innerR * c1, 0f, innerR * s1,
                0f, 1f, 0f
            )
        }
        return b.build()
    }

    fun createRingXY(innerR: Float, outerR: Float, segments: Int = 20): GlMesh {
        val b = Builder()
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * PI
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            b.addQuad(
                innerR * c0, innerR * s0, 0f,
                outerR * c0, outerR * s0, 0f,
                outerR * c1, outerR * s1, 0f,
                innerR * c1, innerR * s1, 0f,
                0f, 0f, 1f
            )
        }
        return b.build()
    }

    fun createQuadXZ(width: Float, depth: Float): GlMesh {
        val hw = width * 0.5f; val hd = depth * 0.5f
        val b = Builder()
        b.addQuad(-hw, 0f, hd, hw, 0f, hd, hw, 0f, -hd, -hw, 0f, -hd, 0f, 1f, 0f)
        return b.build()
    }

    /**
     * Creates a Lathe plume mesh extending along +Z (0..length), with UV.y = 0 at nozzle and 1 at tip.
     */
    fun createPlumeLathe(profile: List<Pair<Float, Float>>, radialSegs: Int = 20): GlMesh {
        val b = Builder()
        val rows = profile.size
        for (r in 0 until rows - 1) {
            val (r0, z0) = profile[r]
            val (r1, z1) = profile[r + 1]
            val v0 = r.toFloat() / (rows - 1)
            val v1 = (r + 1).toFloat() / (rows - 1)
            val dz = z1 - z0
            val dr = r1 - r0
            val len = max(sqrt(dz * dz + dr * dr), 1e-5f)
            val nz = -dr / len
            val nr = dz / len

            for (i in 0 until radialSegs) {
                val a0 = (i.toDouble() / radialSegs) * 2.0 * PI
                val a1 = ((i + 1).toDouble() / radialSegs) * 2.0 * PI
                val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
                val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
                val u0 = i.toFloat() / radialSegs
                val u1 = (i + 1).toFloat() / radialSegs

                b.addTriWithNormals(
                    r0 * c0, r0 * s0, z0, c0 * nr, s0 * nr, nz, u0, v0,
                    r1 * c1, r1 * s1, z1, c1 * nr, s1 * nr, nz, u1, v1,
                    r0 * c1, r0 * s1, z0, c1 * nr, s1 * nr, nz, u1, v0
                )
                b.addTriWithNormals(
                    r0 * c0, r0 * s0, z0, c0 * nr, s0 * nr, nz, u0, v0,
                    r1 * c0, r1 * s0, z1, c0 * nr, s0 * nr, nz, u0, v1,
                    r1 * c1, r1 * s1, z1, c1 * nr, s1 * nr, nz, u1, v1
                )
            }
        }
        return b.build()
    }
}
