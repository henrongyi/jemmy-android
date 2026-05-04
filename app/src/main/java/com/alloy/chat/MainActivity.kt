package com.alloy.chat

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.alloy.chat.core.datastore.PreferencesManager
import com.alloy.chat.core.datastore.ThemeMode
import com.alloy.chat.core.datastore.ThemePalette
import com.alloy.chat.feature.chat.ConversationScreen
import com.alloy.chat.feature.conversation.ConversationListViewModel
import com.alloy.chat.feature.conversation.ConversationHistoryScreen
import com.alloy.chat.feature.home.HomeScreen
import com.alloy.chat.feature.settings.ProviderDetailScreen
import com.alloy.chat.feature.settings.ProviderListScreen
import com.alloy.chat.feature.settings.SkillSettingsScreen
import com.alloy.chat.feature.settings.SettingsScreen
import com.alloy.chat.ui.navigation.Routes
import com.alloy.chat.ui.theme.AlloyTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var prefsManager: PreferencesManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by prefsManager.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val themePalette by prefsManager.themePalette.collectAsState(initial = ThemePalette.CLAUDE)

            AlloyTheme(themeMode = themeMode, themePalette = themePalette) {
                AlloyMain()
            }
        }
    }
}

@Composable
fun AlloyMain() {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val convListVM: ConversationListViewModel = hiltViewModel()
    val pageTransition = tween<IntOffset>(durationMillis = 280, easing = FastOutSlowInEasing)
    val fadeTransition = tween<Float>(durationMillis = 180, easing = FastOutSlowInEasing)
    val bgColor = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val activity = context as? Activity
    SideEffect {
        activity?.window?.setBackgroundDrawable(ColorDrawable(bgColor.toArgb()))
    }

    fun navigateRoot(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun routeOrder(route: String?): Int = when {
        route == Routes.HISTORY -> 0
        route == Routes.BOOT -> 1
        route == Routes.HOME -> 1
        route?.startsWith("conversation/") == true || route == Routes.CONVERSATION -> 1
        route == Routes.SETTINGS -> 2
        route == Routes.PROVIDER_LIST || route?.startsWith("provider_detail/") == true -> 3
        route == Routes.SKILLS -> 3
        else -> 1
    }

    fun isForward(initial: NavBackStackEntry, target: NavBackStackEntry): Boolean =
        routeOrder(target.destination.route) >= routeOrder(initial.destination.route)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavHost(
            navController = navController,
            startDestination = Routes.BOOT,
            enterTransition = {
                val forward = isForward(initialState, targetState)
                slideInHorizontally(pageTransition) { width -> if (forward) width else -width / 3 } +
                    fadeIn(fadeTransition)
            },
            exitTransition = {
                val forward = isForward(initialState, targetState)
                slideOutHorizontally(pageTransition) { width -> if (forward) -width / 3 else width } +
                    fadeOut(fadeTransition)
            },
            popEnterTransition = {
                val forward = isForward(initialState, targetState)
                slideInHorizontally(pageTransition) { width -> if (forward) width else -width / 3 } +
                    fadeIn(fadeTransition)
            },
            popExitTransition = {
                val forward = isForward(initialState, targetState)
                slideOutHorizontally(pageTransition) { width -> if (forward) -width / 3 else width } +
                    fadeOut(fadeTransition)
            }
        ) {
            composable(Routes.BOOT) {
                LaunchedEffect(Unit) {
                    val id = convListVM.createNewSuspending()
                    navController.navigate(Routes.conversation(id)) {
                        popUpTo(Routes.BOOT) { inclusive = true }
                    }
                }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onMenuClick = { navController.navigate(Routes.HISTORY) },
                    onSendMessage = { text, provider, modelId ->
                        scope.launch {
                            val id = if (!provider.isNullOrBlank() && !modelId.isNullOrBlank()) {
                                convListVM.createNewWithModelSuspending(provider, modelId)
                            } else {
                                convListVM.createNewSuspending()
                            }
                            navController.navigate(Routes.conversation(id, text, provider, modelId))
                        }
                    },
                    onModelSelect = { _, _ ->
                        // HomeViewModel persists the selection; do not create an empty conversation just for picking a model.
                    }
                )
            }
            composable(Routes.HISTORY) {
                ConversationHistoryScreen(
                    onBack = {
                        if (!navController.popBackStack()) navigateRoot(Routes.HOME)
                    },
                    onMenuClick = {
                        if (!navController.popBackStack()) navigateRoot(Routes.HOME)
                    },
                    onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                    onConversationClick = { id -> navController.navigate(Routes.conversation(id)) },
                    onNewConversation = {
                        scope.launch {
                            val id = convListVM.createNewSuspending()
                            navController.navigate(Routes.conversation(id))
                        }
                    }
                )
            }
            composable(
                Routes.CONVERSATION,
                arguments = listOf(
                    navArgument("conversationId") { type = NavType.LongType; defaultValue = 0L },
                    navArgument("initialText") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("provider") { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("modelId") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) {
                ConversationScreen(onBack = {
                    if (!navController.popBackStack()) navigateRoot(Routes.HOME)
                },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenConversation = { },
                    onNewConversation = {
                        scope.launch {
                            val id = convListVM.createNewSuspending()
                            navController.navigate(Routes.conversation(id)) {
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = {
                        if (!navController.popBackStack()) navigateRoot(Routes.HOME)
                    },
                    onOpenProviders = { navController.navigate(Routes.PROVIDER_LIST) },
                    onOpenSkills = { navController.navigate(Routes.SKILLS) }
                )
            }
            composable(Routes.SKILLS) {
                SkillSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.PROVIDER_LIST) {
                ProviderListScreen(
                    onBack = { navController.popBackStack() },
                    onProviderClick = { id -> navController.navigate(Routes.providerDetail(id)) },
                    onAddCustom = { navController.navigate(Routes.providerDetail("new")) }
                )
            }
            composable(
                Routes.PROVIDER_DETAIL,
                arguments = listOf(navArgument("providerId") { type = NavType.StringType })
            ) { backStackEntry ->
                val pid = backStackEntry.arguments?.getString("providerId")?.let {
                    if (it == "new") null else it
                }
                ProviderDetailScreen(providerId = pid, onBack = { navController.popBackStack() })
            }
        }
    }
}
