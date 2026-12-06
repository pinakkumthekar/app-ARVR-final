package com.example.render

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class SpaceshipPreviewGlView(context: Context) : GLSurfaceView(context) {
    private val renderer: PreviewRenderer

    private var lastX = 0f
    private var lastY = 0f
    private var isDragging = false
    private val scaleDetector: ScaleGestureDetector

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderOnTop(false)

        renderer = PreviewRenderer()
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY

        scaleDetector = ScaleGestureDetector(
            context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    renderer.zoomBy(1f / detector.scaleFactor)
                    return true
                }
            }
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                isDragging = true
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && isDragging) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    renderer.orbitBy(dx, dy)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private class PreviewRenderer : Renderer {
        private var brickLocs: BrickShaderLocs? = null
        private var thrusterLocs: ThrusterShaderLocs? = null
        private var unlitLocs: UnlitShaderLocs? = null
        private var spaceship: BrickSpaceshipModel? = null
        private var padRingMesh: GlMesh? = null

        private var width = 1
        private var height = 1
        private val startNs = System.nanoTime()

        @Volatile private var azimuthRad = 0.75f
        @Volatile private var polarRad = 1.16f
        @Volatile private var distance = 0.46f
        @Volatile private var userInteractedAt = 0L

        private val projMatrix = FloatArray(16)
        private val viewMatrix = FloatArray(16)
        private val viewProjMatrix = FloatArray(16)

        fun orbitBy(dx: Float, dy: Float) {
            azimuthRad -= dx * 0.007f
            polarRad = (polarRad - dy * 0.006f).coerceIn(0.15f, 3.0f)
            userInteractedAt = System.nanoTime()
        }

        fun zoomBy(factor: Float) {
            distance = (distance * factor).coerceIn(0.24f, 0.85f)
            userInteractedAt = System.nanoTime()
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES30.glClearColor(0f, 0f, 0f, 0f)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
            GLES30.glEnable(GLES30.GL_CULL_FACE)

            val brickProg = GlProgramUtils.createProgram(
                BrickShaders.BRICK_VERTEX_SHADER,
                BrickShaders.BRICK_FRAGMENT_SHADER
            )
            val thrusterProg = GlProgramUtils.createProgram(
                BrickShaders.THRUSTER_VERTEX_SHADER,
                BrickShaders.THRUSTER_FRAGMENT_SHADER
            )
            val unlitProg = GlProgramUtils.createProgram(
                BrickShaders.UNLIT_VERTEX_SHADER,
                BrickShaders.UNLIT_FRAGMENT_SHADER
            )

            brickLocs = BrickShaderLocs(brickProg)
            thrusterLocs = ThrusterShaderLocs(thrusterProg)
            unlitLocs = UnlitShaderLocs(unlitProg)

            spaceship = BrickSpaceshipModel().apply {
                setLandingGearDeployment(0f)
            }
            padRingMesh = MeshBuilder.createRingXZ(0.145f, 0.155f, 48)
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            this.width = width.coerceAtLeast(1)
            this.height = height.coerceAtLeast(1)
            GLES30.glViewport(0, 0, this.width, this.height)
            val aspect = this.width.toFloat() / this.height.toFloat()
            Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.04f, 20f)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

            val bLocs = brickLocs ?: return
            val tLocs = thrusterLocs ?: return
            val uLocs = unlitLocs ?: return
            val ship = spaceship ?: return

            val nowNs = System.nanoTime()
            val elapsed = (nowNs - startNs) / 1_000_000_000f

            // Gentle auto-rotate when idle
            if (nowNs - userInteractedAt > 1_200_000_000L) {
                azimuthRad += 0.008f
            }

            val targetY = 0.045f
            val camX = distance * sin(polarRad) * sin(azimuthRad)
            val camY = targetY + distance * cos(polarRad)
            val camZ = distance * sin(polarRad) * cos(azimuthRad)

            Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, targetY, 0f, 0f, 1f, 0f)
            Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

            // Display pad ring
            val padModel = FloatArray(16)
            val padMvp = FloatArray(16)
            Matrix.setIdentityM(padModel, 0)
            Matrix.translateM(padModel, 0, 0f, 0.001f, 0f)
            Matrix.multiplyMM(padMvp, 0, viewProjMatrix, 0, padModel, 0)
            GLES30.glUseProgram(uLocs.program)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glUniformMatrix4fv(uLocs.mvpLoc, 1, false, padMvp, 0)
            GLES30.glUniform4f(uLocs.colorLoc, 0.220f, 0.741f, 0.973f, 0.45f)
            padRingMesh?.draw(uLocs.posLoc, -1, uLocs.uvLoc)
            GLES30.glDepthMask(true)
            GLES30.glEnable(GLES30.GL_CULL_FACE)

            // Contact shadow
            val shadowModel = FloatArray(16)
            Matrix.setIdentityM(shadowModel, 0)
            Matrix.translateM(shadowModel, 0, 0f, 0.002f, 0f)
            Matrix.scaleM(shadowModel, 0, 1.18f, 1f, 1.18f)
            ship.drawContactShadow(viewProjMatrix, shadowModel, 0.42f, bLocs)

            // Spaceship hover bob + thruster effects
            val hoverBob = sin(elapsed * 2.2f) * 0.008f
            ship.root.setPosition(0f, ship.groundRestOffsetY + 0.05f + hoverBob, 0f)
            ship.updateEffects(elapsed, 0.85f, 0f)
            ship.draw(
                viewProjMatrix = viewProjMatrix,
                cameraPos = floatArrayOf(camX, camY, camZ),
                brickLocs = bLocs,
                thrusterLocs = tLocs,
                unlitLocs = uLocs
            )
        }
    }
}

@Composable
fun SpaceshipPreviewCanvas(modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> SpaceshipPreviewGlView(ctx) },
        modifier = modifier
    )
}
