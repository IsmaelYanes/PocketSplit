package com.develop.pocketsplit

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.develop.pocketsplit.ui.components.BottomNavigationBar
import com.develop.pocketsplit.ui.navigation.Routes
import com.develop.pocketsplit.ui.screen.AccessibilityScreen
import com.develop.pocketsplit.ui.screen.AccountScreen
import com.develop.pocketsplit.ui.screen.AppearanceScreen
import com.develop.pocketsplit.ui.screen.FinanceScreen
import com.develop.pocketsplit.ui.screen.HomeScreen
import com.develop.pocketsplit.ui.screen.LoginScreen
import com.develop.pocketsplit.ui.screen.SettingsScreen
import com.develop.pocketsplit.ui.screen.StatisticsScreen
import com.develop.pocketsplit.ui.theme.PocketSplitTheme
import com.develop.pocketsplit.ui.viewmodel.AuthViewModel
import com.develop.pocketsplit.ui.viewmodel.SettingsEvent
import com.develop.pocketsplit.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Ámbito de la Activity: las preferencias se comparten entre el tema y Ajustes.
            val settingsViewModel: SettingsViewModel = viewModel()
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = settings.themeMode.isDark(isSystemInDarkTheme())

            // Los iconos de las barras del sistema deben seguir el tema de la app, no el del sistema.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        AndroidColor.TRANSPARENT,
                        AndroidColor.TRANSPARENT
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        LIGHT_NAV_SCRIM,
                        DARK_NAV_SCRIM
                    ) { darkTheme }
                )
                onDispose { }
            }

            PocketSplitTheme(settings = settings, darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val nav = rememberNavController()
                    // Ámbito de la Activity: la sesión se comparte entre Login, Ajustes y Cuenta.
                    val authViewModel: AuthViewModel = viewModel()
                    // Se calcula una sola vez: cambiarlo en recomposición recrearía el grafo.
                    val startDestination = remember {
                        if (authViewModel.shouldSkipLogin) Routes.HOME else Routes.LOGIN
                    }
                    val currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route
                    val reduceMotion = settings.reduceMotion

                    // Avisos temporales a nivel de app: sobreviven al cambio de pantalla, así el
                    // usuario puede deshacer aunque navegue mientras el aviso sigue visible.
                    val snackbarHostState = remember { SnackbarHostState() }
                    val resetDoneMessage = stringResource(R.string.settings_reset_done)
                    val resetAlreadyMessage = stringResource(R.string.settings_reset_already_default)
                    val undoLabel = stringResource(R.string.settings_reset_undo)

                    // collectLatest: un evento nuevo sustituye al aviso anterior en lugar de encolarse.
                    LaunchedEffect(settingsViewModel) {
                        settingsViewModel.events.collectLatest { event ->
                            when (event) {
                                SettingsEvent.PreferencesReset -> {
                                    val result = snackbarHostState.showSnackbar(
                                        message = resetDoneMessage,
                                        actionLabel = undoLabel,
                                        withDismissAction = true,
                                        duration = SnackbarDuration.Long
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        settingsViewModel.undoReset()
                                    }
                                }

                                SettingsEvent.PreferencesAlreadyDefault ->
                                    snackbarHostState.showSnackbar(message = resetAlreadyMessage)
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            if (currentRoute != null && currentRoute != Routes.LOGIN) {
                                BottomNavigationBar(
                                    currentRoute = currentRoute,
                                    onNavigate = { route ->
                                        nav.navigate(route) {
                                            popUpTo(Routes.HOME)
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = nav,
                            startDestination = startDestination,
                            modifier = Modifier.padding(innerPadding),
                            // Sin animaciones si el usuario lo pidió (WCAG 2.3.3).
                            enterTransition = {
                                if (reduceMotion) EnterTransition.None
                                else fadeIn(animationSpec = tween(700))
                            },
                            exitTransition = {
                                if (reduceMotion) ExitTransition.None
                                else fadeOut(animationSpec = tween(700))
                            }
                        ) {
                            composable(Routes.LOGIN) {
                                LoginScreen(
                                    viewModel = authViewModel,
                                    onContinue = { nav.goHomeClearingStack() },
                                    onContinueAsGuest = { nav.goHomeClearingStack() }
                                )
                            }
                            composable(Routes.HOME) {
                                HomeScreen(onNavigateToFinance = { id -> nav.navigate(Routes.finance(id)) })
                            }
                            composable(
                                route = Routes.FINANCE,
                                arguments = listOf(navArgument(Routes.FINANCE_ID_ARG) { type = NavType.StringType })
                            ) {
                                FinanceScreen(onBack = { nav.popBackStack() })
                            }
                            composable(Routes.STATISTICS) {
                                StatisticsScreen()
                            }
                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    viewModel = authViewModel,
                                    onOpenAccount = { nav.navigate(Routes.SETTINGS_ACCOUNT) },
                                    onOpenAppearance = { nav.navigate(Routes.SETTINGS_APPEARANCE) },
                                    onOpenAccessibility = { nav.navigate(Routes.SETTINGS_ACCESSIBILITY) },
                                    onResetPreferences = settingsViewModel::resetToDefaults,
                                    // Cerrar sesión: vuelve al acceso sin historial.
                                    onSignedOut = { nav.goToLoginClearingStack() },
                                    // Invitado que quiere iniciar sesión o crear cuenta: se puede volver atrás.
                                    onSignIn = {
                                        nav.navigate(Routes.LOGIN) { launchSingleTop = true }
                                    }
                                )
                            }
                            composable(Routes.SETTINGS_ACCOUNT) {
                                AccountScreen(
                                    viewModel = authViewModel,
                                    onBack = { nav.popBackStack() },
                                    onSignedOut = { nav.goToLoginClearingStack() }
                                )
                            }
                            composable(Routes.SETTINGS_APPEARANCE) {
                                AppearanceScreen(
                                    settingsViewModel = settingsViewModel,
                                    onBack = { nav.popBackStack() }
                                )
                            }
                            composable(Routes.SETTINGS_ACCESSIBILITY) {
                                AccessibilityScreen(
                                    settingsViewModel = settingsViewModel,
                                    onBack = { nav.popBackStack() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        // Mismos valores que usa enableEdgeToEdge() por defecto para la barra de 3 botones.
        val LIGHT_NAV_SCRIM = AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DARK_NAV_SCRIM = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}

/** Va a Inicio dejando como única pantalla en la pila (evita volver al login con "atrás"). */
private fun NavController.goHomeClearingStack() {
    navigate(Routes.HOME) {
        popUpTo(graph.id) { inclusive = true }
    }
}

/** Va al acceso vaciando la pila: tras cerrar sesión o borrar la cuenta no se puede volver atrás. */
private fun NavController.goToLoginClearingStack() {
    navigate(Routes.LOGIN) {
        popUpTo(graph.id) { inclusive = true }
    }
}