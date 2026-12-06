package com.example

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ar.ArControllerCallbacks
import com.example.ar.ArSpaceshipController
import com.example.ar.ArSupportChecker
import com.example.input.FlightActionCommand
import com.example.input.FlightInputManager
import com.example.model.ARSessionPhase
import com.example.model.FlightTelemetry
import com.example.model.JoystickVector
import com.example.model.OffscreenIndicatorState
import com.example.model.XRSupportInfo
import com.example.model.XRSupportStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BrickShipViewModel(application: Application) : AndroidViewModel(application) {

    private val _supportInfo = MutableStateFlow(
        XRSupportInfo(
            status = XRSupportStatus.CHECKING,
            headline = "Checking ARCore support...",
            detail = "Verifying camera and immersive spatial tracking availability."
        )
    )
    val supportInfo: StateFlow<XRSupportInfo> = _supportInfo.asStateFlow()

    private val _arPhase = MutableStateFlow(ARSessionPhase.IDLE)
    val arPhase: StateFlow<ARSessionPhase> = _arPhase.asStateFlow()

    private val _telemetry = MutableStateFlow(FlightTelemetry())
    val telemetry: StateFlow<FlightTelemetry> = _telemetry.asStateFlow()

    private val _offscreenIndicator = MutableStateFlow(OffscreenIndicatorState())
    val offscreenIndicator: StateFlow<OffscreenIndicatorState> = _offscreenIndicator.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _showLandscapeTip = MutableStateFlow(false)
    val showLandscapeTip: StateFlow<Boolean> = _showLandscapeTip.asStateFlow()

    private var shownTipForSession = false
    private var tipDismissJob: Job? = null

    val flightInputManager = FlightInputManager()

    val arController: ArSpaceshipController = ArSpaceshipController(
        context = application,
        callbacks = object : ArControllerCallbacks {
            override fun onPhaseChange(phase: ARSessionPhase) {
                _arPhase.value = phase
                if (phase == ARSessionPhase.SEARCHING_QR && !shownTipForSession) {
                    shownTipForSession = true
                    _showLandscapeTip.value = true
                    tipDismissJob?.cancel()
                    tipDismissJob = viewModelScope.launch {
                        delay(5000)
                        _showLandscapeTip.value = false
                    }
                } else if (phase == ARSessionPhase.IDLE || phase == ARSessionPhase.ERROR) {
                    shownTipForSession = false
                    _showLandscapeTip.value = false
                    tipDismissJob?.cancel()
                }
            }

            override fun onTelemetry(telemetry: FlightTelemetry) {
                _telemetry.value = telemetry
            }

            override fun onOffscreenIndicator(state: OffscreenIndicatorState) {
                _offscreenIndicator.value = state
            }

            override fun onError(message: String) {
                _errorMessage.value = message
            }

            override fun onSessionEnd() {
                shownTipForSession = false
                _showLandscapeTip.value = false
                tipDismissJob?.cancel()
                flightInputManager.resetAxes()
                _telemetry.value = FlightTelemetry()
                _offscreenIndicator.value = OffscreenIndicatorState(false, 1f, 0f)
            }
        }
    ).also { controller ->
        flightInputManager.attachTarget(controller)
    }

    init {
        recheckSupport()
    }

    fun recheckSupport() {
        _supportInfo.value = XRSupportInfo(
            status = XRSupportStatus.CHECKING,
            headline = "Checking ARCore support...",
            detail = "Verifying camera and immersive spatial tracking availability."
        )
        viewModelScope.launch {
            _supportInfo.value = ArSupportChecker.checkARSupport(getApplication())
        }
    }

    fun startAR(activity: Activity) {
        _errorMessage.value = null
        shownTipForSession = false
        _showLandscapeTip.value = false
        arController.startOrResumeSession(activity)
    }

    fun resumeARIfActive(activity: Activity) {
        val phase = _arPhase.value
        if (phase == ARSessionPhase.STARTING ||
            phase == ARSessionPhase.SEARCHING_QR ||
            phase == ARSessionPhase.QR_DETECTED ||
            phase == ARSessionPhase.SPAWNED
        ) {
            arController.startOrResumeSession(activity)
        }
    }

    fun pauseAR() {
        arController.pauseSession()
    }

    fun exitAR() {
        shownTipForSession = false
        _showLandscapeTip.value = false
        tipDismissJob?.cancel()
        flightInputManager.resetAxes()
        arController.stopAR()
    }

    fun setCameraPermissionDeniedError(message: String) {
        _errorMessage.value = message
    }

    fun dismissLandscapeTip() {
        _showLandscapeTip.value = false
        tipDismissJob?.cancel()
    }

    fun spawnAircraft() = arController.spawnAircraft()
    fun resetGame() {
        flightInputManager.resetAxes()
        flightInputManager.dispatchAction(FlightActionCommand.RESET_GAME)
    }
    fun setJoystick(vec: JoystickVector) = flightInputManager.setMoveVector(vec)
    fun setThrottle(value: Float) = flightInputManager.setThrottle(value)
    fun takeOff() = flightInputManager.dispatchAction(FlightActionCommand.TAKE_OFF)
    fun land() = flightInputManager.dispatchAction(FlightActionCommand.LAND)
    fun toggleEngines() = flightInputManager.dispatchAction(FlightActionCommand.TOGGLE_ENGINES)
    fun setRotateRate(rate: Float) = flightInputManager.setYawRate(rate)
    fun resetFlight() {
        flightInputManager.resetAxes()
        flightInputManager.dispatchAction(FlightActionCommand.RESET_FLIGHT)
    }
    fun fireLaser() = flightInputManager.dispatchAction(FlightActionCommand.FIRE_LASER)

    override fun onCleared() {
        super.onCleared()
        flightInputManager.attachTarget(null)
        arController.dispose()
    }
}
