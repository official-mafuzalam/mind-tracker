package com.octosync.mindtracker.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.octosync.mindtracker.R
import com.octosync.mindtracker.ads.AdsManager
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.ui.LocalSnackbarHostState
import com.octosync.mindtracker.ui.findActivity
import com.octosync.mindtracker.ui.insights.InsightsScreen
import com.octosync.mindtracker.ui.journal.JournalScreen
import com.octosync.mindtracker.ui.onboarding.OnboardingScreen
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ThemePreviews
import com.octosync.mindtracker.ui.settings.SettingsScreen
import com.octosync.mindtracker.ui.today.TodayScreen

object Routes {
    const val ONBOARDING = "onboarding"
    const val TODAY = "today"
    const val INSIGHTS = "insights"
    const val JOURNAL = "journal"
    const val SETTINGS = "settings"
}

private enum class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    TODAY(Routes.TODAY, R.string.tab_today, Icons.Rounded.WbSunny),
    INSIGHTS(Routes.INSIGHTS, R.string.tab_insights, Icons.Rounded.Insights),
    JOURNAL(Routes.JOURNAL, R.string.tab_journal, Icons.AutoMirrored.Rounded.MenuBook),
}

@Composable
fun MindTrackerNavHost(
    showOnboarding: Boolean,
    pendingMood: Mood?,
    onPendingMoodConsumed: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showDock = Tab.entries.any { it.route == currentRoute }

    fun openTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // A widget tap must land on Today even if another tab is open
    LaunchedEffect(pendingMood) {
        if (pendingMood != null && currentRoute != null && currentRoute != Routes.TODAY && currentRoute != Routes.ONBOARDING) {
            openTab(Routes.TODAY)
        }
    }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Scaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = showDock,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    FloatingDock(currentRoute = currentRoute, onSelect = ::openTab)
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = if (showOnboarding) Routes.ONBOARDING else Routes.TODAY,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(180)) },
            ) {
                composable(Routes.ONBOARDING) {
                    OnboardingScreen(onFinished = {
                        navController.navigate(Routes.TODAY) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    })
                }
                composable(Routes.TODAY) {
                    ConsentGate()
                    TodayScreen(
                        contentPadding = innerPadding,
                        pendingMood = pendingMood,
                        onPendingMoodConsumed = onPendingMoodConsumed,
                        onOpenInsights = { openTab(Routes.INSIGHTS) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    )
                }
                composable(Routes.INSIGHTS) {
                    ConsentGate()
                    InsightsScreen(contentPadding = innerPadding, onStartCheckIn = { openTab(Routes.TODAY) })
                }
                composable(Routes.JOURNAL) {
                    ConsentGate()
                    JournalScreen(contentPadding = innerPadding)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

/** Ask for ad consent only once the user is past onboarding. */
@Composable
private fun ConsentGate() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        context.findActivity()?.let { AdsManager.gatherConsent(it) }
    }
}

@Composable
private fun FloatingDock(currentRoute: String?, onSelect: (String) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 12.dp,
        ) {
            Row(Modifier.padding(6.dp).selectableGroup()) {
                Tab.entries.forEach { tab ->
                    val selected = tab.route == currentRoute
                    val background by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        label = "tabBg",
                    )
                    val content = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    val label = stringResource(tab.label)
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(background)
                            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab.route) })
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(tab.icon, contentDescription = if (selected) null else label, tint = content)
                        AnimatedVisibility(
                            visible = selected,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut(),
                        ) {
                            Text(label, color = content, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@ThemePreviews
@Composable
private fun FloatingDockPreview() {
    PreviewSurface { FloatingDock(currentRoute = Routes.INSIGHTS, onSelect = {}) }
}
