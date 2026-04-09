/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.setup

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import xyz.simoneesposito.openassistant.R
import xyz.simoneesposito.openassistant.notifications.NotificationAccessHelper

@Composable
fun PermissionsStep(
    setupManager: SetupManager,
    onNext: () -> Unit
) {
    val context = LocalContext.current

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
        )
    }
    var contactsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED
        )
    }
    var notificationsGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            else true // Not needed below Android 13
        )
    }
    var notificationListenerGranted by remember {
        mutableStateOf(NotificationAccessHelper.isPermissionGranted(context))
    }

    // Re-check notification listener when returning from system settings
    LifecycleResumeEffect(Unit) {
        notificationListenerGranted = NotificationAccessHelper.isPermissionGranted(context)
        // Also re-check runtime permissions in case user granted via app settings
        micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        contactsGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        }
        onPauseOrDispose { }
    }

    val allGranted = micGranted && cameraGranted && contactsGranted && notificationsGranted && notificationListenerGranted

    // Build the list of permissions to request
    val permissionsToRequest = buildList {
        if (!micGranted) add(Manifest.permission.RECORD_AUDIO)
        if (!cameraGranted) add(Manifest.permission.CAMERA)
        if (!contactsGranted) add(Manifest.permission.READ_CONTACTS)
        if (!notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        micGranted = results[Manifest.permission.RECORD_AUDIO] ?: micGranted
        cameraGranted = results[Manifest.permission.CAMERA] ?: cameraGranted
        contactsGranted = results[Manifest.permission.READ_CONTACTS] ?: contactsGranted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsGranted = results[Manifest.permission.POST_NOTIFICATIONS] ?: notificationsGranted
        }
        setupManager.markMicPermissionGranted(
            results[Manifest.permission.RECORD_AUDIO] ?: micGranted
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.setup_permissions_title),
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.setup_permissions_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Permission status rows
        PermissionRow(
            icon = Icons.Rounded.Mic,
            label = stringResource(R.string.setup_perm_microphone),
            granted = micGranted
        )
        PermissionRow(
            icon = Icons.Rounded.CameraAlt,
            label = stringResource(R.string.setup_perm_camera),
            granted = cameraGranted
        )
        PermissionRow(
            icon = Icons.Rounded.Contacts,
            label = stringResource(R.string.setup_perm_contacts),
            granted = contactsGranted
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionRow(
                icon = Icons.Rounded.Notifications,
                label = stringResource(R.string.setup_perm_notifications),
                granted = notificationsGranted
            )
        }
        PermissionRow(
            icon = Icons.Rounded.Notifications,
            label = stringResource(R.string.setup_perm_notification_listener),
            granted = notificationListenerGranted
        )

        Spacer(modifier = Modifier.height(32.dp))

        if (allGranted) {
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.setup_permission_granted))
            }
        } else {
            // Runtime permissions button (mic, camera, contacts, notifications)
            if (permissionsToRequest.isNotEmpty()) {
                Button(
                    onClick = { permissionLauncher.launch(permissionsToRequest.toTypedArray()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.setup_grant_permissions))
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Notification listener requires system settings
            if (!notificationListenerGranted) {
                Button(
                    onClick = { NotificationAccessHelper.requestPermission(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.setup_grant_notification_access))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(onClick = {
                setupManager.markMicPermissionGranted(micGranted)
                onNext()
            }) {
                Text(stringResource(R.string.setup_skip_permissions))
            }
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (granted) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (granted) MaterialTheme.colorScheme.primary
                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    }
}
