/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import xyz.simoneesposito.openassistant.chat.ChatScreen
import xyz.simoneesposito.openassistant.chat.ChatViewModel
import xyz.simoneesposito.openassistant.live.LiveModeScreen
import xyz.simoneesposito.openassistant.mcp.MCPSettingsScreen
import xyz.simoneesposito.openassistant.routines.RoutinesScreen
import xyz.simoneesposito.openassistant.skills.SkillsScreen
import xyz.simoneesposito.openassistant.settings.ExperimentalScreen
import xyz.simoneesposito.openassistant.settings.PrivacyScreen
import xyz.simoneesposito.openassistant.settings.SettingsScreen
import xyz.simoneesposito.openassistant.setup.SetupWizardScreen
import xyz.simoneesposito.openassistant.ui.theme.OpenAssistantTheme

object Routes {
    const val SETUP = "setup"
    const val CHAT = "chat"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    const val ROUTINES = "routines"
    const val MCP_SETTINGS = "mcp_settings"
    const val SKILLS = "skills"
    const val LIVE = "live"
    const val EXPERIMENTAL = "experimental"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = applicationContext as? OpenAssistantApp
            ?: throw IllegalStateException("Application not properly initialized")
        val startRoute = if (app.setupManager.isSetupComplete) Routes.CHAT else Routes.SETUP

        setContent {
            OpenAssistantTheme {
                OpenAssistantNavigation(startRoute = startRoute)
            }
        }
    }
}

@Composable
fun OpenAssistantNavigation(startRoute: String) {
    val navController = rememberNavController()
    val chatViewModel: ChatViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = startRoute
    ) {
        composable(Routes.SETUP) {
            SetupWizardScreen(
                onComplete = {
                    navController.navigate(Routes.CHAT) {
                        popUpTo(Routes.SETUP) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.CHAT) {
            ChatScreen(
                viewModel = chatViewModel,
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS)
                },
                onNavigateToLive = {
                    navController.navigate(Routes.LIVE)
                }
            )
        }

        composable(Routes.LIVE) {
            LiveModeScreen(onExit = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToPrivacy = { navController.navigate(Routes.PRIVACY) },
                onNavigateToRoutines = { navController.navigate(Routes.ROUTINES) },
                onNavigateToMCP = { navController.navigate(Routes.MCP_SETTINGS) },
                onNavigateToSkills = { navController.navigate(Routes.SKILLS) },
                onNavigateToExperimental = { navController.navigate(Routes.EXPERIMENTAL) }
            )
        }

        composable(Routes.EXPERIMENTAL) {
            ExperimentalScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.MCP_SETTINGS) {
            MCPSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.PRIVACY) {
            PrivacyScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ROUTINES) {
            RoutinesScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SKILLS) {
            SkillsScreen(onBack = { navController.popBackStack() })
        }
    }
}