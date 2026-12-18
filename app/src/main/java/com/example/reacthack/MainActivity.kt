package com.example.reacthack

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reacthack.data.capture.CaptureService
import com.example.reacthack.data.capture.Phase
import com.example.reacthack.data.capture.Session
import com.example.reacthack.data.capture.screenSize
import com.example.reacthack.data.interaction.TouchService
import com.example.reacthack.presentation.Actions
import com.example.reacthack.presentation.DashboardModel
import com.example.reacthack.presentation.DashboardScreen
import com.example.reacthack.presentation.Page
import com.example.reacthack.ui.theme.ReactHackTheme

class MainActivity : ComponentActivity() {
    private val model by viewModels<DashboardModel>()
    private var request = -1L
    private val consent =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (request != Session.generation || Session.phase.value != Phase.Consent)
                return@registerForActivityResult
            if (it.resultCode != RESULT_OK || it.data == null) {
                Session.stop(this, "Captura no autorizada")
            } else {
                Session.phase.value = Phase.Starting
                runCatching {
                        startForegroundService(
                            Intent(this, CaptureService::class.java)
                                .putExtra("grant", it.data)
                                .putExtra("id", request)
                        )
                    }
                    .onFailure { Session.stop(this, "No se pudo iniciar el servicio") }
            }
        }
    private val notifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (request == Session.generation && Session.phase.value == Phase.Consent) {
                if (!it && Session.mode == com.example.reacthack.domain.model.Mode.Auto)
                    Session.stop(
                        this,
                        "Habilitá las notificaciones para poder detener la automatización.",
                    )
                else project()
            }
        }

    private fun project() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        consent.launch(
            if (Build.VERSION.SDK_INT >= 34)
                manager.createScreenCaptureIntent(
                    MediaProjectionConfig.createConfigForDefaultDisplay()
                )
            else manager.createScreenCaptureIntent()
        )
    }

    private fun begin() {
        val ui = model.state.value
        val phase = Session.phase.value
        if (!ui.startable || (phase != Phase.Idle && phase !is Phase.Failed)) return
        Session.begin(ui.config, ui.mode)
        request = Session.generation
        if (
            Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        )
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else project()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        TouchService.labVisible =
            hasFocus && model.state.value.page == Page.Lab && !isInMultiWindowMode
    }

    override fun onPause() {
        TouchService.labVisible = false
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("request", request)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        request = savedInstanceState?.getLong("request") ?: -1
        enableEdgeToEdge()
        setContent {
            ReactHackTheme {
                val ui = model.state.collectAsStateWithLifecycle().value
                DisposableEffect(ui.page) {
                    TouchService.labVisible =
                        ui.page == Page.Lab && hasWindowFocus() && !isInMultiWindowMode
                    onDispose { TouchService.labVisible = false }
                }
                val size = screenSize()
                DashboardScreen(
                    ui,
                    Actions(
                        model::navigate,
                        model::mode,
                        model::edit,
                        { model.save(size.x, size.y) },
                        ::begin,
                        { Session.stop(this) },
                        { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    ),
                    size.x.toFloat() / size.y,
                )
            }
        }
    }
}
