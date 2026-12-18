package com.example.reacthack

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reacthack.data.capture.CaptureService
import com.example.reacthack.data.capture.Phase
import com.example.reacthack.data.capture.Session
import com.example.reacthack.data.capture.screenSize
import com.example.reacthack.data.interaction.TouchService
import com.example.reacthack.domain.model.Mode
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
                if (!it && Session.mode == Mode.Auto)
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

    private fun begin(labOnly: Boolean = false) {
        val current = model.state.value
        if (labOnly && current.page != Page.Lab) return
        // A lab action must never start gestures in a previously configured external target.
        val ui =
            if (labOnly) current.copy(mode = Mode.Auto, config = current.config.copy(target = ""))
            else current
        val phase = Session.phase.value
        if (!ui.startable || (phase != Phase.Idle && phase !is Phase.Failed)) return
        val localAuto = ui.mode == Mode.Auto && ui.localLab
        if (localAuto) {
            val size = screenSize()
            val c = ui.config
            // The local board and the detector share the exact same normalized centers.
            if (
                isInMultiWindowMode ||
                    size.x >= size.y ||
                    runCatching { c.regions(size.x * c.scale / 100, size.y * c.scale / 100) }
                        .isFailure
            ) {
                Session.stop(this, "Revisá la cuadrícula y usá pantalla completa vertical.")
                return
            }
            model.navigate(Page.Lab)
        }
        Session.begin(if (localAuto) ui.config.copy(calibrated = true) else ui.config, ui.mode)
        request = Session.generation
        if (
            Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
        )
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else project()
    }

    private fun openTarget() {
        if (Session.phase.value != Phase.Active) return
        val target = Session.config.target
        if (target.isBlank() || target == packageName) return
        runCatching {
                val launch = requireNotNull(packageManager.getLaunchIntentForPackage(target))
                startActivity(launch)
            }
            .onFailure {
                Toast.makeText(
                        this,
                        "Abrí la app manualmente o revisá el paquete.",
                        Toast.LENGTH_LONG,
                    )
                    .show()
            }
    }

    private fun overlaySettings() {
        runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        "package:$packageName".toUri(),
                    )
                )
            }
            .onFailure {
                Toast.makeText(
                        this,
                        "Buscá Mostrar sobre otras apps en Ajustes.",
                        Toast.LENGTH_LONG,
                    )
                    .show()
            }
    }

    override fun onStart() {
        super.onStart()
        Session.dashboardVisible = true
    }

    override fun onStop() {
        Session.dashboardVisible = false
        super.onStop()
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
                        { begin() },
                        { Session.stop(this) },
                        { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        { begin(labOnly = true) },
                        ::openTarget,
                        ::overlaySettings,
                    ),
                    size.x.toFloat() / size.y,
                )
            }
        }
    }
}
