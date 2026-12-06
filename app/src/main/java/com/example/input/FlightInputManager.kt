package com.example.input

import com.example.model.JoystickVector
import kotlin.math.abs
import kotlin.math.sign

enum class FlightActionCommand {
    TAKE_OFF,
    LAND,
    TOGGLE_ENGINES,
    FIRE_LASER,
    RESET_FLIGHT,
    RESET_GAME
}

interface FlightControlTarget {
    fun setJoystick(vec: JoystickVector)
    fun setRotateDirection(rate: Float)
    fun setThrottle(value: Float)
    fun takeOff()
    fun land()
    fun toggleEngines()
    fun fireLaser()
    fun resetFlightPosition()
    fun resetGame()
}

data class FlightInputAxes(
    var moveX: Float = 0f,
    var moveY: Float = 0f,
    var yawRate: Float = 0f,
    var throttle: Float = 0.05f
)

private fun clampUnit(value: Float): Float {
    if (!value.isFinite()) return 0f
    return value.coerceIn(-1f, 1f)
}

private fun clampZeroOne(value: Float): Float {
    if (!value.isFinite()) return 0f
    return value.coerceIn(0f, 1f)
}

fun applyAxisDeadzone(value: Float, deadzone: Float = 0.06f): Float {
    val clamped = clampUnit(value)
    val absVal = abs(clamped)
    if (absVal <= deadzone) return 0f
    return sign(clamped) * ((absVal - deadzone) / (1f - deadzone))
}

class FlightInputManager {
    private var target: FlightControlTarget? = null
    private val axes = FlightInputAxes()

    fun attachTarget(target: FlightControlTarget?) {
        this.target = target
    }

    fun setMoveVector(vec: JoystickVector) {
        axes.moveX = clampUnit(vec.x)
        axes.moveY = clampUnit(vec.y)
        target?.setJoystick(JoystickVector(axes.moveX, axes.moveY))
    }

    fun setYawRate(rate: Float) {
        axes.yawRate = clampUnit(rate)
        target?.setRotateDirection(axes.yawRate)
    }

    fun setThrottle(value: Float) {
        axes.throttle = clampZeroOne(value)
        target?.setThrottle(axes.throttle)
    }

    fun dispatchAction(action: FlightActionCommand) {
        val t = target ?: return
        when (action) {
            FlightActionCommand.TAKE_OFF -> t.takeOff()
            FlightActionCommand.LAND -> t.land()
            FlightActionCommand.TOGGLE_ENGINES -> t.toggleEngines()
            FlightActionCommand.FIRE_LASER -> t.fireLaser()
            FlightActionCommand.RESET_FLIGHT -> t.resetFlightPosition()
            FlightActionCommand.RESET_GAME -> t.resetGame()
        }
    }

    fun resetAxes() {
        axes.moveX = 0f
        axes.moveY = 0f
        axes.yawRate = 0f
        target?.setJoystick(JoystickVector(0f, 0f))
        target?.setRotateDirection(0f)
    }
}
