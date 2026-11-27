package com.compsavvy.expensedown.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.compsavvy.expensedown.ui.screens.*
import com.compsavvy.expensedown.ui.theme.ExpenseTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Rounded.Home),
    Tab("transactions", "History", Icons.Rounded.ReceiptLong),
    Tab("import", "Scan", Icons.Rounded.DocumentScanner),
    Tab("reports", "Reports", Icons.Rounded.PieChart),
    Tab("profile", "Profile", Icons.Rounded.Person)
)
private val tabRoutes = tabs.map { it.route }
private val introRoutes = setOf("splash", "register", "welcome")

private fun tabIndex(route: String?): Int = tabRoutes.indexOf(route?.substringBefore('/')?.substringBefore('?'))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.glideIn(): EnterTransition {
    val a = tabIndex(initialState.destination.route)
    val b = tabIndex(targetState.destination.route)
    val dir = if (a >= 0 && b >= 0 && b < a) AnimatedContentTransitionScope.SlideDirection.Right else AnimatedContentTransitionScope.SlideDirection.Left
    return slideIntoContainer(dir, tween(420, easing = FastOutSlowInEasing)) + fadeIn(tween(420))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.glideOut(): ExitTransition {
    val a = tabIndex(initialState.destination.route)
    val b = tabIndex(targetState.destination.route)
    val dir = if (a >= 0 && b >= 0 && b < a) AnimatedContentTransitionScope.SlideDirection.Right else AnimatedContentTransitionScope.SlideDirection.Left
    return slideOutOfContainer(dir, tween(420, easing = FastOutSlowInEasing), targetOffset = { it / 3 }) + fadeOut(tween(300))
}

@Composable
fun AppRoot(vm: AppViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    ExpenseTheme(s.theme) {
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val showBar = route != null && route in tabRoutes
        val ready = route != null && route !in introRoutes
        val snackbar = remember { SnackbarHostState() }
        val view = LocalView.current

        fun go(r: String) {
            if (r in tabRoutes) nav.navigate(r) {
                popUpTo("home") { saveState = true }
                launchSingleTop = true
                restoreState = true
            } else nav.navigate(r) { launchSingleTop = true }
        }

        SideEffect {
            val window = (view.context as android.app.Activity).window
            val c = WindowCompat.getInsetsController(window, view)
            c.isAppearanceLightStatusBars = false
        }
        LaunchedEffect(Unit) { vm.toasts.collect { snackbar.showSnackbar(it) } }
        LaunchedEffect(ready) {
            if (ready) vm.events.collect { r ->
                go(r)
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                AnimatedVisibility(showBar, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route, onClick = { go(t.route) },
                                icon = {
                                    BadgedBox(badge = { if (t.route == "import" && pending.isNotEmpty()) Badge { Text("${pending.size}") } }) {
                                        Icon(t.icon, t.label)
                                    }
                                },
                                label = { Text(t.label) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            val bottom = if (showBar) padding.calculateBottomPadding() else 0.dp
            NavHost(
                nav, startDestination = "splash",
                modifier = Modifier.fillMaxSize().padding(bottom = bottom).then(if (showBar) Modifier else Modifier.navigationBarsPadding()),
                enterTransition = { glideIn() },
                exitTransition = { glideOut() },
                popEnterTransition = { slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(420, easing = FastOutSlowInEasing)) + fadeIn(tween(420)) },
                popExitTransition = { slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(420, easing = FastOutSlowInEasing)) + fadeOut(tween(300)) }
            ) {
                composable("splash") {
                    SplashScreen {
                        nav.navigate(if (vm.prefs.value.registered) "welcome" else "register") { popUpTo("splash") { inclusive = true } }
                    }
                }
                composable("register") { RegisterScreen(vm) { nav.navigate("welcome") { popUpTo("register") { inclusive = true } } } }
                composable("welcome") { WelcomeScreen(vm) { nav.navigate("home") { popUpTo("welcome") { inclusive = true } } } }
                composable("home") { HomeScreen(vm, ::go) }
                composable("transactions") { TransactionsScreen(vm, ::go, snackbar) }
                composable("import") { ImportScreen(vm, ::go) }
                composable("reports") { ReportsScreen(vm) }
                composable("profile") { ProfileScreen(vm, ::go) }
                composable("review") { ReviewScreen(vm, ::go) { nav.popBackStack() } }
                composable("limits") { LimitsScreen(vm) { nav.popBackStack() } }
                composable("recurring") { RecurringScreen(vm) { nav.popBackStack() } }
                composable("settings") { SettingsScreen(vm) { nav.popBackStack() } }
                composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    EditTxnScreen(vm, e.arguments?.getLong("id") ?: -1L) { nav.popBackStack() }
                }
            }
        }
    }
}
