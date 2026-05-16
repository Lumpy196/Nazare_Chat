package com.nazare.assistant

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.res.stringResource
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    data object Chat : Screen("chat", "Chat", Icons.AutoMirrored.Filled.Chat)
    data object History : Screen("history", "History", Icons.Default.History)
    data object Settings : Screen("settings", "Settings", Icons.Default.Settings)
}

private const val CHAT_CONVERSATION_ROUTE = "chat/{conversationId}"
private val screens = listOf(Screen.Chat, Screen.History, Screen.Settings)
private val fadeDuration = 300

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val currentScreen = screens.firstOrNull { screen ->
        when (screen) {
            Screen.Chat -> currentDestination?.route?.startsWith("chat") == true
            else -> currentDestination?.hierarchy?.any { it.route == screen.route } == true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.fillMaxWidth(0.82f)) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                screens.forEach { screen ->
                    val selected = when (screen) {
                        Screen.Chat -> currentDestination?.route?.startsWith("chat") == true
                        else -> currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    }
                    NavigationDrawerItem(
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label, style = MaterialTheme.typography.bodyLarge) },
                        selected = selected,
                        shape = RoundedCornerShape(0),
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                            scope.launch { drawerState.close() }
                        }
                    )
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentScreen?.label ?: stringResource(R.string.app_name)) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.menu_open))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )
            },
            contentWindowInsets = WindowInsets.statusBars
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Screen.Chat.route,
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            ) {
                composable(
                    route = Screen.Chat.route,
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) { ChatScreen(onNavigateToSettings = { navController.navigate(Screen.Settings.route) }) }
                composable(
                    route = CHAT_CONVERSATION_ROUTE,
                    arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) { ChatScreen(onNavigateToSettings = { navController.navigate(Screen.Settings.route) }) }
                composable(
                    route = Screen.History.route,
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) { HistoryScreen(onConversationClick = { convId -> navController.navigate("chat/$convId") }) }
                composable(
                    route = Screen.Settings.route,
                    enterTransition = { fadeIn(animationSpec = tween(fadeDuration)) },
                    exitTransition = { fadeOut(animationSpec = tween(fadeDuration)) }
                ) { SettingsScreen() }
            }
        }
    }
}
