/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.settings

import android.content.Context
import android.content.Intent
import android.widget.Toast
import java.io.File
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.simoneesposito.openassistant.MainActivity
import xyz.simoneesposito.openassistant.OpenAssistantApp
import xyz.simoneesposito.openassistant.R

private enum class PrivacyDialog { None, DeleteConversations, DeleteImages, DeleteAll }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as OpenAssistantApp
    val scope = rememberCoroutineScope()
    var activeDialog by remember { mutableStateOf(PrivacyDialog.None) }

    when (activeDialog) {
        PrivacyDialog.DeleteConversations -> AlertDialog(
            onDismissRequest = { activeDialog = PrivacyDialog.None },
            title = { Text(stringResource(R.string.privacy_delete_conversations_dialog_title)) },
            text = { Text(stringResource(R.string.privacy_delete_conversations_dialog_body)) },
            confirmButton = {
                Button(onClick = {
                    activeDialog = PrivacyDialog.None
                    val db = app.database
                    scope.launch(Dispatchers.IO) {
                        db.chatMessageDao().deleteAll()
                        db.conversationDao().deleteAll()
                        withContext(Dispatchers.Main) {
                            @Suppress("LocalContextGetResourceValueCall")
                            Toast.makeText(
                                context,
                                context.getString(R.string.privacy_conversations_deleted_toast),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }) { Text(stringResource(R.string.privacy_delete_conversations_dialog_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = PrivacyDialog.None }) {
                    Text(stringResource(R.string.privacy_reset_dialog_cancel))
                }
            }
        )

        PrivacyDialog.DeleteImages -> AlertDialog(
            onDismissRequest = { activeDialog = PrivacyDialog.None },
            title = { Text(stringResource(R.string.privacy_delete_images_dialog_title)) },
            text = { Text(stringResource(R.string.privacy_delete_images_dialog_body)) },
            confirmButton = {
                Button(onClick = {
                    activeDialog = PrivacyDialog.None
                    scope.launch(Dispatchers.IO) {
                        val imagesDir = File(context.filesDir, "images")
                        if (imagesDir.exists()) imagesDir.deleteRecursively()
                        withContext(Dispatchers.Main) {
                            @Suppress("LocalContextGetResourceValueCall")
                            Toast.makeText(
                                context,
                                context.getString(R.string.privacy_images_deleted_toast),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }) { Text(stringResource(R.string.privacy_delete_images_dialog_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = PrivacyDialog.None }) {
                    Text(stringResource(R.string.privacy_reset_dialog_cancel))
                }
            }
        )

        PrivacyDialog.DeleteAll -> AlertDialog(
            onDismissRequest = { activeDialog = PrivacyDialog.None },
            title = { Text(stringResource(R.string.privacy_reset_dialog_title)) },
            text = { Text(stringResource(R.string.privacy_reset_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        activeDialog = PrivacyDialog.None
                        deleteAllDataAndRestart(context, app)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.privacy_reset_dialog_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { activeDialog = PrivacyDialog.None }) {
                    Text(stringResource(R.string.privacy_reset_dialog_cancel))
                }
            }
        )

        PrivacyDialog.None -> Unit
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.privacy_title)) },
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
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))
            Icon(
                Icons.Rounded.PrivacyTip,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.privacy_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))

            PrivacyFactItem(
                title = stringResource(R.string.privacy_fact_ondevice_title),
                description = stringResource(R.string.privacy_fact_ondevice_desc)
            )
            PrivacyFactItem(
                title = stringResource(R.string.privacy_fact_telemetry_title),
                description = stringResource(R.string.privacy_fact_telemetry_desc)
            )
            PrivacyFactItem(
                title = stringResource(R.string.privacy_fact_cloud_title),
                description = stringResource(R.string.privacy_fact_cloud_desc)
            )
            PrivacyFactItem(
                title = stringResource(R.string.privacy_fact_search_title),
                description = stringResource(R.string.privacy_fact_search_desc)
            )
            PrivacyFactItem(
                title = stringResource(R.string.privacy_fact_opensource_title),
                description = stringResource(R.string.privacy_fact_opensource_desc)
            )

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    stringResource(R.string.privacy_data_management),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedButton(
                    onClick = { activeDialog = PrivacyDialog.DeleteConversations },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.privacy_delete_conversations))
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { activeDialog = PrivacyDialog.DeleteImages },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.privacy_delete_images))
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { activeDialog = PrivacyDialog.DeleteAll },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.privacy_delete_all))
                }
            }
        }
    }
}

@Composable
private fun PrivacyFactItem(title: String, description: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun deleteAllDataAndRestart(context: Context, app: OpenAssistantApp) {
    val modelsDir = File(context.filesDir, "models")
    modelsDir.deleteRecursively()
    app.setupManager.resetSetup()
    val intent = Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    context.startActivity(intent)
}
