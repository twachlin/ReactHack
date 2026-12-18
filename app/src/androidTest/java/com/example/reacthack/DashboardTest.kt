package com.example.reacthack

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class DashboardTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun passiveByDefaultAndLabNavigation() {
        compose.onNodeWithText("Iniciar captura").assertIsEnabled()
        compose.onNodeWithText("Automatizar").performClick()
        compose.onNodeWithText("Activar automatización").assertIsEnabled()
        compose.onNodeWithText("Observar").performClick()
        compose.onNodeWithText("Abrir laboratorio").performScrollTo().performClick()
        compose.onNodeWithText("Manual ·", substring = true).assertExists()
        compose.onNodeWithText("Activar automatización").assertIsEnabled()
        compose.onNodeWithText("Pausar").performClick()
        compose.onNodeWithText("Seguir").assertExists()
        compose.onNodeWithText("Salir").performClick()
        compose.onNodeWithText("Métricas").performClick()
        compose.onNodeWithText("Frames omitidos por límite").assertExists()
    }

    @Test
    fun externalAppPickerCanBeDismissed() {
        compose.onNodeWithText("Probar otra app").performScrollTo().performClick()
        compose.onNodeWithText("Elegir app instalada").performScrollTo().performClick()
        compose.onNodeWithText("Nombre o paquete").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Contador flotante").performScrollTo().assertExists()
    }

    @Test
    fun calibrationSavesAndSurvivesRecreation() {
        compose.onNodeWithText("Calibrar").performClick()
        compose.onNodeWithText("Distribuir uniformemente").performScrollTo().performClick()
        compose.onNodeWithText("Aplicar grilla inferior 3 × 3").performScrollTo().performClick()
        compose.onNodeWithText("Grilla inferior 3 × 3 seleccionada").assertExists()
        compose.onNodeWithText("Guardar calibración").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithText("Cambios guardados").fetchSemanticsNodes().isNotEmpty()
        }
        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Grilla inferior 3 × 3 seleccionada").assertExists()
        compose.onNodeWithText("Inicio").performClick()
        compose.onNodeWithText("Calibrada").assertExists()
        compose.onNodeWithText("Ajustes").performClick()
        compose.onNodeWithText("Guardar ajustes").assertIsEnabled()
    }
}
