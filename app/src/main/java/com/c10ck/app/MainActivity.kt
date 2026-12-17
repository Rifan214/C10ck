package com.c10ck.app

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.c10ck.app.core.DeviceSensorController
import com.c10ck.app.ui.NixieClockScreen
import com.c10ck.app.ui.NixieClockViewModel
import com.c10ck.app.ui.nixie3d.TiltState
import com.c10ck.app.ui.theme.NixieClockTheme

class MainActivity : ComponentActivity() {

    private val viewModel: NixieClockViewModel by viewModels()
    private val tiltState = TiltState()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.toggleTimer(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        applyImmersiveSystemBars(resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)

        setContent {
            NixieClockTheme {
                val uiState by viewModel.uiState.collectAsState()
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(uiState.keepScreenOn) {
                    if (uiState.keepScreenOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val sensorController = DeviceSensorController(
                        context = this@MainActivity,
                        onShakeStateChanged = viewModel::onShakeStateChanged,
                        onTiltChanged = { yaw, pitch ->
                            tiltState.yaw = yaw
                            tiltState.pitch = pitch
                        }
                    )

                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> sensorController.start()
                            Lifecycle.Event.ON_PAUSE -> sensorController.stop()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        sensorController.start()
                    }
                    onDispose {
                        sensorController.stop()
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                NixieClockScreen(
                    uiState = uiState,
                    tiltState = tiltState,
                    onSelectMode = viewModel::selectMode,
                    onToggle24Hour = viewModel::toggle24Hour,
                    onTogglePulseDots = viewModel::togglePulseClockDots,
                    onToggleKeepScreenOn = viewModel::toggleKeepScreenOn,
                    onToggleStopwatch = viewModel::toggleStopwatch,
                    onLapStopwatch = viewModel::lapStopwatch,
                    onResetStopwatch = viewModel::resetStopwatch,
                    onSelectTimerPreset = viewModel::setTimerPresetSeconds,
                    onAdjustTimerSeconds = viewModel::adjustTimerSeconds,
                    onToggleTimer = { handleToggleTimerWithPermission() },
                    onResetTimer = { viewModel.resetTimer(this@MainActivity) },
                    onAddOneMinute = { viewModel.addOneMinuteToTimer(this@MainActivity) },
                    onStopAlarm = { viewModel.stopTimerAlarm(this@MainActivity) }
                )
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyImmersiveSystemBars(newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE)
    }

    private fun handleToggleTimerWithPermission() {
        val snap = viewModel.uiState.value
        val needsStart = !snap.timerRunning && !snap.timerAlarmRinging
        if (needsStart && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        viewModel.toggleTimer(this)
    }

    private fun applyImmersiveSystemBars(isLandscape: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isLandscape) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
