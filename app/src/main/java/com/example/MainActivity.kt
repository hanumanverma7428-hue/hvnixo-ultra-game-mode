package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.i18n.HvnixoStrings
import com.example.i18n.LocalHvnixoStrings
import com.example.i18n.LocaleContextHelper
import com.example.service.GamingSessionStateHolder
import com.example.service.HvnixoLifecycleController
import com.example.ui.components.LaunchSplashOverlay
import com.example.ui.navigation.Routes
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EsportsScreen
import com.example.ui.screens.GameProfileScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.OfflineBotScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PerformanceScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TelemetryVisualizationScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VoiceAudioScreen
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.HvnixoTheme
import com.example.ui.viewmodel.HvnixoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: HvnixoViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()
            val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

            var showLaunchSplash by remember {
                mutableStateOf(!GamingSessionStateHolder.hasPlayedLaunchSplash)
            }

            val context = LocalContext.current
            val localizedCtx = remember(context, settings.language) {
                LocaleContextHelper.localizedContext(context, settings.language)
            }
            val activeStrings = remember(localizedCtx) {
                HvnixoStrings.fromContext(localizedCtx)
            }
            val layoutDir = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalHvnixoStrings provides activeStrings,
                LocalLayoutDirection provides layoutDir
            ) {
                HvnixoTheme(themeMode = settings.themeMode) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (settingsLoaded) {
                            HvnixoAppShell(
                                viewModel = viewModel,
                                languageSelected = settings.languageSelected,
                                onboardingCompleted = settings.onboardingCompleted,
                                uiMessage = uiMessage,
                                onMessageShown = { viewModel.clearUiMessage() },
                                onExitAndStopEverything = {
                                    viewModel.exitAppAndStopEverything {
                                        finishAndRemoveTask()
                                    }
                                }
                            )
                        }
                        if (showLaunchSplash) {
                            LaunchSplashOverlay(
                                onFinished = {
                                    GamingSessionStateHolder.hasPlayedLaunchSplash = true
                                    showLaunchSplash = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        GamingSessionStateHolder.isAppInForeground = true
        (application as? HvnixoApplication)?.startTelemetryIfNeeded()
    }

    override fun onStop() {
        super.onStop()
        GamingSessionStateHolder.isAppInForeground = false
        if (isFinishing && !isChangingConfigurations) {
            HvnixoLifecycleController.onMainAppTaskClosing(applicationContext)
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            GamingSessionStateHolder.isAppInForeground = false
            if (isFinishing) {
                HvnixoLifecycleController.onMainAppTaskClosing(applicationContext)
            }
        }
        super.onDestroy()
    }
}

private data class BottomTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun HvnixoAppShell(
    viewModel: HvnixoViewModel,
    languageSelected: Boolean,
    onboardingCompleted: Boolean,
    uiMessage: String?,
    onMessageShown: () -> Unit,
    onExitAndStopEverything: () -> Unit
) {
    val strings = LocalHvnixoStrings.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiMessage) {
        if (uiMessage != null) {
            snackbarHostState.showSnackbar(uiMessage)
            onMessageShown()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val topLevelTabs = remember(strings) {
        listOf(
            BottomTabItem(
                route = Routes.DASHBOARD,
                label = strings.navDashboard,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_dashboard"
            ),
            BottomTabItem(
                route = Routes.ESPORTS,
                label = strings.navEsports,
                selectedIcon = Icons.Rounded.SportsEsports,
                unselectedIcon = Icons.Outlined.SportsEsports,
                testTag = "nav_esports"
            ),
            BottomTabItem(
                route = Routes.TOOLS,
                label = strings.navTools,
                selectedIcon = Icons.Rounded.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_tools"
            ),
            BottomTabItem(
                route = Routes.VOICE_AUDIO,
                label = strings.navVoiceAudio,
                selectedIcon = Icons.Rounded.GraphicEq,
                unselectedIcon = Icons.Outlined.GraphicEq,
                testTag = "nav_voice_audio"
            ),
            BottomTabItem(
                route = Routes.PERFORMANCE,
                label = strings.navPerformance,
                selectedIcon = Icons.Rounded.Speed,
                unselectedIcon = Icons.Outlined.Speed,
                testTag = "nav_performance"
            )
        )
    }

    val showChrome = currentRoute in topLevelTabs.map { it.route }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (showChrome && settings.showActivationNavShortcut) {
                        QuickActivationNavShortcutBar(
                            isGameModeActive = activeSession.isActive,
                            isSidebarReady = activeSession.sidebarStandbyActive || activeSession.isActive,
                            onToggleGameMode = {
                                if (activeSession.isActive) {
                                    viewModel.stopGamingModeAndRestore()
                                } else {
                                    viewModel.startUniversalGamingMode()
                                }
                            },
                            onOpenFloatingAssistant = { viewModel.toggleAssistantOverlay() }
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        val startDest = remember {
                            when {
                                !languageSelected && !onboardingCompleted -> Routes.LANGUAGE_SETUP
                                !onboardingCompleted -> Routes.ONBOARDING
                                else -> Routes.DASHBOARD
                            }
                        }
                        NavHost(
                            navController = navController,
                            startDestination = startDest
                        ) {
                        composable(Routes.LANGUAGE_SETUP) {
                            LanguageSelectionScreen(
                                viewModel = viewModel,
                                isFirstLaunch = true,
                                onContinue = {
                                    val nextRoute = if (settings.onboardingCompleted) Routes.DASHBOARD else Routes.ONBOARDING
                                    navController.navigate(nextRoute) {
                                        popUpTo(Routes.LANGUAGE_SETUP) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable(Routes.LANGUAGE_SETTINGS) {
                            LanguageSelectionScreen(
                                viewModel = viewModel,
                                isFirstLaunch = false,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.ONBOARDING) {
                            OnboardingScreen(
                                viewModel = viewModel,
                                onFinished = {
                                    navController.navigate(Routes.DASHBOARD) {
                                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                viewModel = viewModel,
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onOpenGameProfile = { pkg ->
                                    navController.navigate(Routes.gameProfile(pkg))
                                },
                                onOpenTools = { navigateToTab(Routes.TOOLS) },
                                onOpenTelemetryCharts = { navController.navigate(Routes.TELEMETRY_CHARTS) },
                                onOpenOfflineBot = { navController.navigate(Routes.OFFLINE_BOT) },
                                onExitApp = onExitAndStopEverything
                            )
                        }
                        composable(Routes.ESPORTS) {
                            EsportsScreen(
                                viewModel = viewModel,
                                onOpenGameProfile = { pkg ->
                                    navController.navigate(Routes.gameProfile(pkg))
                                }
                            )
                        }
                        composable(Routes.TOOLS) {
                            ToolsScreen(
                                viewModel = viewModel,
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onExitApp = onExitAndStopEverything
                            )
                        }
                        composable(Routes.VOICE_AUDIO) {
                            VoiceAudioScreen(viewModel = viewModel)
                        }
                        composable(Routes.PERFORMANCE) {
                            PerformanceScreen(
                                viewModel = viewModel,
                                onOpenTelemetryCharts = { navController.navigate(Routes.TELEMETRY_CHARTS) }
                            )
                        }
                        composable(Routes.TELEMETRY_CHARTS) {
                            TelemetryVisualizationScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(Routes.OFFLINE_BOT) {
                            OfflineBotScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onNavigateRoute = { target ->
                                    if (target in topLevelTabs.map { it.route }) {
                                        navigateToTab(target)
                                    } else {
                                        navController.navigate(target)
                                    }
                                }
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onOpenLanguagePicker = { navController.navigate(Routes.LANGUAGE_SETTINGS) },
                                onExitApp = onExitAndStopEverything
                            )
                        }
                        composable(
                            route = Routes.GAME_PROFILE,
                            arguments = listOf(
                                navArgument("packageName") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val encodedPkg = backStackEntry.arguments?.getString("packageName") ?: ""
                            val decodedPkg = Uri.decode(encodedPkg)
                            GameProfileScreen(
                                packageName = decodedPkg,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActivationNavShortcutBar(
    isGameModeActive: Boolean,
    isSidebarReady: Boolean,
    onToggleGameMode: () -> Unit,
    onOpenFloatingAssistant: () -> Unit
) {
    val strings = LocalHvnixoStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isGameModeActive) EmeraldSoft else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isGameModeActive) EmeraldActive.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                onClick = onToggleGameMode,
                shape = RoundedCornerShape(50),
                color = if (isGameModeActive) EmeraldActive else MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("nav_quick_activation_shortcut")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isGameModeActive) Icons.Rounded.Stop else Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isGameModeActive) strings.gameModeOnShort else strings.gameModeOffShort,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (isSidebarReady) EmeraldActive else MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.size(8.dp)
                ) {}
                Spacer(modifier = Modifier.width(6.dp))
                IconButton(
                    onClick = onOpenFloatingAssistant,
                    modifier = Modifier.testTag("nav_open_floating_assistant_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = strings.openAssistantOverlay,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
