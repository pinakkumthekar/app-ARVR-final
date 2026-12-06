package com.example.model

enum class XRSupportStatus {
    CHECKING,
    SUPPORTED,
    UNSUPPORTED,
    INSECURE
}

data class XRSupportInfo(
    val status: XRSupportStatus,
    val headline: String,
    val detail: String,
    val recommendations: List<String> = emptyList()
)

enum class ARSessionPhase {
    IDLE,
    STARTING,
    SEARCHING_QR,
    QR_DETECTED,
    SPAWNED,
    ERROR
}

enum class FlightPhase {
    LANDED,
    TAKING_OFF,
    HOVERING,
    LANDING
}

enum class AnchorMode {
    XR_ANCHOR,
    LOCAL_SPACE
}

data class FlightTelemetry(
    val phase: FlightPhase = FlightPhase.LANDED,
    val enginesOn: Boolean = false,
    val throttle: Float = 0.05f,
    val altitude: Float = 0f,
    val offsetX: Float = 0f,
    val offsetZ: Float = 0f,
    val yawDeg: Int = 0,
    val speed: Float = 0f,
    val gearDeployed: Boolean = true,
    val trackingLost: Boolean = false,
    val anchorMode: AnchorMode = AnchorMode.LOCAL_SPACE,
    val qrCameraAccessAvailable: Boolean = true,
    val qrDistanceMeters: Float? = null,
    val rejectedQrMessage: String? = null
)

data class JoystickVector(
    val x: Float = 0f,
    val y: Float = 0f
)

data class OffscreenIndicatorState(
    val visible: Boolean = false,
    val dirX: Float = 1f,
    val dirY: Float = 0f
)
