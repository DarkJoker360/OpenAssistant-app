/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.skills

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkillsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as OpenAssistantApp
    val skillManager = app.skillManager

    val skills by skillManager.skills.collectAsState()
    val activeSkill by skillManager.activeSkill.collectAsState()
    val autoActivate by skillManager.autoActivate.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingSkill by remember { mutableStateOf<Skill?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.skills_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.cd_create_skill))
            }
        }
    ) { padding ->
        if (skills.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.skills_empty),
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
                item {
                    Text(
                        text = stringResource(R.string.skills_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.skills_auto_activate),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                stringResource(R.string.skills_auto_activate_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoActivate,
                            onCheckedChange = { skillManager.setAutoActivate(it) }
                        )
                    }
                }

                item {
                    OutlinedButton(
                        onClick = { skillManager.resetToDefaults() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.skills_reset_defaults))
                    }
                    Spacer(Modifier.height(8.dp))
                }

                activeSkill?.let { active ->
                    item {
                        ActiveSkillBanner(
                            skill = active,
                            onDeactivate = { skillManager.deactivateSkill() }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                items(skills, key = { it.id }) { skill ->
                    SkillCard(
                        skill = skill,
                        isActive = skill.id == activeSkill?.id,
                        onToggleActive = {
                            if (skill.id == activeSkill?.id) {
                                skillManager.deactivateSkill()
                            } else {
                                skillManager.activateSkill(skill.id)
                            }
                        },
                        onDelete = { skillManager.removeSkill(skill.id) },
                        onEdit = if (skill.isBuiltIn) null else {
                            { editingSkill = skill }
                        }
                    )
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddSkillDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { skill ->
                skillManager.addSkill(skill)
                showAddDialog = false
            }
        )
    }

    editingSkill?.let { skill ->
        EditSkillDialog(
            skill = skill,
            onDismiss = { editingSkill = null },
            onConfirm = { updated ->
                skillManager.updateSkill(updated)
                editingSkill = null
            }
        )
    }
}

@Composable
private fun ActiveSkillBanner(skill: Skill, onDeactivate: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(skill.icon, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = skill.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(8.dp))
                    ActiveBadge()
                }
                Text(
                    text = skill.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
            TextButton(onClick = onDeactivate) {
                Text(
                    stringResource(R.string.skills_deactivate),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkillCard(
    skill: Skill,
    isActive: Boolean,
    onToggleActive: () -> Unit,
    onDelete: (() -> Unit)?,
    onEdit: (() -> Unit)? = null
) {
    Card(
        onClick = onToggleActive,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive)
                MaterialTheme.colorScheme.secondaryContainer
            else
                MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Icon
            Text(
                text = skill.icon,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = MaterialTheme.typography.headlineMedium.fontSize
                ),
                modifier = Modifier
                    .size(48.dp)
                    .padding(top = 2.dp)
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                // Name row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = skill.name,
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (isActive) {
                        Spacer(Modifier.width(6.dp))
                        ActiveBadge()
                    }
                    if (skill.isBuiltIn) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.cd_builtin_skill),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                // Description
                Text(
                    text = skill.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Trigger phrases
                if (skill.triggerPhrases.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        skill.triggerPhrases.forEach { phrase ->
                            TriggerChip(phrase)
                        }
                    }
                }
            }

            Column {
                if (onEdit != null) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_skill),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.cd_delete_skill),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveBadge() {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.primary
    ) {
        Text(
            text = stringResource(R.string.skills_badge_active),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun TriggerChip(phrase: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = phrase,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun AddSkillDialog(
    onDismiss: () -> Unit,
    onConfirm: (Skill) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("🔧") }
    var description by remember { mutableStateOf("") }
    var systemPrompt by remember { mutableStateOf("") }
    var triggerPhrasesRaw by remember { mutableStateOf("") }

    val isInputValid = name.isNotBlank() && systemPrompt.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.skills_new_skill)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = icon,
                        onValueChange = { if (it.length <= 2) icon = it },
                        label = { Text(stringResource(R.string.skills_field_icon)) },
                        singleLine = true,
                        modifier = Modifier.width(80.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.skills_field_name)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.skills_field_description)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(stringResource(R.string.skills_field_system_prompt)) },
                    placeholder = { Text(stringResource(R.string.skills_field_system_prompt_placeholder)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerPhrasesRaw,
                    onValueChange = { triggerPhrasesRaw = it },
                    label = { Text(stringResource(R.string.skills_field_triggers)) },
                    placeholder = { Text(stringResource(R.string.skills_field_triggers_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val triggers = triggerPhrasesRaw
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                    onConfirm(
                        Skill(
                            name = name.trim(),
                            icon = icon.trim().ifBlank { "🔧" },
                            description = description.trim(),
                            systemPrompt = systemPrompt.trim(),
                            triggerPhrases = triggers,
                            isBuiltIn = false
                        )
                    )
                },
                enabled = isInputValid
            ) {
                Text(stringResource(R.string.skills_dialog_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.skills_dialog_cancel))
            }
        }
    )
}

@Composable
private fun EditSkillDialog(
    skill: Skill,
    onDismiss: () -> Unit,
    onConfirm: (Skill) -> Unit
) {
    var name by remember { mutableStateOf(skill.name) }
    var icon by remember { mutableStateOf(skill.icon) }
    var description by remember { mutableStateOf(skill.description) }
    var systemPrompt by remember { mutableStateOf(skill.systemPrompt) }
    var triggerPhrasesRaw by remember { mutableStateOf(skill.triggerPhrases.joinToString(", ")) }

    val isInputValid = name.isNotBlank() && systemPrompt.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.skills_edit_skill)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = icon,
                        onValueChange = { if (it.length <= 2) icon = it },
                        label = { Text(stringResource(R.string.skills_field_icon)) },
                        singleLine = true,
                        modifier = Modifier.width(80.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.skills_field_name)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.skills_field_description)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(stringResource(R.string.skills_field_system_prompt)) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerPhrasesRaw,
                    onValueChange = { triggerPhrasesRaw = it },
                    label = { Text(stringResource(R.string.skills_field_triggers)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val triggers = triggerPhrasesRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onConfirm(skill.copy(
                        name = name.trim(),
                        icon = icon.trim().ifBlank { "🔧" },
                        description = description.trim(),
                        systemPrompt = systemPrompt.trim(),
                        triggerPhrases = triggers
                    ))
                },
                enabled = isInputValid
            ) {
                Text(stringResource(R.string.skills_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.skills_dialog_cancel))
            }
        }
    )
}
