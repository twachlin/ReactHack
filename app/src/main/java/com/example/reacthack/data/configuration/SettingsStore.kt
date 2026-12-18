package com.example.reacthack.data.configuration

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.reacthack.domain.model.Center
import com.example.reacthack.domain.model.Config
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private val Context.settings by preferencesDataStore("calibration")
private val key = stringPreferencesKey("config-v1")

class SettingsStore(context: Context) {
    private val store = context.applicationContext.settings

    suspend fun save(c: Config) {
        require(c.valid())
        val json =
            JSONObject().apply {
                put("rows", c.rows)
                put("columns", c.columns)
                put("left", c.left)
                put("top", c.top)
                put("width", c.width)
                put("height", c.height)
                put("sample", c.sample)
                put("gap", c.gap)
                put(
                    "centers",
                    JSONObject().apply {
                        c.centers.forEach { (id, p) ->
                            put(
                                id.toString(),
                                JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble()),
                            )
                        }
                    },
                )
                put("color", c.color)
                put("tolerance", c.tolerance)
                put("saturation", c.saturation)
                put("brightness", c.brightness)
                put("threshold", c.threshold)
                put("hsv", c.hsv)
                put("scale", c.scale)
                put("rate", c.rate)
                put("pacedClicks", c.pacedClicks)
                put("duration", c.duration)
                put("diagnostics", c.diagnostics)
                put("floatingCounter", c.floatingCounter)
                put("target", c.target)
                put("calibrated", c.calibrated)
            }
        store.edit { it[key] = json.toString() }
    }

    suspend fun load(): Config {
        val value = store.data.first()[key] ?: return Config()
        return with(JSONObject(value)) {
            val points = getJSONObject("centers")
            Config(
                    rows = getInt("rows"),
                    columns = getInt("columns"),
                    left = getInt("left"),
                    top = getInt("top"),
                    width = getInt("width"),
                    height = getInt("height"),
                    gap = getInt("gap"),
                    sample = getInt("sample"),
                    centers =
                        points.keys().asSequence().associate {
                            val p = points.getJSONObject(it)
                            it.toInt() to
                                Center(p.getDouble("x").toFloat(), p.getDouble("y").toFloat())
                        },
                    color = getInt("color"),
                    tolerance = getInt("tolerance"),
                    saturation = getInt("saturation"),
                    brightness = getInt("brightness"),
                    threshold = getInt("threshold"),
                    hsv = getBoolean("hsv"),
                    scale = getInt("scale"),
                    rate = getInt("rate"),
                    pacedClicks = optBoolean("pacedClicks", true),
                    duration = getInt("duration"),
                    diagnostics = getBoolean("diagnostics"),
                    floatingCounter = optBoolean("floatingCounter", true),
                    target = getString("target"),
                    calibrated = getBoolean("calibrated"),
                )
                .also { require(it.valid()) }
        }
    }
}
