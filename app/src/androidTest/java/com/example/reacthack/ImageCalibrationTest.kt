package com.example.reacthack

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.IntSize
import androidx.test.platform.app.InstrumentationRegistry
import com.example.reacthack.data.configuration.loadReferenceImage
import com.example.reacthack.domain.model.Config
import com.example.reacthack.presentation.ImageGridEditor
import com.example.reacthack.ui.theme.ReactHackTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ImageCalibrationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun decodesSyntheticPngWithoutChangingItsAspect() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("fixture", ".png", context.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(1440, 3120, Bitmap.Config.ARGB_8888)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val result = runBlocking {
                loadReferenceImage(context.contentResolver, Uri.fromFile(file))
            }
            assertTrue(result.height <= 2560)
            assertEquals(1440f / 3120, result.width.toFloat() / result.height, .001f)
        } finally {
            file.delete()
        }
    }

    @Test
    fun markExtremesDragAndFineTuneOnePoint() {
        val bitmap = ImageBitmap(720, 1560)
        val original = Config(scale = 50)
        var applied: Config? = null
        compose.setContent {
            ReactHackTheme {
                ImageGridEditor(bitmap, original, IntSize(1440, 3120), {}) { applied = it }
            }
        }
        val node = compose.onNodeWithTag("referenceImage")
        val size = node.fetchSemanticsNode().size
        fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
        compose.onNodeWithText("Marcar extremos").performClick()
        assertEquals(size, node.fetchSemanticsNode().size)
        node.performTouchInput { click(point(.25f, .50f)) }
        compose.onNodeWithText("Usar grilla").assertIsNotEnabled()
        node.performTouchInput { click(point(.75f, .75f)) }
        node.performTouchInput { swipe(point(.5f, .625f), point(.6f, .625f), 400) }
        compose.onNodeWithText("→").performClick()
        compose.onNodeWithText("Usar grilla").performClick()
        compose.runOnIdle {
            val c = requireNotNull(applied)
            assertEquals(.25f, c.center(0).x, .002f)
            assertEquals(.75f, c.center(8).y, .002f)
            assertTrue(c.center(4).x > .51f)
            assertEquals(.625f, c.center(4).y, .002f)
            assertEquals(original.color, c.color)
            c.regions(720, 1560)
        }
    }
}
