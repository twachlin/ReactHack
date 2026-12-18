package com.example.reacthack.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.reacthack.data.capture.CounterStatus
import com.example.reacthack.data.capture.Phase
import com.example.reacthack.domain.automation.Dispatch
import com.example.reacthack.domain.metrics.Stats
import com.example.reacthack.domain.metrics.Summary
import com.example.reacthack.domain.model.Center
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import com.example.reacthack.ui.theme.ReactHackTheme
import kotlin.math.roundToInt

private val pages = listOf("Inicio", "Calibrar", "Ajustes", "Métricas")
private val modes = listOf("Observar", "Automatizar", "Rendimiento")
private val palette
    @Composable get() = MaterialTheme.colorScheme

class Actions(
    val go: (Page) -> Unit = {},
    val mode: (Mode) -> Unit = {},
    val edit: (Config) -> Unit = {},
    val save: () -> Unit = {},
    val start: () -> Unit = {},
    val stop: () -> Unit = {},
    val accessibility: () -> Unit = {},
    val automateLab: () -> Unit = {},
    val openTarget: () -> Unit = {},
    val overlaySettings: () -> Unit = {},
)

@Composable
fun DashboardScreen(ui: Dashboard, a: Actions, aspect: Float) {
    BackHandler(ui.page != Page.Home) { a.go(Page.Home) }
    Surface(Modifier.fillMaxSize(), color = palette.background) {
        if (ui.page == Page.Lab) {
            Lab(ui, { a.go(Page.Home) }, a.stop, a.automateLab, a.accessibility)
            return@Surface
        }
        Column(Modifier.systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(20.dp, 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = palette.primary
                Canvas(Modifier.size(25.dp)) {
                    repeat(9) {
                        drawCircle(
                            if (it == 4) Color(0xff65e1c6) else tint,
                            size.width / 8,
                            Offset(
                                (it % 3 + .5f) * size.width / 3,
                                (it / 3 + .5f) * size.height / 3,
                            ),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "ReactHack",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (ui.running)
                    Button(
                        onClick = a.stop,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = palette.errorContainer,
                                contentColor = palette.onErrorContainer,
                            ),
                    ) {
                        Text("Detener")
                    }
                else
                    Text("LOCAL", color = palette.secondary, fontSize = 11.sp, letterSpacing = 2.sp)
            }
            var selected by remember(ui.draft.rows, ui.draft.columns) { mutableStateOf(0) }
            if (ui.page == Page.Grid) {
                CalibrationPreviewPanel(ui.draft, selected, aspect, ui.stats.live) { selected = it }
            }
            key(ui.page) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(18.dp, 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (ui.page != Page.Home && ui.page != Page.Grid)
                        Text(pages[ui.page.ordinal], fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    if (ui.page == Page.Settings || ui.page == Page.Grid) {
                        if (ui.running)
                            Text("Detené la sesión para guardar cambios.", color = palette.primary)
                        if (ui.page == Page.Grid)
                            Calibration(ui.draft, a.edit, selected, !ui.running && !ui.busy)
                        else Settings(ui.draft, a.edit)
                    } else if (ui.page == Page.Stats) Diagnostics(ui.stats) else Home(ui, a)
                    Spacer(Modifier.height(6.dp))
                }
            }
            if (ui.page == Page.Settings || ui.page == Page.Grid) {
                ui.message?.let {
                    Text(it, Modifier.padding(horizontal = 20.dp), color = palette.secondary)
                }
                Button(
                    a.save,
                    Modifier.fillMaxWidth().padding(18.dp, 6.dp),
                    enabled = !ui.running && !ui.busy,
                ) {
                    Text(if (ui.page == Page.Grid) "Guardar calibración" else "Guardar ajustes")
                }
            }
            HorizontalDivider(color = palette.surfaceVariant)
            Row(Modifier.fillMaxWidth().background(palette.surface).padding(vertical = 6.dp)) {
                pages.forEachIndexed { i, label ->
                    val selected = ui.page.ordinal == i
                    TextButton(
                        { a.go(Page.entries[i]) },
                        Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(22.dp, 3.dp)
                                    .background(
                                        if (selected) palette.primary else Color.Transparent,
                                        CircleShape,
                                    )
                            )
                            Text(
                                label,
                                color = if (selected) palette.primary else palette.onSurfaceVariant,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(palette.surface, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun Detail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = palette.onSurfaceVariant, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
internal fun AutomationButton(
    ui: Dashboard,
    start: () -> Unit,
    accessibility: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var explain by remember(ui.connected) { mutableStateOf(false) }
    Button(
        onClick = { if (ui.connected) start() else explain = true },
        modifier = modifier,
        enabled = !ui.busy,
    ) {
        Text("Activar automatización")
    }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false },
            title = { Text("Habilitá ReactHack en Accesibilidad") },
            text = {
                Text(
                    "Para enviar toques, ReactHack necesita comprobar la ventana activa y realizar gestos. No guarda imágenes.\n\n1. Abrí Accesibilidad y buscá Aplicaciones instaladas o Servicios descargados.\n2. Seleccioná ReactHack y activá el servicio.\n3. Volvé y pulsá Activar automatización para autorizar la captura."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        explain = false
                        accessibility()
                    }
                ) {
                    Text("Abrir Accesibilidad")
                }
            },
            dismissButton = { TextButton(onClick = { explain = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Home(ui: Dashboard, a: Actions) {
    val active = ui.phase == Phase.Active
    val status =
        when (ui.phase) {
            Phase.Idle -> "En espera"
            Phase.Starting -> "Iniciando"
            Phase.Consent -> "Solicitando acceso"
            Phase.Active -> modes[ui.mode.ordinal]
            is Phase.Failed -> "Sesión detenida"
        }
    Column(
        Modifier.fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(Color(0xff332c55), Color(0xff1a2134))),
                RoundedCornerShape(24.dp),
            )
            .padding(20.dp)
    ) {
        Text("ESTADO DE SESIÓN", fontSize = 11.sp, letterSpacing = 1.6.sp, color = palette.primary)
        Text(status, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(
                    "Captura" to (if (active) "${ui.stats.fps} fps" else "—"),
                    "Análisis" to (if (active) "${ui.stats.processed} fps" else "—"),
                    "Región" to (ui.stats.live?.plus(1)?.toString() ?: "—"),
                )
                .forEach { (label, value) ->
                    Column {
                        Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text(label, fontSize = 13.sp, color = palette.onSurfaceVariant)
                    }
                }
        }
    }
    if (ui.phase is Phase.Failed) Text(ui.phase.reason, color = palette.error)
    ui.message?.let { Text(it, color = palette.secondary) }
    Column {
        Text("Modo de sesión", fontWeight = FontWeight.Bold)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            modes.forEachIndexed { i, label ->
                FilterChip(
                    ui.mode.ordinal == i,
                    { a.mode(Mode.entries[i]) },
                    label = { Text(label, fontSize = 12.sp) },
                    enabled = !ui.running,
                )
            }
        }
        Text(
            when (ui.mode) {
                Mode.Observe -> "Detecta cambios de color sin realizar toques."
                Mode.Benchmark -> "Mide el procesamiento sin vista previa ni gestos."
                Mode.Auto ->
                    if (ui.localLab)
                        "El laboratorio usará su propia cuadrícula para los toques automáticos."
                    else
                        "Toques automáticos solo en ${ui.config.target}. Calibrá y habilitá Accesibilidad."
            },
            fontSize = 14.sp,
            color = palette.onSurfaceVariant,
        )
    }
    Panel {
        Text(if (ui.localLab) "Laboratorio local" else ui.config.target, color = palette.primary)
        if (!ui.running)
            TextButton({ a.go(Page.Settings) }) {
                Text(if (ui.localLab) "Probar otra app" else "Cambiar destino")
            }
        if (active && !ui.localLab) {
            Detail("Detecciones / clics", "${ui.stats.detections} / ${ui.stats.completed}")
            when (ui.counter) {
                CounterStatus.NoPermission -> {
                    Text(
                        "Para ver el contador, permití mostrar ReactHack sobre otras apps y reiniciá la captura."
                    )
                    TextButton(a.overlaySettings) { Text("Permitir contador flotante") }
                }
                CounterStatus.NoSpace ->
                    Text("Sin espacio fuera de la cuadrícula. Consultá la notificación.")
                CounterStatus.Unavailable -> Text("Contador en la notificación de captura.")
                CounterStatus.Visible -> Text("Contador flotante activo", color = palette.secondary)
                CounterStatus.Off -> Unit
            }
            Button(a.openTarget, Modifier.fillMaxWidth()) { Text("Abrir app de prueba") }
        }
        Detail("Captura de pantalla", if (active) "Autorizada" else "Por sesión")
        if (ui.mode == Mode.Auto)
            Detail("Latencia objetivo", if (ui.config.pacedClicks) "230,5 ms" else "Inmediata")
        Detail("Accesibilidad", if (ui.connected) "Conectada" else "Desactivada")
        Detail(
            "Cuadrícula ${ui.config.rows} × ${ui.config.columns}",
            if (ui.config.calibrated) "Calibrada" else "Predeterminada",
        )
    }
    if (ui.draft != ui.config)
        Text(
            "Cambios sin guardar. La sesión usa la configuración guardada.",
            color = palette.primary,
        )
    if (!ui.running) {
        Text(
            "Se analiza toda la pantalla en vertical, incluso al cambiar de app. No se guardan imágenes.",
            fontSize = 13.sp,
            color = palette.onSurfaceVariant,
        )
        val primary = Modifier.fillMaxWidth().height(52.dp)
        when {
            ui.mode != Mode.Auto ->
                Button(a.start, primary, enabled = ui.startable) { Text("Iniciar captura") }
            !ui.localLab && !ui.config.calibrated ->
                Button({ a.go(Page.Grid) }, primary) { Text("Calibrar antes de automatizar") }
            else -> AutomationButton(ui, a.start, a.accessibility, primary)
        }
    }
    OutlinedButton({ a.go(Page.Lab) }, Modifier.fillMaxWidth().height(50.dp), enabled = !ui.busy) {
        Text("Abrir laboratorio")
    }
}

@Composable
private fun Adjust(label: String, n: Int, range: IntRange, change: (Int) -> Unit) {
    Column {
        Detail(label, n.toString())
        Slider(
            n.toFloat(),
            { change(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
        )
    }
}

@Composable
private fun TargetColor(c: Config, edit: (Config) -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).background(Color(c.color or 0xff000000.toInt()), CircleShape))
            Spacer(Modifier.width(10.dp))
            Detail("Color objetivo", "#%06X".format(c.color))
        }
        listOf("Rojo", "Verde", "Azul").forEachIndexed { i, label ->
            val shift = 16 - i * 8
            Adjust(label, (c.color shr shift) and 255, 0..255) {
                edit(c.copy(color = (c.color and (255 shl shift).inv()) or (it shl shift)))
            }
        }
    }
}

@Composable
private fun CalibrationPreviewPanel(
    c: Config,
    selected: Int,
    aspect: Float,
    live: Int?,
    select: (Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
        val h = minOf(240.dp, maxHeight * .32f)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Board(
                c,
                selected,
                Modifier.height(h).aspectRatio(aspect).clip(RoundedCornerShape(12.dp)),
                true,
            ) {
                if (it >= 0) select(it)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Calibrar", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Tocá un círculo para ajustar su centro. El cuadrado indica la muestra.",
                    fontSize = 13.sp,
                )
                Text(
                    "Región activa  ${live?.plus(1) ?: "—"}",
                    color = palette.secondary,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Calibration(
    c: Config,
    edit: (Config) -> Unit,
    selected: Int,
    enabled: Boolean,
) {
    fun geometry(next: Config) = edit(next.copy(centers = emptyMap(), calibrated = false))
    ImageCalibration(c,enabled,edit)
    val lower = remember(c) { c.lowerPracticeGrid() }
    val applied = c.copy(calibrated = false) == lower
    OutlinedButton(
        onClick = { edit(lower) },
        enabled = enabled && !applied,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (applied) "Grilla inferior 3 × 3 seleccionada" else "Aplicar grilla inferior 3 × 3")
    }
    if (applied) {
        Text(
            "Centros ajustados al modo práctica en pantalla completa. Conservá esta geometría y guardá la calibración.",
            fontSize = 13.sp,
        )
    }
    Panel {
        val p = c.center(selected)
        Text("Centro ${selected+1} · % de pantalla")
        fun position(next: Center) {
            edit(c.copy(centers = c.centers + (selected to next), calibrated = false))
        }
        Detail("X", "%.2f %%".format(p.x * 100))
        Slider(p.x, { position(p.copy(x = it)) })
        Detail("Y", "%.2f %%".format(p.y * 100))
        Slider(p.y, { position(p.copy(y = it)) })
        TextButton({ geometry(c) }) { Text("Distribuir uniformemente") }
    }
    Panel {
        Text("Geometría · % de pantalla")
        Text("Al cambiar la geometría se redistribuyen los centros.", fontSize = 13.sp)
        Adjust("Filas", c.rows, 1..6) { geometry(c.copy(rows = it)) }
        Adjust("Columnas", c.columns, 1..6) { geometry(c.copy(columns = it)) }
        Adjust("Izquierda", c.left, 0..90) {
            geometry(c.copy(left = it, width = minOf(c.width, 100 - it)))
        }
        Adjust("Arriba", c.top, 0..90) {
            geometry(c.copy(top = it, height = minOf(c.height, 100 - it)))
        }
        Adjust("Ancho", c.width, 5..100 - c.left) { geometry(c.copy(width = it)) }
        Adjust("Alto", c.height, 5..100 - c.top) { geometry(c.copy(height = it)) }
        Adjust("Separación del laboratorio (%)", c.gap, 0..40) { edit(c.copy(gap = it)) }
        Adjust("Muestra (% de celda)", c.sample, 2..40) {
            edit(c.copy(sample = it, calibrated = false))
        }
    }
    TargetColor(c, edit)
}

@Composable
private fun Settings(c: Config, edit: (Config) -> Unit) {
    Panel {
        var showPicker by remember { mutableStateOf(false) }
        Text("Destino de automatización")
        if (showPicker)
            TargetPicker(
                { id ->
                    if (id != c.target) edit(c.copy(target = id, calibrated = false))
                    showPicker = false
                },
                { showPicker = false },
            )
        OutlinedButton({ showPicker = true }, Modifier.fillMaxWidth()) {
            Text("Elegir app instalada")
        }
        if (c.target.isNotEmpty())
            TextButton({ edit(c.copy(target = "", calibrated = false)) }) {
                Text("Volver al laboratorio local")
            }
        Text(
            "Dejá vacío para el laboratorio. Indicá solo el paquete de una app de prueba autorizada.",
            fontSize = 13.sp,
        )
        OutlinedTextField(
            c.target,
            { edit(c.copy(target = it.trim(), calibrated = false)) },
            label = { Text("Paquete Android") },
            singleLine = true,
        )
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Contador flotante", Modifier.weight(1f))
            Switch(c.floatingCounter, { edit(c.copy(floatingCounter = it)) })
        }
        Text(
            "Para apps externas. Guardá los ajustes y calibrá la cuadrícula antes de automatizar. En Observar se analiza la pantalla sin enviar toques.",
            fontSize = 13.sp,
        )
    }
    TargetColor(c, edit)
    Panel {
        Text("Cuadrícula")
        Adjust("Filas", c.rows, 1..6) {
            edit(c.copy(rows = it, centers = emptyMap(), calibrated = false))
        }
        Adjust("Columnas", c.columns, 1..6) {
            edit(c.copy(columns = it, centers = emptyMap(), calibrated = false))
        }
        Adjust("Muestra (% de celda)", c.sample, 2..40) {
            edit(c.copy(sample = it, calibrated = false))
        }
    }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (c.hsv) "Comparar HSV" else "Comparar RGB", Modifier.weight(1f))
            Switch(c.hsv, { edit(c.copy(hsv = it)) })
        }
        Adjust(if (c.hsv) "Tolerancia (°)" else "Tolerancia por canal", c.tolerance, 0..90) {
            edit(c.copy(tolerance = it))
        }
        Adjust("Saturación mínima (%)", c.saturation, 0..100) { edit(c.copy(saturation = it)) }
        Adjust("Brillo mínimo (%)", c.brightness, 0..100) { edit(c.copy(brightness = it)) }
        Adjust("Confianza mínima (%)", c.threshold, 51..100) { edit(c.copy(threshold = it)) }
    }
    Panel {
        Adjust("Escala de captura (%)", c.scale, 25..100) { edit(c.copy(scale = it)) }
        Adjust("Límite de análisis (fps)", c.rate, 1..120) { edit(c.copy(rate = it)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("230,5 ms cada 5 envíos", Modifier.weight(1f))
            Switch(c.pacedClicks, { edit(c.copy(pacedClicks = it)) })
        }
        Text(
            "Objetivo de media por bloque de cinco solicitudes, desde el primer frame positivo hasta pedir el clic. Desactivá para enviar de inmediato.",
            fontSize = 13.sp,
        )
        Adjust("Duración del toque (ms)", c.duration, 10..300) { edit(c.copy(duration = it)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Diagnóstico frecuente", Modifier.weight(1f))
            Switch(c.diagnostics, { edit(c.copy(diagnostics = it)) })
        }
    }
    TextButton({ edit(Config()) }) { Text("Restablecer valores") }
}

@Composable
private fun Diagnostics(s: Stats) {
    Panel {
        Detail("Captura / análisis", "${s.fps} / ${s.processed} fps")
        Detail("Frames omitidos por límite", s.skipped.toString())
        Detail(
            "Última región",
            s.last?.let { "#${it.region.id+1} · ${(it.confidence*100).roundToInt()} %" } ?: "—",
        )
        Detail("Detecciones", s.detections.toString())
        Detail("Solicitados / completados", "${s.requested} / ${s.completed}")
        Detail("Cancelados / rechazados", "${s.cancelled} / ${s.rejected}")
        Detail("Bloqueados", s.blocked.toString())
        if (s.tapX != null) Detail("Último envío (px)", "${s.tapX}, ${s.tapY}")
        s.lastBlock?.let { Text("Último bloqueo · ${it.label()}", color = palette.primary) }
    }
    Panel {
        Text("Recepción → solicitud · bloques de 5", fontWeight = FontWeight.Bold)
        s.lastBlockMeanMs?.let { Detail("Bloque ${s.finishedBlocks} · 5/5", "%.3f ms".format(it)) }
        Detail("Bloque ${s.finishedBlocks+1} en curso", "${s.inBlock}/5")
    }
    Text(
        "Últimas 1024 muestras por tramo · milisegundos",
        fontSize = 13.sp,
        color = palette.onSurfaceVariant,
    )
    listOf(
            "Detección" to s.detection,
            "Procesamiento" to s.processing,
            "Recepción → solicitud" to s.toRequest,
            "Solicitud → respuesta" to s.gesture,
        )
        .forEach { (label, data) ->
            Panel {
                Text(label, fontWeight = FontWeight.Bold)
                if (data == null) Text("Sin muestras", color = palette.onSurfaceVariant)
                else Distribution(data)
            }
        }
}

@Composable
private fun Distribution(s: Summary) {
    Detail("Media · n = ${s.count}", "%.2f".format(s.mean))
    Detail("Mín. / máx.", "%.2f / %.2f".format(s.min, s.max))
    Detail("P50 / P95 / P99", "%.2f / %.2f / %.2f".format(s.p50, s.p95, s.p99))
}

@Preview(widthDp = 390, heightDp = 850)
@Composable
private fun HomePreview() = ReactHackTheme { DashboardScreen(Dashboard(), Actions(), .46f) }

@Preview(widthDp = 390, heightDp = 850)
@Composable
private fun CalibrationPreview() = ReactHackTheme {
    DashboardScreen(Dashboard(page = Page.Grid), Actions(), .46f)
}

@Preview(widthDp = 390, heightDp = 850)
@Composable
private fun SettingsPreview() = ReactHackTheme {
    DashboardScreen(Dashboard(page = Page.Settings), Actions(), .46f)
}

@Preview(widthDp = 390, heightDp = 850)
@Composable
private fun StatsPreview() = ReactHackTheme {
    DashboardScreen(
        Dashboard(
            page = Page.Stats,
            stats = Stats(processing = Summary(214, .34, .12, 1.2, .32, .5, .87)),
        ),
        Actions(),
        .46f,
    )
}

internal fun Dispatch.label() =
    when (this) {
        Dispatch.LabHidden -> "Laboratorio sin foco"
        Dispatch.Obstructed -> "Ventana cubierta o sin verificar"
        Dispatch.TargetMismatch -> "Otra app en primer plano"
        Dispatch.Outside -> "Centro fuera de la ventana"
        Dispatch.Stale -> "Detección vencida o modificada"
        Dispatch.Blocked -> "Servicio o sesión no disponible"
        Dispatch.Rejected -> "Gesto rechazado"
        Dispatch.Accepted -> "Gesto enviado"
    }
