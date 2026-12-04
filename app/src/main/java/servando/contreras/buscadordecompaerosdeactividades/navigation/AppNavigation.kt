package servando.contreras.buscadordecompaerosdeactividades.navigation

import ActivityDetailScreen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideNavigationBar
import servando.contreras.buscadordecompaerosdeactividades.data.TipoNotificacion
import servando.contreras.buscadordecompaerosdeactividades.screens.CalendarScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.NotificationsScreen
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.NotificacionesViewModel
import servando.contreras.buscadordecompaerosdeactividades.screens.ExploreScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.ForgotPasswordScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.LoginScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.NewActivityScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.ParticipationDecision
import servando.contreras.buscadordecompaerosdeactividades.screens.ParticipationRequestsScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.ProfileScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.RegisterScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.SettingsScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.StatisticsScreen
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AjustesViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.EstadisticasViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.PerfilViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.SesionViewModel

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT = "forgot_password"
    const val EXPLORE = "explore"
    const val NEW_ACTIVITY = "new_activity"
    const val CALENDAR = "calendar"
    const val PARTICIPATION_REQUESTS = "participation_requests"
    const val ACTIVITY_DETAIL = "activity_detail/{activityId}"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val STATISTICS = "statistics"
    const val NOTIFICATIONS = "notifications"

    fun activityDetail(id: Int) = "activity_detail/$id"
}

private val authRoutes = setOf(Routes.LOGIN, Routes.REGISTER, Routes.FORGOT)

@Composable
fun AppNavigation(
    darkTheme: Boolean = false,
    onDarkThemeChange: (Boolean) -> Unit = {}
) {
    val ajustesViewModel: AjustesViewModel = viewModel()
    val perfilViewModel: PerfilViewModel = viewModel()
    val sesionViewModel: SesionViewModel = viewModel()
    val notificacionesViewModel: NotificacionesViewModel = viewModel()
    val ajustes by ajustesViewModel.ajustes.collectAsStateWithLifecycle()
    val noLeidas by notificacionesViewModel.noLeidas.collectAsStateWithLifecycle()
    val profile by perfilViewModel.perfil.collectAsStateWithLifecycle()
    val history by perfilViewModel.historialReciente.collectAsStateWithLifecycle()
    val sesion by sesionViewModel.estado.collectAsStateWithLifecycle()

    val ajustesCargados = ajustes ?: return
    val haySesion = ajustesCargados.usuarioActivoId != null

    val navController = rememberNavController()
    val inicio = remember { if (haySesion) Routes.EXPLORE else Routes.LOGIN }

    var elenaDecision by rememberSaveable { mutableStateOf(ParticipationDecision.PENDING) }
    var diegoDecision by rememberSaveable { mutableStateOf(ParticipationDecision.PENDING) }
    var unavailableSection by rememberSaveable { mutableStateOf<String?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val mainRoutes = setOf(
        Routes.EXPLORE, Routes.CALENDAR, Routes.PARTICIPATION_REQUESTS, Routes.NEW_ACTIVITY, Routes.NOTIFICATIONS, Routes.PROFILE
    )

    LaunchedEffect(haySesion) {
        val actual = navController.currentDestination?.route ?: return@LaunchedEffect
        val destino = when {
            haySesion && actual in authRoutes -> Routes.EXPLORE
            !haySesion && actual !in authRoutes -> Routes.LOGIN
            else -> return@LaunchedEffect
        }
        navController.navigate(destino) { popUpTo(navController.graph.id) { inclusive = true } }
    }

    fun openMainRoute(destination: String) {
        navController.navigate(destination) {
            popUpTo(Routes.EXPLORE) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (route in mainRoutes) {
                CoincideNavigationBar(
                    selectedTab = when (route) {
                        Routes.CALENDAR, Routes.PARTICIPATION_REQUESTS -> 1
                        Routes.NOTIFICATIONS -> 2
                        Routes.PROFILE -> 3
                        else -> 0
                    },
                    onSelect = { index ->
                        when (index) {
                            0 -> openMainRoute(Routes.EXPLORE)
                            1 -> openMainRoute(Routes.CALENDAR)
                            2 -> openMainRoute(Routes.NOTIFICATIONS)
                            3 -> openMainRoute(Routes.PROFILE)
                        }
                    },
                    notificationCount = noLeidas
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = inicio,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {

            composable(Routes.LOGIN) {
                LoginScreen(
                    error = sesion.error,
                    cargando = sesion.cargando,
                    onLogin = sesionViewModel::iniciarSesion,
                    onClearError = sesionViewModel::limpiarError,
                    onForgotPassword = { navController.navigate(Routes.FORGOT) },
                    onBiometric = { },
                    onRegister = {
                        sesionViewModel.limpiarError()
                        navController.navigate(Routes.REGISTER)
                    }
                )
            }

            composable(Routes.REGISTER) {
                RegisterScreen(
                    error = sesion.error,
                    cargando = sesion.cargando,
                    onBack = {
                        sesionViewModel.limpiarError()
                        navController.popBackStack()
                    },
                    onRegister = sesionViewModel::registrar,
                    onClearError = sesionViewModel::limpiarError
                )
            }

            composable(Routes.FORGOT) {
                ForgotPasswordScreen(
                    onBack = { navController.popBackStack() },
                    onSend = { navController.popBackStack() }
                )
            }

            composable(Routes.EXPLORE) {
                ExploreScreen(
                    onNewActivity = { navController.navigate(Routes.NEW_ACTIVITY) },
                    firstName = profile?.firstName.orEmpty(),
                    city = profile?.city.orEmpty(),
                    initials = profile?.initials.orEmpty()
                )
            }

            composable(Routes.NEW_ACTIVITY) {
                NewActivityScreen(
                    onBack = { navController.popBackStack() },
                    onPublish = { navController.popBackStack() }
                )
            }

            composable(Routes.CALENDAR) {
                CalendarScreen(
                    onBack = { navController.popBackStack() },
                    onRequests = { navController.navigate(Routes.PARTICIPATION_REQUESTS) { launchSingleTop = true } }
                )
            }

            composable(Routes.PARTICIPATION_REQUESTS) {
                ParticipationRequestsScreen(
                    decisions = listOf(elenaDecision, diegoDecision),
                    onDecision = { index, decision ->
                        if (index == 0) elenaDecision = decision else diegoDecision = decision
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.NOTIFICATIONS) {
                val notificaciones by notificacionesViewModel.notificaciones.collectAsStateWithLifecycle()
                notificaciones?.let { lista ->
                    NotificationsScreen(
                        notificaciones = lista,
                        noLeidas = noLeidas,
                        onOpen = { notificacion ->
                            notificacionesViewModel.marcarLeida(notificacion.id)
                            when (notificacion.tipo) {
                                TipoNotificacion.PARTICIPACION ->
                                    navController.navigate(Routes.PARTICIPATION_REQUESTS) { launchSingleTop = true }
                                TipoNotificacion.RECORDATORIO -> openMainRoute(Routes.CALENDAR)
                                TipoNotificacion.ESTADISTICAS ->
                                    navController.navigate(Routes.STATISTICS) { launchSingleTop = true }
                                TipoNotificacion.BIENVENIDA ->
                                    navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                                TipoNotificacion.AMISTAD -> Unit
                            }
                        },
                        onRespond = notificacionesViewModel::responderAmistad,
                        onMarkAllRead = notificacionesViewModel::marcarTodasLeidas
                    )
                }
            }

            composable(Routes.PROFILE) {
                val perfilActual = profile ?: return@composable
                ProfileScreen(
                    profile = perfilActual,
                    history = history,
                    onEditProfile = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                    onSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                    onStatistics = { navController.navigate(Routes.STATISTICS) { launchSingleTop = true } },
                    onCalendar = { openMainRoute(Routes.CALENDAR) },
                    onNewActivity = { navController.navigate(Routes.NEW_ACTIVITY) },
                    onLogout = sesionViewModel::cerrarSesion,
                    onUnavailable = { section -> unavailableSection = section }
                )
            }

            composable(Routes.SETTINGS) {
                val perfilActual = profile ?: return@composable
                SettingsScreen(
                    profile = perfilActual,
                    darkTheme = darkTheme,
                    biometricEnabled = ajustesCargados.biometria,
                    onDarkThemeChange = onDarkThemeChange,
                    onBiometricChange = ajustesViewModel::cambiarBiometria,
                    onSave = { updated, avisar ->
                        perfilViewModel.guardarPerfil(updated) { error ->
                            avisar(error)
                            if (error == null) navController.popBackStack()
                        }
                    },
                    onChangePassword = { navController.navigate(Routes.FORGOT) },
                    onLogout = sesionViewModel::cerrarSesion,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.STATISTICS) {
                val estadisticasViewModel: EstadisticasViewModel = viewModel()
                val state by estadisticasViewModel.uiState.collectAsStateWithLifecycle()
                state?.let { estado ->
                    StatisticsScreen(
                        state = estado,
                        onPeriodChange = estadisticasViewModel::elegirPeriodo,
                        onCustomRange = estadisticasViewModel::elegirRango,
                        onBack = { navController.popBackStack() }
                    )
                }
            }

            composable(
                route = Routes.ACTIVITY_DETAIL,
                arguments = listOf(navArgument("activityId") { type = NavType.IntType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getInt("activityId") ?: return@composable
                ActivityDetailScreen(activityId = id, onBack = { navController.popBackStack() })
            }
        }
    }

    unavailableSection?.let { section ->
        AlertDialog(
            onDismissRequest = { unavailableSection = null },
            title = { Text(section) },
            text = { Text("Esta sección todavía no está disponible.") },
            confirmButton = {
                TextButton(onClick = { unavailableSection = null }) { Text("Cerrar") }
            }
        )
    }
}
