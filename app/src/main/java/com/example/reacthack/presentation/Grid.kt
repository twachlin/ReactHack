package com.example.reacthack.presentation

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.reacthack.data.capture.Phase
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import com.example.reacthack.ui.theme.ReactHackTheme
import kotlin.random.Random
import kotlinx.coroutines.delay

private fun Config.cell(w: Float, h: Float) = minOf(w * width / columns, h * height / rows) / 100

private fun Config.point(i: Int, w: Float, h: Float) = center(i).let { Offset(it.x * w, it.y * h) }

@Composable
fun Board(
    config: Config,
    active: Int?,
    modifier: Modifier,
    calibration: Boolean,
    tap: (Int) -> Unit,
) {
    val c = config
    val accent = MaterialTheme.colorScheme.primary
    val onTap by rememberUpdatedState(tap)
    Canvas(
        modifier.background(Color(0xff10131c)).pointerInput(c) {
            detectTapGestures(
                onPress = { pos ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val radius = c.cell(w, h) * (100 - c.gap) / 200
                    val index =
                        (0 until c.rows * c.columns).firstOrNull {
                            (pos - c.point(it, w, h)).getDistance() < radius
                        }
                    onTap(index ?: -1)
                }
            )
        }
    ) {
        val w = size.width
        val h = size.height
        val cell = c.cell(w, h)
        if (calibration)
            drawRect(
                accent,
                Offset(w * c.left / 100, h * c.top / 100),
                Size(w * c.width / 100, h * c.height / 100),
                style = Stroke(1.dp.toPx()),
            )
        repeat(c.rows * c.columns) { i ->
            val p = c.point(i, w, h)
            drawCircle(
                if (active == i) Color(c.color or 0xff000000.toInt()) else Color(0xff373b48),
                cell * (100 - c.gap) / 200,
                p,
            )
            if (calibration) {
                val side = cell * c.sample / 100
                drawRect(
                    Color.White,
                    p - Offset(side / 2, side / 2),
                    Size(side, side),
                    style = Stroke(1.dp.toPx()),
                )
            }
        }
    }
}

@Composable
fun Lab(
    ui: Dashboard,
    exit: () -> Unit,
    stop: () -> Unit,
    automate: () -> Unit = {},
    accessibility: () -> Unit = {},
) {
    val auto = ui.mode == Mode.Auto && ui.phase == Phase.Active && ui.localLab
    val status =
        when (val phase = ui.phase) {
            Phase.Idle ->
                if (ui.connected) "Manual · listo para automatizar"
                else "Manual · falta habilitar Accesibilidad"
            Phase.Starting,
            Phase.Consent -> "Esperando autorización de captura…"
            is Phase.Failed -> phase.reason
            Phase.Active ->
                when {
                    auto ->
                        "Automático · ${ui.stats.requested} enviados · ${ui.stats.blocked} bloqueados"
                    ui.mode == Mode.Auto -> "Destino externo · sin toques en el laboratorio"
                    else -> "Solo análisis · detené la captura para automatizar"
                }
        }
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    val c = ui.config
    var active by remember { mutableStateOf<Int?>(null) }
    var round by remember { mutableStateOf(0) }
    var missed by remember { mutableStateOf(0) }
    var wrong by remember { mutableStateOf(0) }
    var elapsed by remember { mutableStateOf<Long?>(null) }
    var start by remember { mutableStateOf(0L) }
    var playing by remember { mutableStateOf(true) }
    LaunchedEffect(auto) {
        if (auto) {
            playing = true
            round = 0
            missed = 0
            wrong = 0
            elapsed = null
        }
    }
    LaunchedEffect(playing, round, c, resumed, ui.phase) {
        active = null
        if (!playing || !resumed || ui.phase == Phase.Starting || ui.phase == Phase.Consent)
            return@LaunchedEffect
        delay(Random.nextLong(650, 1500))
        val id = Random.nextInt(c.rows * c.columns)
        start = SystemClock.elapsedRealtimeNanos()
        active = id
        delay(3000)
        missed++
        round++
    }
    Box(Modifier.fillMaxSize()) {
        Board(c, active, Modifier.fillMaxSize(), false) { i ->
            if (i == active && playing) {
                elapsed = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000
                active = null
                round++
            } else wrong++
        }
        Column(Modifier.systemBarsPadding().padding(16.dp)) {
            Text("Laboratorio   /   Ronda ${round+1}", style = MaterialTheme.typography.titleLarge)
            Text(status, color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp)
            Text("Aciertos ${round-missed}   Errores $wrong   Sin toque $missed", fontSize = 13.sp)
            Text(
                "Activación → toque    ${elapsed ?: "—"} ms",
                color = MaterialTheme.colorScheme.primary,
            )
            if (auto)
                Text(
                    ui.stats.lastBlockMeanMs?.let {
                        "Bloque ${ui.stats.finishedBlocks} · 5 envíos · %.2f ms".format(it)
                    } ?: "Recepción → solicitud · ${ui.stats.inBlock}/5",
                    fontSize = 12.sp,
                )
            if (ui.running)
                Text(
                    "Detección  ${ui.stats.live?.plus(1) ?: "—"}    ·    ${ui.stats.processed} fps"
                )
        }
        if (auto && ui.stats.lastBlock != null)
            Text(
                "Último bloqueo · ${ui.stats.lastBlock.label()}",
                Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 78.dp),
                fontSize = 12.sp,
            )
        Column(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!ui.running) {
                AutomationButton(ui, automate, accessibility, Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                TextButton(onClick = exit) { Text("Salir") }
                TextButton(onClick = { playing = !playing }) {
                    Text(if (playing) "Pausar" else "Seguir")
                }
                if (ui.running) Button(onClick = stop) { Text("Detener") }
            }
        }
    }
}

@Preview(widthDp = 380, heightDp = 760)
@Composable
private fun LabPreview() = ReactHackTheme { Lab(Dashboard(), {}, {}) }

@Preview(widthDp = 190, heightDp = 380)
@Composable
private fun BoardPreview() = ReactHackTheme { Board(Config(), 4, Modifier.fillMaxSize(), true) {} }
