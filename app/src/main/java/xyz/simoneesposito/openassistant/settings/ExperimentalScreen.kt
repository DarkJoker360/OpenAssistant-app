/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExperimentalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as OpenAssistantApp
    val prefs = app.assistantPreferences
    val scope = rememberCoroutineScope()
    val currentBackend by prefs.aiBackend.collectAsState(initial = "cpu")
    val hardware = Build.HARDWARE.lowercase()
    val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Build.SOC_MODEL.lowercase()
    } else {
        ""
    }
    val npuLikelySupported = hardware.contains("qcom") || hardware.contains("mt") ||
        socModel.contains("snapdragon") || socModel.contains("dimensity") ||
        socModel.contains("kirin") || socModel.contains("exynos")

    data class BackendOption(
        val key: String,
        val label: String,
        val description: String
    )

    val options = buildList {
        add(BackendOption(
            key = "cpu",
            label = stringResource(R.string.experimental_backend_cpu),
            description = stringResource(R.string.experimental_backend_cpu_desc)
        ))
        add(BackendOption(
            key = "gpu",
            label = stringResource(R.string.experimental_backend_gpu),
            description = stringResource(R.string.experimental_backend_gpu_desc)
        ))
        val npuDesc = if (npuLikelySupported) {
            stringResource(R.string.experimental_backend_npu_desc)
        } else {
            "${stringResource(R.string.experimental_backend_npu_desc)} ${stringResource(R.string.experimental_backend_npu_unsupported)}"
        }
        add(BackendOption(
            key = "npu",
            label = stringResource(R.string.experimental_backend_npu),
            description = npuDesc
        ))
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.experimental_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Warning card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Text(
                        text = stringResource(R.string.experimental_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.experimental_ai_backend),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup()
                ) {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = currentBackend == option.key,
                                    onClick = {
                                        scope.launch {
                                            prefs.setAiBackend(option.key)
                                        }
                                        @Suppress("LocalContextGetResourceValueCall")
                                        Toast.makeText(
                                            context,
                                            context.getString(R.string.experimental_backend_changed),
                                            Toast.LENGTH_LONG
                                        ).show()
                                    },
                                    role = Role.RadioButton
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentBackend == option.key,
                                onClick = null
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 12.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = option.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
