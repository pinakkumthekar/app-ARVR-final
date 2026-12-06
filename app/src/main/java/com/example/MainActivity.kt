package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ar.ArCameraGlView
import com.example.model.ARSessionPhase
import com.example.ui.screens.ARFlightHUD
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.BrickColors
import com.example.ui.theme.BrickShipTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            BrickShipTheme {
                val vm: BrickShipViewModel = viewModel()
                val supportInfo by vm.supportInfo.collectAsStateWithLifecycle()
                val arPhase by vm.arPhase.collectAsStateWithLifecycle()
                val telemetry by vm.telemetry.collectAsStateWithLifecycle()
                val offscreenIndicator by vm.offscreenIndicator.collectAsStateWithLifecycle()
                val errorMessage by vm.errorMessage.collectAsStateWithLifecycle()
                val showLandscapeTip by vm.showLandscapeTip.collectAsStateWithLifecycle()

                val inARView = arPhase == ARSessionPhase.SEARCHING_QR ||
                    arPhase == ARSessionPhase.QR_DETECTED ||
                    arPhase == ARSessionPhase.SPAWNED

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        vm.startAR(this)
                    } else {
                        vm.setCameraPermissionDeniedError(
                            getString(R.string.camera_permission_denied)
                        )
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> vm.resumeARIfActive(this@MainActivity)
                            Lifecycle.Event.ON_PAUSE -> vm.pauseAR()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                BackHandler(enabled = inARView) {
                    vm.exitAR()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BrickColors.Bg)
                ) {
                    if (!inARView) {
                        WelcomeScreen(
                            supportInfo = supportInfo,
                            isStarting = arPhase == ARSessionPhase.STARTING,
                            errorMessage = errorMessage,
                            onStartAR = {
                                val granted = ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    vm.startAR(this@MainActivity)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            onRecheckSupport = { vm.recheckSupport() }
                        )
                    } else {
                        ArCameraGlView(
                            controller = vm.arController,
                            modifier = Modifier.fillMaxSize()
                        )
                        ARFlightHUD(
                            phase = arPhase,
                            telemetry = telemetry,
                            offscreenIndicator = offscreenIndicator,
                            errorMessage = errorMessage,
                            showLandscapeTip = showLandscapeTip,
                            onDismissLandscapeTip = vm::dismissLandscapeTip,
                            onSpawnAircraft = vm::spawnAircraft,
                            onResetGame = vm::resetGame,
                            onJoystickChange = vm::setJoystick,
                            onThrottleChange = vm::setThrottle,
                            onTakeOff = vm::takeOff,
                            onLand = vm::land,
                            onToggleEngines = vm::toggleEngines,
                            onRotateRate = vm::setRotateRate,
                            onResetFlight = vm::resetFlight,
                            onFireLaser = vm::fireLaser,
                            onExitAR = vm::exitAR
                        )
                    }
                }
            }
        }
    }
}
