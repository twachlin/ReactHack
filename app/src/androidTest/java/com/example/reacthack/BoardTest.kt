package com.example.reacthack

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import com.example.reacthack.presentation.Actions
import com.example.reacthack.presentation.Board
import com.example.reacthack.presentation.Dashboard
import com.example.reacthack.presentation.DashboardScreen
import com.example.reacthack.presentation.Page
import com.example.reacthack.ui.theme.ReactHackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BoardTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun activationGuidesBeforeConnectionAndRequiresNewTapAfterReturning() {
        val ui = mutableStateOf(Dashboard(mode = Mode.Auto))
        var settings = 0
        var homeStarts = 0
        var labStarts = 0
        compose.setContent {
            ReactHackTheme {
                DashboardScreen(
                    ui.value,
                    Actions(
                        start = { homeStarts++ },
                        accessibility = { settings++ },
                        automateLab = { labStarts++ },
                    ),
                    .45f,
                )
            }
        }
        val activate = compose.onNodeWithText("Activar automatización")
        activate.performScrollTo().performClick()
        compose.onNodeWithText("Abrir Accesibilidad").performClick()
        compose.runOnIdle {
            assertEquals(1, settings)
            assertEquals(0, homeStarts)
            ui.value = ui.value.copy(page = Page.Lab)
        }
        activate.performClick()
        compose.onNodeWithText("Abrir Accesibilidad").performClick()
        compose.runOnIdle {
            assertEquals(2, settings)
            ui.value = ui.value.copy(connected = true)
        }
        compose.waitForIdle()
        assertEquals(0, labStarts)
        activate.performClick()
        compose.runOnIdle { assertEquals(1, labStarts) }
    }

    @Test
    fun externalTargetLaunchAndCalibration() {
        val ui =
            mutableStateOf(
                Dashboard(
                    mode = Mode.Auto,
                    config = Config(target = "org.example.test"),
                    connected = true,
                )
            )
        var page = Page.Home
        var launches = 0
        compose.setContent {
            ReactHackTheme {
                DashboardScreen(
                    ui.value,
                    Actions(go = { page = it }, openTarget = { launches++ }),
                    .45f,
                )
            }
        }
        compose.onNodeWithText("Calibrar antes de automatizar").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(Page.Grid, page)
            ui.value = ui.value.copy(phase = com.example.reacthack.data.capture.Phase.Active)
        }
        compose.onNodeWithText("Abrir app de prueba").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, launches) }
    }

    @Test
    fun normalizedCentersReachAllNineButtonsAtHalfCaptureScale() {
        val config = Config(scale = 50)
        val tapped = mutableListOf<Int>()
        compose.setContent {
            ReactHackTheme {
                Board(config, null, Modifier.fillMaxSize().testTag("lab"), false) { tapped.add(it) }
            }
        }
        val node = compose.onNodeWithTag("lab")
        val size = node.fetchSemanticsNode().size
        for (area in config.regions(size.width / 2, size.height / 2)) {
            node.performTouchInput {
                click(Offset(area.center.x * size.width, area.center.y * size.height))
            }
        }
        compose.runOnIdle { assertEquals((0..8).toList(), tapped) }
    }
}
