/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.settings

import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R
import xyz.simoneesposito.openassistant.model.OPTIONAL_MODELS
import xyz.simoneesposito.openassistant.model.REQUIRED_MODELS
import xyz.simoneesposito.openassistant.notifications.NotificationAccessHelper
import xyz.simoneesposito.openassistant.ui.theme.Success

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onNavigateToPrivacy: () -> Unit,
    onNavigateToRoutines: () -> Unit = {},
    onNavigateToMCP: () -> Unit = {},
    onNavigateToSkills: () -> Unit = {},
    onNavigateToExperimental: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as OpenAssistantApp
    val downloadState by app.modelDownloadManager.state.collectAsState()
    val isDefaultAssistant = context.getSystemService(RoleManager::class.java)
        .isRoleHeld(RoleManager.ROLE_ASSISTANT)
    val roleRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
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
            SectionHeader(stringResource(R.string.settings_section_models))

            (REQUIRED_MODELS + OPTIONAL_MODELS).forEach { model ->
                val isDownloaded = model.id in downloadState.completed
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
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
                            Text(model.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${stringResource(model.descriptionRes)} • ${model.sizeMB} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val progress = downloadState.progress[model.id]
                        val isDownloadingThisModel =
                            downloadState.isDownloading && progress != null && progress < 1f

                        if (isDownloaded) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                stringResource(R.string.settings_cd_downloaded),
                                tint = Success,
                                modifier = Modifier.size(24.dp)
                            )
                        } else if (isDownloadingThisModel) {
                            CircularProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.size(24.dp),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        } else {
                            IconButton(onClick = {
                                app.modelDownloadManager.downloadModel(model)
                            }) {
                                Icon(
                                    Icons.Rounded.CloudDownload,
                                    stringResource(R.string.settings_cd_download),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            SectionHeader(stringResource(R.string.settings_section_system))
            SettingsItem(
                icon = Icons.Rounded.Assistant,
                title = stringResource(R.string.settings_default_assistant),
                subtitle = if (isDefaultAssistant)
                    stringResource(R.string.settings_default_assistant_set)
                else
                    stringResource(R.string.settings_default_assistant_not_set),
                onClick = {
                    val rm = context.getSystemService(RoleManager::class.java)
                    if (!rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                        roleRequestLauncher.launch(
                            rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
                        )
                    } else {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                            )
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    }
                }
            )
            val hasNotificationAccess = NotificationAccessHelper.isPermissionGranted(context)
            SettingsItem(
                icon = Icons.Rounded.CloudDownload,
                title = stringResource(R.string.settings_notification_access),
                subtitle = if (hasNotificationAccess)
                    stringResource(R.string.settings_notification_access_enabled)
                else
                    stringResource(R.string.settings_notification_access_disabled),
                onClick = { NotificationAccessHelper.requestPermission(context) }
            )

            Spacer(Modifier.height(24.dp))

            SectionHeader(stringResource(R.string.settings_section_features))
            SettingsItem(
                icon = Icons.Rounded.Assistant,
                title = stringResource(R.string.settings_routines),
                subtitle = stringResource(R.string.settings_routines_subtitle),
                onClick = onNavigateToRoutines
            )
            SettingsItem(
                icon = Icons.Rounded.Cable,
                title = stringResource(R.string.settings_mcp_servers),
                subtitle = stringResource(R.string.settings_mcp_servers_subtitle),
                onClick = onNavigateToMCP
            )
            SettingsItem(
                icon = Icons.Rounded.Psychology,
                title = stringResource(R.string.settings_skills),
                subtitle = stringResource(R.string.settings_skills_subtitle),
                onClick = onNavigateToSkills
            )
            SettingsItem(
                icon = Icons.Rounded.Science,
                title = stringResource(R.string.settings_experimental),
                subtitle = stringResource(R.string.settings_experimental_subtitle),
                onClick = onNavigateToExperimental
            )

            Spacer(Modifier.height(24.dp))

            SectionHeader(stringResource(R.string.settings_section_about))
            SettingsItem(
                icon = Icons.Rounded.PrivacyTip,
                title = stringResource(R.string.settings_privacy),
                subtitle = stringResource(R.string.settings_privacy_subtitle),
                onClick = onNavigateToPrivacy
            )
            val versionName = remember(context) {
                try {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
                } catch (_: Exception) { "" }
            }
            SettingsItem(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_about),
                subtitle = stringResource(R.string.settings_about_version, versionName),
                onClick = { }
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
