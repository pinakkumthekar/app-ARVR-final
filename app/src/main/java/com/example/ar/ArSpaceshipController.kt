package com.example.ar

import android.app.Activity
import android.content.Context
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import com.example.config.QrConfig
import com.example.input.FlightControlTarget
import com.example.model.ARSessionPhase
import com.example.model.AnchorMode
import com.example.model.FlightPhase
import com.example.model.FlightTelemetry
import com.example.model.JoystickVector
import com.example.model.OffscreenIndicatorState
import com.example.render.BrickShaderLocs
import com.example.render.BrickShaders
import com.example.render.BrickSpaceshipModel
import com.example.render.GlMesh
import com.example.render.GlProgramUtils
import com.example.render.LaserProjectileManager
import com.example.render.MeshBuilder
import com.example.render.QrMarkerIndicator
import com.example.render.ThrusterShaderLocs
import com.example.render.UnlitShaderLocs
import com.google.ar.core.Anchor
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

interface ArControllerCallbacks {
    fun onPhaseChange(phase: ARSessionPhase)
    fun onTelemetry(telemetry: FlightTelemetry)
    fun onOffscreenIndicator(state: OffscreenIndicatorState)
    fun onError(message: String)
    fun onSessionEnd()
}

class ArSpaceshipController(
    private val context: Context,
    private val callbacks: ArControllerCallbacks
) : FlightControlTarget, GLSurfaceView.Renderer {

    companion object {
        private const val MAX_FLIGHT_RADIUS_METERS = 15.0f
        private const val MIN_HOVER_ALTITUDE = QrConfig.AIRCRAFT_SPAWN_VERTICAL_OFFSET_METERS
        private const val MAX_HOVER_ALTITUDE = 1.35f
        private const val DEFAULT_TAKEOFF_THROTTLE = 0.42f
        private const val SPAWN_IDLE_THROTTLE = 0.05f
        private const val QR_SCAN_INTERVAL_MS = 160L
        private const val REJECTED_QR_BANNER_MS = 2600L

        private val QUAD_COORDS = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f
        )
    }

    private val sessionLock = Any()
    private var arSession: Session? = null
    private var installRequested = false
    private var sessionPaused = true

    private var viewportWidth = 1
    private var viewportHeight = 1
    private var displayRotation = Surface.ROTATION_0
    private var viewportChanged = false

    // OpenGL resources
    private var cameraTexId = -1
    private var bgProgram = 0
    private var bgPosLoc = -1
    private var bgTexLoc = -1
    private var bgSamplerLoc = -1
    private val quadCoordsBuf: FloatBuffer = ByteBuffer.allocateDirect(QUAD_COORDS.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(QUAD_COORDS); position(0)
        }
    private val quadTexBuf: FloatBuffer = ByteBuffer.allocateDirect(QUAD_COORDS.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    private var brickLocs: BrickShaderLocs? = null
    private var thrusterLocs: ThrusterShaderLocs? = null
    private var unlitLocs: UnlitShaderLocs? = null

    private var spaceshipModel: BrickSpaceshipModel? = null
    private var originRingMesh: GlMesh? = null
    private val qrIndicator = QrMarkerIndicator()
    private val laserManager = LaserProjectileManager()

    // QR scanning (ML Kit)
    private val barcodeScanner: BarcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
    )
    private val qrScanExecutor = Executors.newSingleThreadExecutor()
    private val qrScanInFlight = AtomicBoolean(false)
    private var lastQrScanMs = 0L

    // Session & AR tracking state
    @Volatile private var sessionPhase = ARSessionPhase.IDLE
    private var trackingLost = false
    private var lostTrackingElapsed = 0f

    private var arAnchor: Anchor? = null
    private var pendingAnchorCreation = false
    private var hasValidQrPose = false
    private var hasSpawnedAircraft = false
    private var qrWorldX = 0f
    private var qrWorldY = 0f
    private var qrWorldZ = 0f
    private var qrWorldYawRad = 0f
    private var qrDistanceMeters: Float? = null
    private var rejectedQrMessage: String? = null
    private var rejectedQrExpiresAtMs = 0L

    private var originWorldX = 0f
    private var originWorldY = 0f
    private var originWorldZ = 0f
    private var originWorldYawRad = 0f

    private var recentHitPlaneY: Float? = null
    private var recentHitPosX = 0f
    private var recentHitPosZ = 0f

    // Flight physics state
    @Volatile private var flightPhase = FlightPhase.LANDED
    @Volatile private var enginesOn = false
    @Volatile private var throttle = SPAWN_IDLE_THROTTLE
    private var enginePower = 0f
    private var engineGlow = 0f
    private var forwardThrust = 0f
    @Volatile private var joystickX = 0f
    @Volatile private var joystickY = 0f
    @Volatile private var rotateInput = 0f

    private var offsetX = 0f
    private var offsetZ = 0f
    private var altitudeY = 0f
    private var yawRad = 0f
    private var targetYawRad = 0f
    private var velX = 0f
    private var velZ = 0f
    private var pitchRad = 0f
    private var rollRad = 0f
    private var gearDeploy = 1f
    @Volatile private var laserFlashIntensity = 0f
    @Volatile private var pendingLaserFire = false
    @Volatile private var isResettingFlight = false

    private var lastFrameNs = 0L
    private var elapsedSec = 0f
    private var lastTelemetrySentSec = 0f

    private var indicatorVisible = false
    private var indicatorDirX = 1f
    private var indicatorDirY = 0f
    private var lastIndicatorDirX = 1f

    // Scratch matrices
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val invViewMatrix = FloatArray(16)
    private val originMatrix = FloatArray(16)
    private val shadowMatrix = FloatArray(16)

    fun startOrResumeSession(activity: Activity) {
        synchronized(sessionLock) {
            if (arSession == null) {
                setPhase(ARSessionPhase.STARTING)
                try {
                    val installStatus = ArCoreApk.getInstance().requestInstall(activity, !installRequested)
                    if (installStatus == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                        installRequested = true
                        return
                    }

                    val session = Session(activity)
                    val config = Config(session).apply {
                        planeFindingMode = Config.PlaneFindingMode.HORIZONTAL
                        updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                        focusMode = Config.FocusMode.AUTO
                    }
                    session.configure(config)
                    arSession = session
                    resetAllQrAndFlightState()
                    setPhase(ARSessionPhase.SEARCHING_QR)
                } catch (e: Exception) {
                    setPhase(ARSessionPhase.ERROR)
                    callbacks.onError(e.message ?: "Unable to initialize ARCore camera session.")
                    return
                }
            }

            try {
                arSession?.resume()
                sessionPaused = false
                if (cameraTexId >= 0) {
                    arSession?.setCameraTextureName(cameraTexId)
                }
                viewportChanged = true
            } catch (e: CameraNotAvailableException) {
                setPhase(ARSessionPhase.ERROR)
                callbacks.onError("Camera is currently unavailable. Please close other camera apps and try again.")
            } catch (e: Exception) {
                setPhase(ARSessionPhase.ERROR)
                callbacks.onError(e.message ?: "Failed to resume AR session.")
            }
        }
    }

    fun pauseSession() {
        synchronized(sessionLock) {
            sessionPaused = true
            try {
                arSession?.pause()
            } catch (_: Exception) {
            }
        }
    }

    fun stopAR() {
        synchronized(sessionLock) {
            sessionPaused = true
            clearAnchorLocked()
            try {
                arSession?.pause()
                arSession?.close()
            } catch (_: Exception) {
            }
            arSession = null
            resetAllQrAndFlightState()
            setPhase(ARSessionPhase.IDLE)
            callbacks.onSessionEnd()
        }
    }

    fun spawnAircraft() {
        synchronized(sessionLock) {
            if (sessionPhase != ARSessionPhase.QR_DETECTED || !hasValidQrPose || hasSpawnedAircraft) {
                return
            }
            hasSpawnedAircraft = true
            originWorldX = qrWorldX
            originWorldY = qrWorldY
            originWorldZ = qrWorldZ
            originWorldYawRad = qrWorldYawRad
            pendingAnchorCreation = true

            flightPhase = FlightPhase.HOVERING
            enginesOn = true
            throttle = SPAWN_IDLE_THROTTLE
            enginePower = 0.34f
            engineGlow = 0.52f
            forwardThrust = 0f
            joystickX = 0f
            joystickY = 0f
            rotateInput = 0f
            offsetX = 0f
            offsetZ = 0f
            altitudeY = QrConfig.AIRCRAFT_SPAWN_VERTICAL_OFFSET_METERS
            yawRad = 0f
            targetYawRad = 0f
            velX = 0f
            velZ = 0f
            pitchRad = 0f
            rollRad = 0f
            gearDeploy = 0f
            laserFlashIntensity = 0f
            isResettingFlight = false
            rejectedQrMessage = null

            spaceshipModel?.setLandingGearDeployment(0f)
            setPhase(ARSessionPhase.SPAWNED)
            emitTelemetry(true)
        }
    }

    override fun resetGame() {
        synchronized(sessionLock) {
            if (arSession == null) return
            resetAllQrAndFlightState()
            setPhase(ARSessionPhase.SEARCHING_QR)
            emitTelemetry(true)
        }
    }

    override fun setJoystick(vec: JoystickVector) {
        joystickX = vec.x.coerceIn(-1f, 1f)
        joystickY = vec.y.coerceIn(-1f, 1f)
    }

    override fun setThrottle(value: Float) {
        throttle = value.coerceIn(0f, 1f)
        emitTelemetry(true)
    }

    override fun setRotateDirection(rate: Float) {
        rotateInput = rate.coerceIn(-1f, 1f)
    }

    override fun toggleEngines() {
        if (sessionPhase != ARSessionPhase.SPAWNED) return
        enginesOn = !enginesOn
        if (!enginesOn && flightPhase != FlightPhase.LANDED) {
            flightPhase = FlightPhase.LANDING
        }
        emitTelemetry(true)
    }

    override fun takeOff() {
        if (sessionPhase != ARSessionPhase.SPAWNED) return
        isResettingFlight = false
        enginesOn = true
        if (throttle < 0.25f) throttle = DEFAULT_TAKEOFF_THROTTLE
        if (flightPhase == FlightPhase.LANDED || flightPhase == FlightPhase.LANDING) {
            flightPhase = FlightPhase.TAKING_OFF
        }
        emitTelemetry(true)
    }

    override fun land() {
        if (sessionPhase != ARSessionPhase.SPAWNED) return
        isResettingFlight = false
        if (flightPhase != FlightPhase.LANDED) {
            flightPhase = FlightPhase.LANDING
        }
        emitTelemetry(true)
    }

    override fun resetFlightPosition() {
        if (sessionPhase != ARSessionPhase.SPAWNED) return
        isResettingFlight = true
        joystickX = 0f
        joystickY = 0f
        rotateInput = 0f
        targetYawRad = 0f
        if (flightPhase != FlightPhase.LANDED) {
            flightPhase = FlightPhase.LANDING
        } else {
            enginesOn = false
            throttle = SPAWN_IDLE_THROTTLE
        }
        emitTelemetry(true)
    }

    override fun fireLaser() {
        if (sessionPhase != ARSessionPhase.SPAWNED) return
        pendingLaserFire = true
    }

    private fun clearAnchorLocked() {
        try {
            arAnchor?.detach()
        } catch (_: Exception) {
        }
        arAnchor = null
    }

    private fun resetAllQrAndFlightState() {
        clearAnchorLocked()
        pendingAnchorCreation = false
        hasValidQrPose = false
        hasSpawnedAircraft = false
        qrDistanceMeters = null
        rejectedQrMessage = null
        rejectedQrExpiresAtMs = 0L
        recentHitPlaneY = null

        flightPhase = FlightPhase.LANDED
        enginesOn = false
        throttle = SPAWN_IDLE_THROTTLE
        enginePower = 0f
        engineGlow = 0f
        forwardThrust = 0f
        joystickX = 0f
        joystickY = 0f
        rotateInput = 0f
        offsetX = 0f
        offsetZ = 0f
        altitudeY = 0f
        yawRad = 0f
        targetYawRad = 0f
        velX = 0f
        velZ = 0f
        pitchRad = 0f
        rollRad = 0f
        gearDeploy = 1f
        laserFlashIntensity = 0f
        pendingLaserFire = false
        isResettingFlight = false
        laserManager.clear()
        spaceshipModel?.setLandingGearDeployment(1f)

        if (indicatorVisible) {
            indicatorVisible = false
            callbacks.onOffscreenIndicator(OffscreenIndicatorState(false, 1f, 0f))
        }
        indicatorDirX = 1f
        indicatorDirY = 0f
        lastIndicatorDirX = 1f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        cameraTexId = texIds[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)

        bgProgram = GlProgramUtils.createProgram(
            BrickShaders.AR_BG_VERTEX_SHADER,
            BrickShaders.AR_BG_FRAGMENT_SHADER
        )
        bgPosLoc = GLES30.glGetAttribLocation(bgProgram, "aPosition")
        bgTexLoc = GLES30.glGetAttribLocation(bgProgram, "aTexCoord")
        bgSamplerLoc = GLES30.glGetUniformLocation(bgProgram, "uTexture")

        brickLocs = BrickShaderLocs(
            GlProgramUtils.createProgram(BrickShaders.BRICK_VERTEX_SHADER, BrickShaders.BRICK_FRAGMENT_SHADER)
        )
        thrusterLocs = ThrusterShaderLocs(
            GlProgramUtils.createProgram(BrickShaders.THRUSTER_VERTEX_SHADER, BrickShaders.THRUSTER_FRAGMENT_SHADER)
        )
        unlitLocs = UnlitShaderLocs(
            GlProgramUtils.createProgram(BrickShaders.UNLIT_VERTEX_SHADER, BrickShaders.UNLIT_FRAGMENT_SHADER)
        )

        spaceshipModel = BrickSpaceshipModel()
        originRingMesh = MeshBuilder.createRingXZ(0.068f, 0.076f, 40)

        synchronized(sessionLock) {
            arSession?.setCameraTextureName(cameraTexId)
        }
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
        viewportChanged = true
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val nowNs = System.nanoTime()
        val delta = if (lastFrameNs == 0L) 0.016f else ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
        lastFrameNs = nowNs
        elapsedSec += delta

        val nowMs = System.currentTimeMillis()
        if (rejectedQrMessage != null && nowMs > rejectedQrExpiresAtMs) {
            rejectedQrMessage = null
            emitTelemetry(true)
        }

        val session: Session
        synchronized(sessionLock) {
            val s = arSession ?: return
            if (sessionPaused) return
            session = s
        }

        if (viewportChanged) {
            viewportChanged = false
            updateDisplayRotation()
            session.setDisplayGeometry(displayRotation, viewportWidth, viewportHeight)
        }

        val frame: Frame = try {
            session.update()
        } catch (_: Exception) {
            return
        }

        // Draw camera background
        drawCameraBackground(frame)

        val camera = frame.camera
        val isTracking = camera.trackingState == TrackingState.TRACKING
        if (!isTracking) {
            lostTrackingElapsed += delta
            if (lostTrackingElapsed > 0.45f && !trackingLost) {
                trackingLost = true
                emitTelemetry(true)
            }
        } else {
            lostTrackingElapsed = 0f
            if (trackingLost) {
                trackingLost = false
                emitTelemetry(true)
            }
        }

        camera.getProjectionMatrix(projMatrix, 0, 0.02f, 60f)
        camera.getViewMatrix(viewMatrix, 0)
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invViewMatrix, 0, viewMatrix, 0)
        val camPos = floatArrayOf(invViewMatrix[12], invViewMatrix[13], invViewMatrix[14])

        val bLocs = brickLocs ?: return
        val tLocs = thrusterLocs ?: return
        val uLocs = unlitLocs ?: return

        // Searching / QR detected phase
        if ((sessionPhase == ARSessionPhase.SEARCHING_QR || sessionPhase == ARSessionPhase.QR_DETECTED) && isTracking) {
            // Refine surface elevation using center hit test / planes
            val hitResults = frame.hitTest(viewportWidth * 0.5f, viewportHeight * 0.5f)
            for (hit in hitResults) {
                val trackable = hit.trackable
                if (trackable is Plane && trackable.type == Plane.Type.HORIZONTAL_UPWARD_FACING) {
                    val hp = hit.hitPose
                    recentHitPlaneY = hp.ty()
                    recentHitPosX = hp.tx()
                    recentHitPosZ = hp.tz()
                    break
                }
            }

            if (nowMs - lastQrScanMs >= QR_SCAN_INTERVAL_MS && qrScanInFlight.compareAndSet(false, true)) {
                lastQrScanMs = nowMs
                scanFrameForQrCode(frame)
            }

            if (hasValidQrPose) {
                qrIndicator.draw(
                    viewProjMatrix = viewProjMatrix,
                    worldX = qrWorldX,
                    worldY = qrWorldY,
                    worldZ = qrWorldZ,
                    yawRad = qrWorldYawRad,
                    elapsedSec = elapsedSec,
                    unlitProgram = uLocs.program,
                    mvpLoc = uLocs.mvpLoc,
                    colorLoc = uLocs.colorLoc,
                    posLoc = uLocs.posLoc,
                    uvLoc = uLocs.uvLoc
                )
            }
        }

        // Spawned phase: anchor sync + physics + render ship & lasers
        if (sessionPhase == ARSessionPhase.SPAWNED) {
            if (pendingAnchorCreation) {
                pendingAnchorCreation = false
                try {
                    val pose = Pose.makeTranslation(originWorldX, originWorldY, originWorldZ)
                    val newAnchor = session.createAnchor(pose)
                    clearAnchorLocked()
                    arAnchor = newAnchor
                    emitTelemetry(true)
                } catch (_: Exception) {
                }
            }

            val anchor = arAnchor
            if (anchor != null && anchor.trackingState == TrackingState.TRACKING) {
                val ap = anchor.pose
                originWorldX = ap.tx()
                originWorldY = ap.ty()
                originWorldZ = ap.tz()
            }

            updateFlightPhysics(delta, elapsedSec)

            // Draw home origin ring
            Matrix.setIdentityM(originMatrix, 0)
            Matrix.translateM(originMatrix, 0, originWorldX, originWorldY + 0.0015f, originWorldZ)
            Matrix.rotateM(originMatrix, 0, Math.toDegrees(originWorldYawRad.toDouble()).toFloat(), 0f, 1f, 0f)
            val ringMvp = FloatArray(16)
            Matrix.multiplyMM(ringMvp, 0, viewProjMatrix, 0, originMatrix, 0)
            GLES30.glUseProgram(uLocs.program)
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            GLES30.glDisable(GLES30.GL_CULL_FACE)
            GLES30.glUniformMatrix4fv(uLocs.mvpLoc, 1, false, ringMvp, 0)
            GLES30.glUniform4f(uLocs.colorLoc, 0.220f, 0.741f, 0.973f, 0.45f)
            originRingMesh?.draw(uLocs.posLoc, -1, uLocs.uvLoc)
            GLES30.glDepthMask(true)
            GLES30.glEnable(GLES30.GL_CULL_FACE)

            val ship = spaceshipModel
            if (ship != null) {
                // Contact shadow in placementOriginGroup space
                Matrix.setIdentityM(originMatrix, 0)
                Matrix.translateM(originMatrix, 0, originWorldX, originWorldY, originWorldZ)
                Matrix.rotateM(originMatrix, 0, Math.toDegrees(originWorldYawRad.toDouble()).toFloat(), 0f, 1f, 0f)

                System.arraycopy(originMatrix, 0, shadowMatrix, 0, 16)
                Matrix.translateM(shadowMatrix, 0, offsetX, 0.002f, offsetZ)
                val heightRatio = (altitudeY / 1.1f).coerceIn(0f, 1f)
                val sScale = 1f + heightRatio * 0.65f
                Matrix.scaleM(shadowMatrix, 0, sScale, 1f, sScale)
                val sOpacity = lerp(0.72f, 0.20f, heightRatio)
                ship.drawContactShadow(viewProjMatrix, shadowMatrix, sOpacity, bLocs)

                // Position spaceship root relative to origin
                val hoverBob = if (flightPhase == FlightPhase.HOVERING) sin(elapsedSec * 2.8f) * 0.012f else 0f
                val shipLocalY = ship.groundRestOffsetY + max(0f, altitudeY + hoverBob)

                val shipWorldMatrix = FloatArray(16)
                System.arraycopy(originMatrix, 0, shipWorldMatrix, 0, 16)
                Matrix.translateM(shipWorldMatrix, 0, offsetX, shipLocalY, offsetZ)
                Matrix.rotateM(shipWorldMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
                Matrix.rotateM(shipWorldMatrix, 0, Math.toDegrees(pitchRad.toDouble()).toFloat(), 1f, 0f, 0f)
                Matrix.rotateM(shipWorldMatrix, 0, Math.toDegrees(rollRad.toDouble()).toFloat(), 0f, 0f, 1f)

                ship.setLandingGearDeployment(gearDeploy)
                ship.updateEffects(elapsedSec, enginePower, laserFlashIntensity, engineGlow, forwardThrust)

                // Update world matrices from shipWorldMatrix so muzzle anchor is exact
                ship.root.setPosition(0f, 0f, 0f)
                ship.root.setRotationDeg(0f, 0f, 0f)
                ship.root.updateWorldMatrices(shipWorldMatrix)

                if (pendingLaserFire) {
                    pendingLaserFire = false
                    laserFlashIntensity = 1.0f
                    ship.cannonMuzzleAnchor?.let { muzzle ->
                        laserManager.fireFromMuzzleWorld(muzzle.worldMatrix, speed = 3.4f, maxAge = 1.5f)
                    }
                }

                val shipViewProj = FloatArray(16)
                Matrix.multiplyMM(shipViewProj, 0, viewProjMatrix, 0, shipWorldMatrix, 0)
                // Draw using shipWorldMatrix as root parent by temporarily resetting root transform and passing viewProj * shipWorld
                // Wait: brick shaders compute worldPos = uModelMatrix * pos, so pass viewProjMatrix and let root hold shipWorld!
                // Even cleaner: compute ship's world coordinates by passing shipWorldMatrix into updateWorldMatrices
                drawShipWithParent(ship, shipWorldMatrix, viewProjMatrix, camPos, bLocs, tLocs, uLocs)

                laserManager.draw(viewProjMatrix, uLocs.program, uLocs.mvpLoc, uLocs.colorLoc, uLocs.posLoc, uLocs.uvLoc)
                updateOffscreenIndicator(delta, shipWorldMatrix[12], shipWorldMatrix[13], shipWorldMatrix[14])
            }
        } else if (indicatorVisible) {
            indicatorVisible = false
            callbacks.onOffscreenIndicator(OffscreenIndicatorState(false, 1f, 0f))
        }

        if (elapsedSec - lastTelemetrySentSec > 0.08f) {
            emitTelemetry(false)
        }
    }

    private fun drawShipWithParent(
        ship: BrickSpaceshipModel,
        parentWorldMatrix: FloatArray,
        viewProj: FloatArray,
        camPos: FloatArray,
        bLocs: BrickShaderLocs,
        tLocs: ThrusterShaderLocs,
        uLocs: UnlitShaderLocs
    ) {
        // Since BrickSpaceshipModel.draw calls root.updateWorldMatrices(null), we temporarily set ship.root position/rot or
        // let's pass a helper on BrickSpaceshipModel? Even simpler: let's add parentWorldMatrix support or compute local transform!
        // Here parentWorldMatrix = T(origin) * R(originYaw) * T(offset) * R(yaw, pitch, roll), which decomposes cleanly or we can
        // add a drawWithParent method to BrickSpaceshipModel! Let's call a clean method on BrickSpaceshipModel.
        // Wait: let's add `rootWorldTransform` or use `drawWithRootMatrix` — I'll update BrickSpaceshipModel cleanly in the next step!
        ship.drawWithRootMatrix(parentWorldMatrix, viewProj, camPos, bLocs, tLocs, uLocs)
    }

    private fun drawCameraBackground(frame: Frame) {
        if (frame.hasDisplayGeometryChanged()) {
            frame.transformCoordinates2d(
                Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                quadCoordsBuf,
                Coordinates2d.TEXTURE_NORMALIZED,
                quadTexBuf
            )
        }
        if (quadTexBuf.limit() == 0) {
            frame.transformCoordinates2d(
                Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                quadCoordsBuf,
                Coordinates2d.TEXTURE_NORMALIZED,
                quadTexBuf
            )
        }

        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(bgProgram)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexId)
        GLES30.glUniform1i(bgSamplerLoc, 0)

        quadCoordsBuf.position(0)
        GLES30.glEnableVertexAttribArray(bgPosLoc)
        GLES30.glVertexAttribPointer(bgPosLoc, 2, GLES30.GL_FLOAT, false, 0, quadCoordsBuf)

        quadTexBuf.position(0)
        GLES30.glEnableVertexAttribArray(bgTexLoc)
        GLES30.glVertexAttribPointer(bgTexLoc, 2, GLES30.GL_FLOAT, false, 0, quadTexBuf)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(bgPosLoc)
        GLES30.glDisableVertexAttribArray(bgTexLoc)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun scanFrameForQrCode(frame: Frame) {
        val image = try {
            frame.acquireCameraImage()
        } catch (_: Exception) {
            qrScanInFlight.set(false)
            return
        }

        val width: Int
        val height: Int
        val nv21Bytes: ByteArray
        val camToWorld = FloatArray(16)
        val fx: Float
        val fy: Float
        val cx: Float
        val cy: Float

        try {
            width = image.width
            height = image.height
            val yPlane = image.planes[0]
            val yBuf = yPlane.buffer
            val rowStride = yPlane.rowStride
            val pixelStride = yPlane.pixelStride

            nv21Bytes = ByteArray(width * height * 3 / 2)
            if (rowStride == width && pixelStride == 1) {
                yBuf.get(nv21Bytes, 0, width * height)
            } else {
                val rowData = ByteArray(rowStride)
                for (row in 0 until height) {
                    yBuf.position(row * rowStride)
                    val copyLen = minOf(rowStride, yBuf.remaining())
                    yBuf.get(rowData, 0, copyLen)
                    val dstOffset = row * width
                    if (pixelStride == 1) {
                        System.arraycopy(rowData, 0, nv21Bytes, dstOffset, width)
                    } else {
                        for (col in 0 until width) {
                            nv21Bytes[dstOffset + col] = rowData[col * pixelStride]
                        }
                    }
                }
            }
            // Neutral chroma for grayscale Y-only QR scanning
            java.util.Arrays.fill(nv21Bytes, width * height, nv21Bytes.size, 0x80.toByte())

            val intrinsics = frame.camera.imageIntrinsics
            val focal = intrinsics.focalLength
            val principal = intrinsics.principalPoint
            fx = focal[0]
            fy = focal[1]
            cx = principal[0]
            cy = principal[1]
            frame.camera.pose.toMatrix(camToWorld, 0)
        } catch (_: Exception) {
            image.close()
            qrScanInFlight.set(false)
            return
        } finally {
            image.close()
        }

        qrScanExecutor.execute {
            try {
                val inputImage = InputImage.fromByteArray(
                    nv21Bytes,
                    width,
                    height,
                    0,
                    InputImage.IMAGE_FORMAT_NV21
                )
                barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        handleDecodedBarcodes(barcodes, fx, fy, cx, cy, camToWorld)
                    }
                    .addOnCompleteListener {
                        qrScanInFlight.set(false)
                    }
            } catch (_: Exception) {
                qrScanInFlight.set(false)
            }
        }
    }

    private fun handleDecodedBarcodes(
        barcodes: List<Barcode>,
        fx: Float,
        fy: Float,
        cx: Float,
        cy: Float,
        camToWorld: FloatArray
    ) {
        if (barcodes.isEmpty()) return
        val barcode = barcodes[0]
        val raw = barcode.rawValue ?: return

        if (raw != QrConfig.AUTHORIZED_QR_CODE_VALUE) {
            rejectedQrMessage = "Unauthorized QR code rejected. Scan \"${QrConfig.AUTHORIZED_QR_CODE_VALUE}\"."
            rejectedQrExpiresAtMs = System.currentTimeMillis() + REJECTED_QR_BANNER_MS
            emitTelemetry(true)
            return
        }

        val pts = barcode.cornerPoints ?: return
        if (pts.size < 4) return

        val estimate = QrPoseEstimator.estimateMarkerPose(
            corners = QrCornerPoints(pts[0], pts[1], pts[2], pts[3]),
            fx = fx,
            fy = fy,
            cx = cx,
            cy = cy,
            cameraToWorldMatrix = camToWorld,
            markerSizeMeters = QrConfig.QR_MARKER_SIZE_METERS
        ) ?: return

        synchronized(sessionLock) {
            if (sessionPhase != ARSessionPhase.SEARCHING_QR && sessionPhase != ARSessionPhase.QR_DETECTED) {
                return
            }

            var estY = estimate.worldY
            val hitY = recentHitPlaneY
            if (hitY != null) {
                val horizDist = hypot(estimate.worldX - recentHitPosX, estimate.worldZ - recentHitPosZ)
                val vertDiff = abs(estY - hitY)
                if (horizDist < 0.35f && vertDiff < 0.15f) {
                    estY = lerp(estY, hitY, 0.6f)
                }
            }

            rejectedQrMessage = null
            if (!hasValidQrPose) {
                qrWorldX = estimate.worldX
                qrWorldY = estY
                qrWorldZ = estimate.worldZ
                qrWorldYawRad = estimate.worldYawRad
                hasValidQrPose = true
            } else {
                qrWorldX = lerp(qrWorldX, estimate.worldX, 0.35f)
                qrWorldY = lerp(qrWorldY, estY, 0.35f)
                qrWorldZ = lerp(qrWorldZ, estimate.worldZ, 0.35f)
                qrWorldYawRad = lerpAngleRad(qrWorldYawRad, estimate.worldYawRad, 0.35f)
            }
            qrDistanceMeters = estimate.distanceMeters

            if (sessionPhase == ARSessionPhase.SEARCHING_QR) {
                setPhase(ARSessionPhase.QR_DETECTED)
            }
            emitTelemetry(true)
        }
    }

    private fun updateFlightPhysics(delta: Float, elapsed: Float) {
        val canFlyHorizontallyNow = enginesOn && flightPhase != FlightPhase.LANDED && !isResettingFlight && altitudeY > 0.04f
        val maxHorizSpeed = (0.35f + throttle * 1.15f) * 1.15f
        val forwardInputNow = if (canFlyHorizontallyNow) max(0f, -joystickY) else 0f
        val forwardVel = velX * -sin(yawRad) + velZ * -cos(yawRad)
        val forwardSpeedRatio = (forwardVel / max(maxHorizSpeed, 0.35f)).coerceIn(0f, 1f)
        val rawForwardDrive = if (canFlyHorizontallyNow) (forwardSpeedRatio * 0.65f + forwardInputNow * 0.35f).coerceIn(0f, 1f) else 0f

        val targetFlamePower: Float
        val targetEngineGlow: Float
        val targetForwardThrust: Float

        when {
            !enginesOn -> {
                targetFlamePower = 0f
                targetEngineGlow = 0f
                targetForwardThrust = 0f
            }
            flightPhase == FlightPhase.LANDED -> {
                targetFlamePower = 0f
                targetEngineGlow = 0.24f
                targetForwardThrust = 0f
            }
            flightPhase == FlightPhase.TAKING_OFF -> {
                val targetAlt = MIN_HOVER_ALTITUDE + throttle * (MAX_HOVER_ALTITUDE - MIN_HOVER_ALTITUDE)
                val liftProgress = (altitudeY / max(targetAlt, 0.08f)).coerceIn(0f, 1f)
                val climbBoost = 0.14f * (1f - liftProgress * 0.5f)
                targetForwardThrust = rawForwardDrive
                targetFlamePower = (0.18f + liftProgress * (0.16f + throttle * 0.06f) + climbBoost + targetForwardThrust.pow(0.85f) * 0.52f).coerceIn(0f, 1f)
                targetEngineGlow = (0.32f + targetFlamePower * 0.65f).coerceIn(0f, 1f)
            }
            flightPhase == FlightPhase.LANDING -> {
                val descentScale = smoothstep(0.01f, 0.12f, altitudeY)
                targetForwardThrust = rawForwardDrive * descentScale
                targetFlamePower = (0.28f + targetForwardThrust.pow(0.85f) * 0.55f) * descentScale
                targetEngineGlow = if (isResettingFlight) 0.38f * descentScale else 0.24f + 0.36f * descentScale
            }
            else -> {
                val targetAlt = MIN_HOVER_ALTITUDE + throttle * (MAX_HOVER_ALTITUDE - MIN_HOVER_ALTITUDE)
                val climbDelta = max(0f, targetAlt - altitudeY)
                val climbBoost = minOf(0.14f, climbDelta * 0.28f)
                val hoverBase = 0.28f + throttle * 0.05f
                targetForwardThrust = rawForwardDrive
                targetFlamePower = (hoverBase + targetForwardThrust.pow(0.85f) * 0.66f + climbBoost).coerceIn(0f, 1f)
                targetEngineGlow = (0.42f + targetFlamePower * 0.58f).coerceIn(0f, 1f)
            }
        }

        enginePower = damp(enginePower, targetFlamePower, 6.5f, delta)
        engineGlow = damp(engineGlow, targetEngineGlow, 6.5f, delta)
        forwardThrust = damp(forwardThrust, targetForwardThrust, 4.5f, delta)

        if (rotateInput != 0f) {
            isResettingFlight = false
            targetYawRad += rotateInput * (1.9f * 1.15f * 1.30f) * delta
        }
        yawRad = damp(yawRad, targetYawRad, 9f, delta)

        when (flightPhase) {
            FlightPhase.TAKING_OFF -> {
                val targetAlt = MIN_HOVER_ALTITUDE + throttle * (MAX_HOVER_ALTITUDE - MIN_HOVER_ALTITUDE)
                altitudeY = damp(altitudeY, targetAlt, 4.2f, delta)
                if (abs(altitudeY - targetAlt) < 0.025f) {
                    flightPhase = FlightPhase.HOVERING
                }
            }
            FlightPhase.HOVERING -> {
                val targetAlt = MIN_HOVER_ALTITUDE + throttle * (MAX_HOVER_ALTITUDE - MIN_HOVER_ALTITUDE)
                altitudeY = damp(altitudeY, targetAlt, 3.8f * 0.7f, delta)
            }
            FlightPhase.LANDING -> {
                altitudeY = damp(altitudeY, 0f, 4.6f, delta)
                if (altitudeY < 0.008f) {
                    altitudeY = 0f
                    flightPhase = FlightPhase.LANDED
                    if (isResettingFlight) {
                        enginesOn = false
                        throttle = SPAWN_IDLE_THROTTLE
                    }
                    isResettingFlight = false
                }
            }
            FlightPhase.LANDED -> {
                altitudeY = damp(altitudeY, 0f, 8f, delta)
            }
        }

        if (isResettingFlight) {
            offsetX = damp(offsetX, 0f, 5.5f, delta)
            offsetZ = damp(offsetZ, 0f, 5.5f, delta)
            velX = damp(velX, 0f, 8f, delta)
            velZ = damp(velZ, 0f, 8f, delta)
            pitchRad = damp(pitchRad, 0f, 8f, delta)
            rollRad = damp(rollRad, 0f, 8f, delta)

            if (hypot(offsetX, offsetZ) < 0.01f && abs(yawRad) < 0.02f && flightPhase == FlightPhase.LANDED) {
                offsetX = 0f
                offsetZ = 0f
                yawRad = 0f
                targetYawRad = 0f
                isResettingFlight = false
            }
        } else {
            val canFly = enginesOn && flightPhase != FlightPhase.LANDED && altitudeY > 0.04f
            val maxSpeed = (0.35f + throttle * 1.15f) * 1.15f
            var targetVelX = 0f
            var targetVelZ = 0f

            if (canFly) {
                val forwardInput = -joystickY
                val strafeInput = joystickX
                val sinY = sin(yawRad)
                val cosY = cos(yawRad)
                val dirX = -sinY * forwardInput + cosY * strafeInput
                val dirZ = -cosY * forwardInput - sinY * strafeInput
                targetVelX = dirX * maxSpeed
                targetVelZ = dirZ * maxSpeed
            }

            velX = damp(velX, targetVelX, 6.5f, delta)
            velZ = damp(velZ, targetVelZ, 6.5f, delta)
            offsetX += velX * delta
            offsetZ += velZ * delta

            val dist = hypot(offsetX, offsetZ)
            if (dist > MAX_FLIGHT_RADIUS_METERS) {
                val scale = MAX_FLIGHT_RADIUS_METERS / dist
                offsetX *= scale
                offsetZ *= scale
            }

            val targetRoll = if (canFly) -joystickX * 0.28f - rotateInput * 0.16f else 0f
            pitchRad = damp(pitchRad, 0f, 8f, delta)
            rollRad = damp(rollRad, targetRoll, 8f, delta)
        }

        val targetGear = if (flightPhase == FlightPhase.TAKING_OFF || flightPhase == FlightPhase.HOVERING) 0f else 1f
        gearDeploy = damp(gearDeploy, targetGear, 5.2f, delta)
        laserFlashIntensity = damp(laserFlashIntensity, 0f, 14.0f, delta)
        laserManager.update(delta)
    }

    private fun updateOffscreenIndicator(delta: Float, shipX: Float, shipY: Float, shipZ: Float) {
        val shipWorld = floatArrayOf(shipX, shipY, shipZ, 1f)
        val shipCam = FloatArray(4)
        Matrix.multiplyMV(shipCam, 0, viewMatrix, 0, shipWorld, 0)

        var isOffscreen = indicatorVisible
        if (shipCam[2] < -0.05f) {
            val clip = FloatArray(4)
            Matrix.multiplyMV(clip, 0, viewProjMatrix, 0, shipWorld, 0)
            val w = if (abs(clip[3]) > 1e-5f) clip[3] else 1e-5f
            val absX = abs(clip[0] / w)
            val absY = abs(clip[1] / w)
            isOffscreen = if (!indicatorVisible) {
                absX > 0.96f || absY > 0.92f
            } else {
                shipCam[2] >= -0.08f || absX > 0.84f || absY > 0.80f
            }
        } else {
            isOffscreen = true
        }

        if (!isOffscreen) {
            if (indicatorVisible) {
                indicatorVisible = false
                callbacks.onOffscreenIndicator(OffscreenIndicatorState(false, indicatorDirX, indicatorDirY))
            }
            return
        }

        val fx = projMatrix[0].takeIf { it != 0f } ?: 1f
        val fy = projMatrix[5].takeIf { it != 0f } ?: 1f
        var dx = shipCam[0] * fx
        var dy = -shipCam[1] * fy
        val len = hypot(dx, dy)
        if (len < 1e-4f) {
            dx = if (lastIndicatorDirX != 0f) lastIndicatorDirX else 1f
            dy = 0f
        } else {
            dx /= len
            dy /= len
            if (abs(dx) > 0.08f) lastIndicatorDirX = sign(dx)
        }

        if (!indicatorVisible) {
            indicatorDirX = dx
            indicatorDirY = dy
            indicatorVisible = true
        } else {
            indicatorDirX = damp(indicatorDirX, dx, 18f, delta)
            indicatorDirY = damp(indicatorDirY, dy, 18f, delta)
            val sLen = hypot(indicatorDirX, indicatorDirY)
            if (sLen > 1e-4f) {
                indicatorDirX /= sLen
                indicatorDirY /= sLen
            }
        }

        callbacks.onOffscreenIndicator(OffscreenIndicatorState(true, indicatorDirX, indicatorDirY))
    }

    private fun updateDisplayRotation() {
        displayRotation = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.display?.rotation ?: Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
            }
        } catch (_: Exception) {
            Surface.ROTATION_0
        }
    }

    private fun setPhase(phase: ARSessionPhase) {
        sessionPhase = phase
        callbacks.onPhaseChange(phase)
    }

    private fun emitTelemetry(force: Boolean) {
        if (!force && elapsedSec - lastTelemetrySentSec < 0.08f) return
        lastTelemetrySentSec = elapsedSec
        val deg = Math.toDegrees(yawRad.toDouble())
        val normalizedYaw = (((deg % 360.0) + 540.0) % 360.0) - 180.0
        callbacks.onTelemetry(
            FlightTelemetry(
                phase = flightPhase,
                enginesOn = enginesOn,
                throttle = throttle,
                altitude = max(0f, altitudeY),
                offsetX = offsetX,
                offsetZ = offsetZ,
                yawDeg = kotlin.math.round(normalizedYaw).toInt(),
                speed = hypot(velX, velZ),
                gearDeployed = gearDeploy > 0.5f,
                trackingLost = trackingLost,
                anchorMode = if (arAnchor != null) AnchorMode.XR_ANCHOR else AnchorMode.LOCAL_SPACE,
                qrCameraAccessAvailable = true,
                qrDistanceMeters = qrDistanceMeters,
                rejectedQrMessage = rejectedQrMessage
            )
        )
    }

    fun dispose() {
        stopAR()
        qrScanExecutor.shutdownNow()
        barcodeScanner.close()
        spaceshipModel?.release()
        originRingMesh?.release()
        qrIndicator.release()
        laserManager.release()
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun damp(a: Float, b: Float, lambda: Float, dt: Float): Float =
        lerp(a, b, 1f - exp(-lambda * dt))

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun lerpAngleRad(from: Float, to: Float, alpha: Float): Float {
        var diff = ((to - from + PI.toFloat()) % (PI.toFloat() * 2f)) - PI.toFloat()
        if (diff < -PI.toFloat()) diff += PI.toFloat() * 2f
        return from + diff * alpha
    }
}
