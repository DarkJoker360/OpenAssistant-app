/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import xyz.simoneesposito.openassistant.OpenAssistantApp

@Composable
fun SetupWizardScreen(onComplete: () -> Unit) {
    var currentStep by remember { mutableIntStateOf(0) }
    val totalSteps = 5
    val context = LocalContext.current
    val app = context.applicationContext as? OpenAssistantApp
        ?: throw IllegalStateException("Application not properly initialized")

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LinearProgressIndicator(
                progress = { (currentStep + 1).toFloat() / totalSteps },
                modifier = Modifier.fillMaxWidth()
            )

            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                },
                label = "wizard_step"
            ) { step ->
                when (step) {
                    0 -> WelcomeStep(onNext = { currentStep = 1 })
                    1 -> PermissionsStep(
                        setupManager = app.setupManager,
                        onNext = { currentStep = 2 }
                    )
                    2 -> ModelDownloadStep(
                        downloadManager = app.modelDownloadManager,
                        setupManager = app.setupManager,
                        onNext = { currentStep = 3 }
                    )
                    3 -> DefaultAssistantStep(
                        setupManager = app.setupManager,
                        onNext = { currentStep = 4 }
                    )
                    4 -> ReadyStep(onComplete = {
                        app.setupManager.markSetupComplete()
                        onComplete()
                    })
                }
            }
        }
    }
}
