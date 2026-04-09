/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R

private data class StepPreset(
    val label: String,
    val steps: List<RoutineStep>
)

private data class RawPreset(
    val labelRes: Int,
    val speakTextRes: Int?,
    val stepsBuilder: (speakText: String?) -> List<RoutineStep>
)

private val STEP_PRESETS_DATA: List<RawPreset> = listOf(
    RawPreset(
        labelRes = R.string.routines_preset_weather_notif_greeting,
        speakTextRes = R.string.routine_good_morning_greeting,
        stepsBuilder = { speakText ->
            listOf(
                RoutineStep(type = "weather", params = mapOf("location" to "current")),
                RoutineStep(type = "notifications"),
                RoutineStep(type = "speak", params = mapOf("text" to (speakText ?: "")))
            )
        }
    ),
    RawPreset(
        labelRes = R.string.routines_preset_play_music,
        speakTextRes = null,
        stepsBuilder = { listOf(RoutineStep(type = "media_play")) }
    ),
    RawPreset(
        labelRes = R.string.routines_preset_flashlight_greeting,
        speakTextRes = R.string.routine_flashlight_greeting,
        stepsBuilder = { speakText ->
            listOf(
                RoutineStep(type = "flashlight_on"),
                RoutineStep(type = "speak", params = mapOf("text" to (speakText ?: "")))
            )
        }
    ),
    RawPreset(
        labelRes = R.string.routines_preset_read_notif,
        speakTextRes = null,
        stepsBuilder = { listOf(RoutineStep(type = "notifications")) }
    ),
    RawPreset(
        labelRes = R.string.routines_preset_weather_report,
        speakTextRes = null,
        stepsBuilder = { listOf(RoutineStep(type = "weather", params = mapOf("location" to "current"))) }
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutinesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as OpenAssistantApp
    val routines by app.routineManager.routines.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }

    val stepPresets = STEP_PRESETS_DATA.map { raw ->
        val speakText = raw.speakTextRes?.let { stringResource(it) }
        StepPreset(label = stringResource(raw.labelRes), steps = raw.stepsBuilder(speakText))
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.routines_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_add_routine))
            }
        }
    ) { padding ->
        if (routines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.routines_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(routines, key = { it.id }) { routine ->
                    RoutineCard(
                        routine = routine,
                        onDelete = { app.routineManager.deleteRoutine(routine.id) }
                    )
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddRoutineDialog(
            stepPresets = stepPresets,
            onDismiss = { showAddDialog = false },
            onConfirm = { routine ->
                app.routineManager.saveRoutine(routine)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun RoutineCard(routine: Routine, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = routine.name,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.routines_card_trigger_label, routine.triggerPhrase),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = pluralStringResource(R.plurals.routines_card_steps, routine.steps.size, routine.steps.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.cd_delete_routine),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRoutineDialog(
    stepPresets: List<StepPreset>,
    onDismiss: () -> Unit,
    onConfirm: (Routine) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var triggerPhrase by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(stepPresets.first()) }
    var presetDropdownExpanded by remember { mutableStateOf(false) }

    val isInputValid = name.isNotBlank() && triggerPhrase.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.routines_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.routines_field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerPhrase,
                    onValueChange = { triggerPhrase = it },
                    label = { Text(stringResource(R.string.routines_field_trigger)) },
                    placeholder = { Text(stringResource(R.string.routines_field_trigger_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = presetDropdownExpanded,
                    onExpandedChange = { presetDropdownExpanded = it },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedPreset.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(stringResource(R.string.routines_field_steps)) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = presetDropdownExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = presetDropdownExpanded,
                        onDismissRequest = { presetDropdownExpanded = false }
                    ) {
                        stepPresets.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(preset.label) },
                                onClick = {
                                    selectedPreset = preset
                                    presetDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        Routine(
                            name = name.trim(),
                            triggerPhrase = triggerPhrase.trim(),
                            steps = selectedPreset.steps
                        )
                    )
                },
                enabled = isInputValid
            ) {
                Text(stringResource(R.string.routines_dialog_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.routines_dialog_cancel))
            }
        }
    )
}
