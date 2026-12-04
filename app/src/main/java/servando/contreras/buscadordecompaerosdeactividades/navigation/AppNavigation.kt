package servando.contreras.buscadordecompaerosdeactividades.navigation

import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import servando.contreras.buscadordecompaerosdeactividades.utils.canUseBiometrics
import servando.contreras.buscadordecompaerosdeactividades.utils.showBiometricPrompt
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.ActivityViewModel
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.AuthViewModel
import servando.contreras.buscadordecompaerosdeactividades.screens.ActivityDetailScreen
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import servando.contreras.buscadordecompaerosdeactividades.componenets.CoincideNavigationBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import servando.contreras.buscadordecompaerosdeactividades.screens.CalendarScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.ParticipationRequestsScreen
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import servando.contreras.buscadordecompaerosdeactividades.screens.ExploreScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.ForgotPasswordScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.LoginScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.NewActivityScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.RegisterScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import servando.contreras.buscadordecompaerosdeactividades.data.UserProfile
import servando.contreras.buscadordecompaerosdeactividades.screens.ProfileScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.SettingsScreen
import servando.contreras.buscadordecompaerosdeactividades.screens.StatisticsScreen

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

    fun activityDetail(id: Int) = "activity_detail/$id"
}

@Composable
fun AppNavigation(
    darkTheme: Boolean = false,
    onDarkThemeChange: (Boolean) -> Unit = {}
) {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val activityViewModel: ActivityViewModel = viewModel()
    val activities by activityViewModel.activities.collectAsState()
    val currentUserId = authViewModel.currentUser?.id
    LaunchedEffect(currentUserId) {
        activityViewModel.setCurrentUser(currentUserId)
    }
    var loginError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val biometricEnabled = authViewModel.biometricEnabled
    var registerError by remember { mutableStateOf<String?>(null) }
    var profile by rememberSaveable(stateSaver = UserProfile.Saver) { mutableStateOf(UserProfile.Sample) }
    var forgotError by remember { mutableStateOf<String?>(null) }
    fun syncProfile() {
        activityViewModel.setCurrentUser(authViewModel.currentUser?.id)
        authViewModel.currentUser?.let { u ->
            profile = UserProfile(
                fullName = u.fullName, username = u.nickname, email = u.email,
                city = "", bio = "", photoUri = u.photoUri,
                friends = 0, pendingFriendRequests = 0
            )
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val mainRoutes = setOf(Routes.EXPLORE, Routes.CALENDAR, Routes.PARTICIPATION_REQUESTS, Routes.NEW_ACTIVITY, Routes.PROFILE)
    var unavailableSection by rememberSaveable { mutableStateOf<String?>(null) }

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
                        Routes.PROFILE -> 3
                        else -> 0
                    },
                    onSelect = { index ->
                        when (index) {
                            0 -> openMainRoute(Routes.EXPLORE)
                            1 -> openMainRoute(Routes.CALENDAR)
                            2 -> unavailableSection = "Mensajes"
                            3 -> openMainRoute(Routes.PROFILE)
                        }
                    }
                )
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LOGIN,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {

            composable(Routes.LOGIN) {
                LoginScreen(
                    onLogin = { email, password ->
                        loginError = null
                        authViewModel.login(
                            email, password,
                            onSuccess = {
                                syncProfile()
                                navController.navigate(Routes.EXPLORE) {
                                    popUpTo(Routes.LOGIN) { inclusive = true }
                                }
                            },
                            onError = { loginError = it }
                        )
                    },
                    loginError = loginError,
                    onForgotPassword = { navController.navigate(Routes.FORGOT) },
                    onBiometric = {
                        val activity = context as? FragmentActivity
                        when {
                            !biometricEnabled ->
                                loginError = "La biometría está desactivada en Configuración."
                            activity == null || !canUseBiometrics(context) ->
                                loginError = "Este dispositivo no tiene huella o rostro configurados."
                            else -> showBiometricPrompt(
                                activity,
                                onSuccess = {
                                    authViewModel.loginWithBiometric(
                                        onSuccess = {
                                            syncProfile()
                                            navController.navigate(Routes.EXPLORE) {
                                                popUpTo(Routes.LOGIN) { inclusive = true }
                                            }
                                        },
                                        onError = { loginError = it }
                                    )
                                },
                                onError = { loginError = it }
                            )
                        }
                    },
                    onRegister = { registerError = null; navController.navigate(Routes.REGISTER) }
                )
            }

            composable(Routes.REGISTER) {
                RegisterScreen(
                    onBack = { navController.popBackStack() },
                    registerError = registerError,
                    onRegister = { name, nickname, gender, email, birth, password, photo, biometric ->
                        registerError = null
                        authViewModel.register(
                            name, nickname, gender, email, birth, password, photo,
                            onSuccess = {
                                authViewModel.updateBiometric(biometric)
                                syncProfile()
                                navController.navigate(Routes.EXPLORE) {
                                    popUpTo(Routes.LOGIN) { inclusive = true }
                                }
                            },
                            onError = { registerError = it }
                        )
                    }
                )
            }

            composable(Routes.FORGOT) {
                ForgotPasswordScreen(
                    onBack = { navController.popBackStack() },
                    error = forgotError,
                    onSend = { email, newPassword ->
                        forgotError = null
                        authViewModel.resetPassword(
                            email, newPassword,
                            onSuccess = { navController.popBackStack() },
                            onError = { forgotError = it }
                        )
                    }
                )
            }

            composable(Routes.EXPLORE) {
                ExploreScreen(
                    activities = activities,
                    userName = authViewModel.currentUser?.fullName.orEmpty(),
                    onNewActivity = { navController.navigate(Routes.NEW_ACTIVITY) },
                    onActivityClick = { navController.navigate(Routes.activityDetail(it)) }
                )
            }

            composable(Routes.NEW_ACTIVITY) {
                NewActivityScreen(
                    onBack = { navController.popBackStack() },
                    onPublish = { title, category, description, dateTime, place ->
                        activityViewModel.create(
                            title, category, description, dateTime, place,
                            organizer = authViewModel.currentUser?.fullName ?: "Yo",
                            creatorId = authViewModel.currentUser?.id,
                            onDone = { navController.popBackStack() }
                        )
                    }
                )
            }

            composable(Routes.CALENDAR) {
                val calendarActivities by activityViewModel.calendarActivities.collectAsState()
                CalendarScreen(
                    activities = calendarActivities,
                    onBack = { if (!navController.popBackStack()) openMainRoute(Routes.EXPLORE) },
                    onExplore = { openMainRoute(Routes.EXPLORE) },
                    onOpenActivity = { navController.navigate(Routes.activityDetail(it)) },
                    onRequests = { activityViewModel.refreshAvailableClock(); navController.navigate(Routes.PARTICIPATION_REQUESTS) { launchSingleTop = true } }
                )
            }

            composable(Routes.PARTICIPATION_REQUESTS) {
                val received by activityViewModel.receivedRequests.collectAsState()
                val sent by activityViewModel.sentRequests.collectAsState()
                val available by activityViewModel.availableActivities.collectAsState()
                val busyReq by activityViewModel.busyRequestIds.collectAsState()
                val busyAct by activityViewModel.busyActivityIds.collectAsState()
                val feedback by activityViewModel.requestFeedback.collectAsState()
                LaunchedEffect(currentUserId) { activityViewModel.refreshAvailableClock() }
                ParticipationRequestsScreen(
                    received, sent, available, busyReq, busyAct, feedback,
                    activityViewModel::clearFeedback, activityViewModel::requestParticipation, activityViewModel::updateRequestStatus,
                    { navController.navigate(Routes.activityDetail(it)) }, { openMainRoute(Routes.EXPLORE) },
                    { if (!navController.popBackStack()) openMainRoute(Routes.CALENDAR) }
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    profile = profile,
                    onEditProfile = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                    onSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                    onStatistics = { navController.navigate(Routes.STATISTICS) { launchSingleTop = true } },
                    onCalendar = { openMainRoute(Routes.CALENDAR) },
                    onNewActivity = { navController.navigate(Routes.NEW_ACTIVITY) },
                    onUnavailable = { section -> unavailableSection = section }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    profile = profile,
                    darkTheme = darkTheme,
                    biometricEnabled = biometricEnabled,
                    onDarkThemeChange = onDarkThemeChange,
                    onBiometricChange = { authViewModel.updateBiometric(it) },
                    onSave = { updated ->
                        profile = updated
                        navController.popBackStack()
                    },
                    onChangePassword = { navController.navigate(Routes.FORGOT) },
                    onLogout = {
                        authViewModel.logout()
                        activityViewModel.setCurrentUser(null)
                        navController.clearBackStack(Routes.CALENDAR)
                        navController.clearBackStack(Routes.PARTICIPATION_REQUESTS)
                        navController.clearBackStack(Routes.PROFILE)
                        navController.clearBackStack(Routes.NEW_ACTIVITY)
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.STATISTICS) {
                StatisticsScreen(onBack = { navController.popBackStack() })
            }

            composable(
                route = Routes.ACTIVITY_DETAIL,
                arguments = listOf(navArgument("activityId") { type = NavType.IntType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getInt("activityId") ?: return@composable
                val user = authViewModel.currentUser
                val activity by remember(id, user?.id) {
                    activityViewModel.detail(id, user?.id)
                }.collectAsState(initial = null)
                ActivityDetailScreen(
                    activity = activity,
                    onBack = { navController.popBackStack() },
                    onJoin = { user?.let { activityViewModel.join(id, it) } },
                    onLeave = { user?.let { activityViewModel.leave(id, it.id) } },
                    onEdit = { title, description, place ->
                        user?.let { activityViewModel.edit(id, it.id, title, description, place) }
                    },
                    onDelete = {
                        user?.let {
                            activityViewModel.delete(id, it.id) {
                                if (navController.currentBackStackEntry == backStackEntry) navController.popBackStack()
                            }
                        }
                    }
                )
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
