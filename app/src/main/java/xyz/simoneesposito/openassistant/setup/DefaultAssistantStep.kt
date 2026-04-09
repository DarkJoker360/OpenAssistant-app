/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.setup

import android.app.role.RoleManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.simoneesposito.openassistant.R

@Composable
fun DefaultAssistantStep(
    setupManager: SetupManager,
    onNext: () -> Unit
) {
    val context = LocalContext.current

    val roleRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        val rm = context.getSystemService(RoleManager::class.java)
        setupManager.markDefaultAssistant(rm.isRoleHeld(RoleManager.ROLE_ASSISTANT))
        onNext()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(160.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.setup_assistant_title),
            style = MaterialTheme.typography.headlineLarge,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.setup_assistant_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                    if (!roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                        val intent = roleManager.createRequestRoleIntent(
                            RoleManager.ROLE_ASSISTANT
                        )
                        roleRequest.launch(intent)
                    } else {
                        setupManager.markDefaultAssistant(true)
                        onNext()
                    }
                } else {
                    onNext()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.setup_set_default))
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(onClick = onNext) {
            Text(stringResource(R.string.setup_skip_default))
        }
    }
}
