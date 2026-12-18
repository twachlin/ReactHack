package com.example.reacthack.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.reacthack.data.capture.CounterStatus
import com.example.reacthack.data.capture.Phase
import com.example.reacthack.data.capture.Session
import com.example.reacthack.data.configuration.SettingsStore
import com.example.reacthack.data.interaction.TouchService
import com.example.reacthack.domain.metrics.Stats
import com.example.reacthack.domain.model.Config
import com.example.reacthack.domain.model.Mode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Page {
    Home,
    Grid,
    Settings,
    Stats,
    Lab,
}

data class Dashboard(
    val config: Config = Config(),
    val draft: Config = config,
    val page: Page = Page.Home,
    val mode: Mode = Mode.Observe,
    val busy: Boolean = false,
    val message: String? = null,
    val connected: Boolean = false,
    val counter: CounterStatus = CounterStatus.Off,
    val sessionTarget: String? = null,
    val phase: Phase = Phase.Idle,
    val stats: Stats = Stats(),
) {
    val running
        get() = phase !is Phase.Failed && phase != Phase.Idle

    val localLab
        get() = (sessionTarget ?: config.target).isEmpty()

    val startable
        get() =
            !busy &&
                !running &&
                (mode != Mode.Auto || (connected && (config.calibrated || localLab)))
}

class DashboardModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)
    private val local = MutableStateFlow(Dashboard(busy = true))
    val state =
        combine(
                local,
                Session.phase,
                Session.stats,
                TouchService.connected,
                Session.counterStatus,
            ) { ui, phase, stats, connected, counter ->
                ui.copy(
                    sessionTarget = if (phase == Phase.Active) Session.config.target else null,
                    connected = connected,
                    counter = counter,
                    phase = phase,
                    stats = stats,
                    mode = if (phase is Phase.Active) Session.mode else ui.mode,
                )
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, local.value)

    init {
        viewModelScope.launch {
            runCatching { store.load() }
                .onSuccess { local.value = local.value.copy(config = it, draft = it, busy = false) }
                .onFailure {
                    local.value =
                        local.value.copy(message = "No se pudo leer la configuración", busy = false)
                }
        }
    }

    fun navigate(page: Page) {
        local.value = local.value.copy(page = page, message = null)
    }

    fun edit(c: Config) {
        local.value = local.value.copy(draft = c, message = null)
    }

    fun mode(value: Mode) {
        local.value = local.value.copy(mode = value, message = null)
    }

    fun save(w: Int, h: Int) {
        val ui = local.value
        if (ui.busy || state.value.running) return
        val c =
            ui.draft.copy(
                calibrated =
                    ui.page == Page.Grid ||
                        (ui.config.calibrated &&
                            ui.draft.target == ui.config.target &&
                            ui.draft.calibrated)
            )
        if (runCatching { c.regions(w * c.scale / 100, h * c.scale / 100) }.isFailure) {
            local.value = ui.copy(message = "Revisá los límites y la separación de las muestras.")
            return
        }
        local.value = ui.copy(busy = true)
        viewModelScope.launch {
            runCatching { store.save(c) }
                .onSuccess {
                    local.value =
                        local.value.copy(
                            config = c,
                            draft = c,
                            busy = false,
                            message = "Cambios guardados",
                        )
                }
                .onFailure {
                    local.value =
                        local.value.copy(
                            busy = false,
                            message = "No se pudo guardar. Volvé a intentar.",
                        )
                }
        }
    }
}
