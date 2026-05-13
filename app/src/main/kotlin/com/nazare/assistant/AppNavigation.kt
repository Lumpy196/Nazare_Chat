package com.nazare.assistant

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nazare.assistant.feature.chat.ChatScreen
import com.nazare.assistant.feature.history.HistoryScreen
import com.nazare.assistant.feature.settings.SettingsScreen

sealed class Screen(val route: String, val label: String, val title: String, val icon: ImageVector) {
    data object Chat : Screen("chat", "Chat", "对话", Icons.AutoMirrored.Filled.Chat)
    data object History : Screen("history", "History", "历史记录", Icons.Default.History)
    data object Settings : Screen("settings", "Settings", "设置", Icons.Default.Settings)
}

private const val CHAT_CONVERSATION_ROUTE = "chat/{conversationId}"
private val screens = listOf(Screen.Chat, Screen.History, Screen.Settings)

private val fadeDuration = 300

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation(windowWidthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val useRail = windowWidthSizeClass >= WindowWidthSizeClass.Medium

    val currentScreen = screens.firstOrNull { screen ->
        when (screen) {
            Screen.Chat -> currentDestination?.route?.startsWith("chat") == true
            else -> currentDestination?.hierarchy?.any { it.route == screen.route } == true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentScreen?.title ?: "Nazare") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            if (!useRail) {
                NavigationBar {
                    screens.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.label) },
                            label = { Text(screen.label) },
                            selected = when (screen) {
                                Screen.Chat -> currentDestination?.route?.startsWith("chat") == true
                                else -> currentDestination?.hierarchy?.any { it.route == screen.route } == true
                            },
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(modifier = Modifier.padding(innerPadding)) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.width(80.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    screens.forEach { screen ->
                        NavigationRailItem(
                            icon = { Icon(screen.icon, contentDescription = screen.label) },
                            label = { Text(screen.label) },
                            selected = when (screen) {
                                Screen.Chat -> currentDestination?.route?.startsWith("chat") == true
                                else -> currentDestination?.hierarchy?.any { it.route == screen.route } == true
                            },
                            onClick = {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
            NavHost(
                navController = navController,
                startDestination = Screen.Chat.route,
                modifier = Modifier.weight(1f)
            ) {
                composable(
                    route = Screen.Chat.route,
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) {
                    ChatScreen(
                        onNavigateToSettings = {
                            navController.navigate(Screen.Settings.route)
                        }
                    )
                }
                composable(
                    route = CHAT_CONVERSATION_ROUTE,
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) {
                    ChatScreen(
                        onNavigateToSettings = {
                            navController.navigate(Screen.Settings.route)
                        }
                    )
                }
                composable(
                    route = Screen.History.route,
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) {
                    HistoryScreen(
                        onConversationClick = { conversationId ->
                            navController.navigate("chat/$conversationId")
                        }
                    )
                }
                composable(
                    route = Screen.Settings.route,
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) {
                    SettingsScreen()
                }
            }
        }
    }
}
