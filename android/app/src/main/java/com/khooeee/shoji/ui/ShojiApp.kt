package com.khooeee.shoji.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.khooeee.shoji.ShojiApplication
import com.khooeee.shoji.ui.components.ServerTrustDialog
import com.khooeee.shoji.ui.screens.HostListScreen
import com.khooeee.shoji.ui.screens.SessionScreen

private object Routes {
    const val Hosts = "hosts"
    const val Sessions = "sessions"
}

@Composable
fun ShojiApp() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as ShojiApplication }
    val sessionManager = app.sessionManager
    val openSessions by sessionManager.sessions.collectAsStateWithLifecycle()
    val trustQuestion by app.serverTrust.question.collectAsStateWithLifecycle()

    val hostListViewModel: HostListViewModel = viewModel(
        factory = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                return HostListViewModel(app) as T
            }
        },
    )

    fun goToSessions() {
        navController.navigate(Routes.Sessions) {
            launchSingleTop = true
        }
    }

    NavHost(navController = navController, startDestination = Routes.Hosts) {
        composable(Routes.Hosts) {
            HostListScreen(
                viewModel = hostListViewModel,
                openSessionCount = openSessions.size,
                onConnect = { profile ->
                    sessionManager.queueOpen(profile)
                    goToSessions()
                },
                onOpenSessions = { goToSessions() },
            )
        }
        composable(Routes.Sessions) {
            SessionScreen(
                sessionManager = sessionManager,
                serverTrust = app.serverTrust,
                loadPassword = { id -> hostListViewModel.passwordFor(id) },
                onLeaveToHosts = {
                    if (!navController.popBackStack(Routes.Hosts, inclusive = false)) {
                        navController.navigate(Routes.Hosts) {
                            popUpTo(Routes.Sessions) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
    }

    trustQuestion?.let { ServerTrustDialog(it) }
}
