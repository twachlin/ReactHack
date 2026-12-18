package com.example.reacthack.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.example.reacthack.data.capture.screenSize
import com.example.reacthack.data.configuration.loadReferenceImage
import com.example.reacthack.domain.model.Center
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.gridFromImage
import com.example.reacthack.domain.model.matchesPortraitScreen
import com.example.reacthack.domain.model.moveImagePoint
import com.example.reacthack.ui.theme.ReactHackTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException

@Composable
internal fun ImageCalibration(config: Config, enabled: Boolean, apply: (Config) -> Unit) {
    val context = LocalContext.current
    var reference by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { reference = it }
    Button(
        onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Calibrar con una captura")
    }
    val uri = reference ?: return
    val screen = context.screenSize()
    var image by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    var error by remember(uri) { mutableStateOf<String?>(null) }
    LaunchedEffect(uri) {
        try {
            image = loadReferenceImage(context.contentResolver, uri).asImageBitmap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            error = "No se pudo abrir la imagen. Probá con una captura PNG o JPG."
        }
    }
    val bitmap = image
    val problem =
        error
            ?: if (
                bitmap != null &&
                    !matchesPortraitScreen(bitmap.width, bitmap.height, screen.x, screen.y)
            )
                "Elegí una captura vertical de pantalla completa, sin recortar. Tu pantalla mide ${screen.x} × ${screen.y} y la imagen tiene otra proporción."
            else null
    val dismiss = { reference = null }
    if (problem != null) {
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Revisá la captura") },
            text = { Text(problem) },
            confirmButton = { TextButton(dismiss) { Text("Volver") } },
        )
    } else {
        Dialog(
            onDismissRequest = dismiss,
            properties =
                DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                    securePolicy = SecureFlagPolicy.SecureOn,
                ),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if (bitmap == null)
                    Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else
                    ImageGridEditor(bitmap, config, IntSize(screen.x, screen.y), dismiss) {
                        if (enabled) apply(it)
                        dismiss()
                    }
            }
        }
    }
}

private enum class Step {
    Review,
    First,
    Last,
}

@Composable
internal fun ImageGridEditor(
    image: ImageBitmap,
    initial: Config,
    screen: IntSize,
    cancel: () -> Unit,
    apply: (Config) -> Unit,
) {
    var draft by remember { mutableStateOf(initial) }
    var step by remember { mutableStateOf(Step.Review) }
    var first by remember { mutableStateOf(Center(0f, 0f)) }
    var selected by remember { mutableStateOf(0) }
    var badOrder by remember { mutableStateOf(false) }
    val frame = IntSize(screen.width * initial.scale / 100, screen.height * initial.scale / 100)
    val samples =
        remember(draft, frame) {
            runCatching { draft.regions(frame.width, frame.height) }.getOrNull()
        }
    val single = initial.rows * initial.columns == 1
    val p = draft.center(selected)
    val guide =
        when {
            step == Step.First ->
                if (single) "Tocá el centro del botón."
                else "1 de 2 · Tocá el centro del primer botón, arriba a la izquierda."
            step == Step.Last && badOrder ->
                "El último centro debe quedar después del primero. Volvé a tocarlo."
            step == Step.Last -> "2 de 2 · Tocá el centro del último botón, abajo a la derecha."
            samples == null -> "Hay muestras fuera de pantalla o superpuestas. Ajustá los puntos."
            else ->
                "La cruz marca el toque y el cuadrado la muestra. Arrastrá una cruz para afinarla."
        }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(cancel) { Text("Cancelar") }
            Text("${draft.rows} × ${draft.columns}", style = MaterialTheme.typography.titleMedium)
            TextButton({
                draft = initial
                step = Step.Review
                badOrder = false
                selected = 0
            }) {
                Text("Restablecer")
            }
        }
        Text(
            guide,
            Modifier.fillMaxWidth().padding(bottom = 6.dp),
            minLines = 3,
            fontSize = 14.sp,
            color =
                if (badOrder || (step == Step.Review && samples == null))
                    MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface,
        )
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Drawing and touch input use exactly the same fitted rectangle, excluding margins.
            val current by rememberUpdatedState(draft)
            fun nearest(pos: Offset, size: IntSize): Int? {
                val i =
                    (0 until initial.rows * initial.columns).minBy { index ->
                        val center = current.center(index)
                        (pos - Offset(center.x * size.width, center.y * size.height))
                            .getDistanceSquared()
                    }
                val center = current.center(i)
                return i.takeIf {
                    (pos - Offset(center.x * size.width, center.y * size.height)).getDistance() <=
                        size.width * .13f
                }
            }
            Canvas(
                Modifier.aspectRatio(image.width.toFloat() / image.height)
                    .testTag("referenceImage")
                    .pointerInput(step) {
                        detectTapGestures { pos ->
                            val point = Center(pos.x / size.width, pos.y / size.height)
                            when (step) {
                                Step.Review -> nearest(pos, size)?.let { selected = it }
                                Step.First -> {
                                    first = point
                                    if (single) {
                                        draft = initial.moveImagePoint(0, point)
                                        step = Step.Review
                                    } else step = Step.Last
                                }
                                Step.Last -> {
                                    val next = initial.gridFromImage(first, point)
                                    badOrder = next == null
                                    if (next != null) {
                                        draft = next
                                        selected = 0
                                        step = Step.Review
                                    }
                                }
                            }
                        }
                    }
                    .pointerInput(step) {
                        if (step != Step.Review) return@pointerInput
                        var drag: Int? = null
                        detectDragGestures(
                            onDragStart = { pos ->
                                drag = nearest(pos, size)
                                drag?.let { selected = it }
                            }
                        ) { change, delta ->
                            val id = drag ?: return@detectDragGestures
                            change.consume()
                            val previous = draft.center(id)
                            draft =
                                draft.moveImagePoint(
                                    id,
                                    Center(
                                        (previous.x + delta.x / size.width).coerceIn(0f, .99999f),
                                        (previous.y + delta.y / size.height).coerceIn(0f, .99999f),
                                    ),
                                )
                        }
                    }
            ) {
                drawImage(
                    image,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                )
                fun cross(point: Center, tint: Color) {
                    val center = Offset(point.x * size.width, point.y * size.height)
                    val arm = 10.dp.toPx()
                    for (axis in listOf(Offset(arm, 0f), Offset(0f, arm))) {
                        drawLine(Color.Black, center - axis, center + axis, 4.dp.toPx())
                        drawLine(tint, center - axis, center + axis, 2.dp.toPx())
                    }
                }
                if (step == Step.Last) cross(first, Color.Yellow)
                if (step == Step.Review)
                    repeat(draft.rows * draft.columns) { i ->
                        val tint = if (i == selected) Color.Yellow else Color.Cyan
                        samples?.get(i)?.let { r ->
                            val sx = size.width / frame.width
                            val sy = size.height / frame.height
                            drawRect(
                                tint,
                                Offset((r.x - r.half) * sx, (r.y - r.half) * sy),
                                Size(r.half * 2 * sx, r.half * 2 * sy),
                                style = Stroke(1.dp.toPx()),
                            )
                        }
                        cross(draft.center(i), tint)
                    }
            }
        }
        // Keep the fitted image in exactly the same rectangle for both anchor taps.
        Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
            if (step != Step.Review)
                Text("Marcá el centro del círculo, sin incluir los bordes.", fontSize = 13.sp)
            else
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    fun move(dx: Int, dy: Int) {
                        draft =
                            draft.moveImagePoint(
                                selected,
                                Center(
                                    (p.x + dx.toFloat() / screen.width).coerceIn(0f, .99999f),
                                    (p.y + dy.toFloat() / screen.height).coerceIn(0f, .99999f),
                                ),
                            )
                    }
                    TextButton(
                        { move(-1, 0) },
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("←", fontSize = 19.sp)
                    }
                    TextButton(
                        { move(1, 0) },
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("→", fontSize = 19.sp)
                    }
                    Text(
                        "#${selected+1} · ${(p.x*screen.width).roundToInt()}, ${(p.y*screen.height).roundToInt()} px",
                        fontSize = 13.sp,
                    )
                    TextButton(
                        { move(0, -1) },
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("↑", fontSize = 19.sp)
                    }
                    TextButton(
                        { move(0, 1) },
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("↓", fontSize = 19.sp)
                    }
                }
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            TextButton({
                step = Step.First
                badOrder = false
            }) {
                Text(if (single) "Marcar centro" else "Marcar extremos")
            }
            Button(
                { apply(draft.copy(calibrated = false)) },
                enabled = step == Step.Review && samples != null,
            ) {
                Text("Usar grilla")
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 820)
@Composable
private fun ImageGridPreview() {
    ReactHackTheme {
        ImageGridEditor(remember { ImageBitmap(360, 780) }, Config(), IntSize(1080, 2340), {}, {})
    }
}
