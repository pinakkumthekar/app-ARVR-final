package com.example.ar

import android.content.Context
import com.example.model.XRSupportInfo
import com.example.model.XRSupportStatus
import com.google.ar.core.ArCoreApk
import kotlinx.coroutines.delay

object ArSupportChecker {
    suspend fun checkARSupport(context: Context): XRSupportInfo {
        return try {
            var availability = ArCoreApk.getInstance().checkAvailability(context)
            var attempts = 0
            while (availability.isTransient && attempts < 10) {
                delay(200)
                availability = ArCoreApk.getInstance().checkAvailability(context)
                attempts++
            }

            when (availability) {
                ArCoreApk.Availability.SUPPORTED_INSTALLED -> XRSupportInfo(
                    status = XRSupportStatus.SUPPORTED,
                    headline = "ARCore Ready",
                    detail = "Your device supports immersive camera AR, spatial tracking, and world anchors.",
                    recommendations = emptyList()
                )

                ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD,
                ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED -> XRSupportInfo(
                    status = XRSupportStatus.SUPPORTED,
                    headline = "ARCore Ready (Update Needed)",
                    detail = "Google Play Services for AR will be installed or updated when you start AR.",
                    recommendations = listOf(
                        "Ensure Google Play Services for AR can be updated when prompted."
                    )
                )

                ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> XRSupportInfo(
                    status = XRSupportStatus.UNSUPPORTED,
                    headline = "Immersive AR is not supported on this device",
                    detail = "This device hardware does not support Google ARCore camera tracking and plane detection.",
                    recommendations = listOf(
                        "Run BrickShip AR on an ARCore-supported Android phone or tablet.",
                        "You can still inspect the interactive 3D brick spaceship above."
                    )
                )

                else -> XRSupportInfo(
                    status = XRSupportStatus.UNSUPPORTED,
                    headline = "ARCore availability could not be verified",
                    detail = "Unable to confirm Google Play Services for AR status right now.",
                    recommendations = listOf(
                        "Check Google Play Services for AR and tap Re-check."
                    )
                )
            }
        } catch (e: Exception) {
            XRSupportInfo(
                status = XRSupportStatus.UNSUPPORTED,
                headline = "ARCore check failed",
                detail = e.message ?: "Unable to query device ARCore capabilities.",
                recommendations = listOf(
                    "Verify camera permissions and Google Play Services for AR."
                )
            )
        }
    }
}
