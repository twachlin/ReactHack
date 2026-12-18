package com.example.reacthack.presentation

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.reacthack.ui.theme.ReactHackTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Target(val name: String, val id: String)

@Composable
internal fun TargetPicker(select: (String) -> Unit, dismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by
        produceState<List<Target>?>(null, context) {
            value =
                withContext(Dispatchers.IO) {
                    val pm = context.packageManager
                    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    runCatching {
                            pm.queryIntentActivities(intent, 0)
                                .filter { it.activityInfo.exported }
                                .map {
                                    Target(it.loadLabel(pm).toString(), it.activityInfo.packageName)
                                }
                                .filterNot {
                                    it.id == context.packageName ||
                                        it.id.startsWith("com.android.") ||
                                        it.id == "com.google.android.permissioncontroller"
                                }
                                .distinctBy { it.id }
                                .sortedBy { it.name.lowercase() }
                        }
                        .getOrDefault(emptyList())
                }
        }
    PickerDialog(apps, select, dismiss)
}

@Composable
private fun PickerDialog(apps: List<Target>?, select: (String) -> Unit, dismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = apps?.filter { it.name.contains(query, true) || it.id.contains(query, true) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("App de prueba") },
        text = {
            Column {
                OutlinedTextField(
                    query,
                    { query = it },
                    singleLine = true,
                    label = { Text("Nombre o paquete") },
                )
                when {
                    filtered == null -> Text("Buscando aplicaciones…")
                    filtered.isEmpty() ->
                        Text("Sin coincidencias. Podés escribir el paquete en Ajustes.")
                    else ->
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(filtered, key = { it.id }) { app ->
                                Column(
                                    Modifier.fillMaxWidth()
                                        .clickable { select(app.id) }
                                        .padding(vertical = 12.dp)
                                ) {
                                    Text(app.name)
                                    Text(
                                        app.id,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                }
            }
        },
        confirmButton = { TextButton(dismiss) { Text("Cancelar") } },
    )
}

@Preview
@Composable
private fun PickerPreview() = ReactHackTheme {
    PickerDialog(listOf(Target("Prueba", "org.example.prueba")), {}, {})
}
