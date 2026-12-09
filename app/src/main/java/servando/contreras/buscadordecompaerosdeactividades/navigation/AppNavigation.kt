package servando.contreras.buscadordecompaerosdeactividades.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import servando.contreras.buscadordecompaerosdeactividades.screens.ActivityDetailRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.CalendarRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.ExploreRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.ForgotPasswordRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.LoginRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.NewActivityRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.NotificationsRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.ParticipationRequestsRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.ProfileRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.RegisterRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.SettingsRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.StatisticsRoute
import servando.contreras.buscadordecompaerosdeactividades.screens.FriendsRoute

/**
 * El mapa de la app: qué pantalla abre cada ruta y a dónde lleva cada botón.
 * Aquí no hay lógica ni datos: eso vive en los ViewModels de cada pantalla.
 */
@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { BarraInferior(navController) }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LOGIN,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            // ---------- Inicio de sesión ----------
            composable(Routes.LOGIN) {
                LoginRoute(
                    onLoggedIn = { navController.entrarALaApp() },
                    onForgotPassword = { navController.abrir(Routes.FORGOT) },
                    onRegister = { navController.abrir(Routes.REGISTER) }
                )
            }
            composable(Routes.REGISTER) {
                RegisterRoute(
                    onBack = { navController.popBackStack() },
                    onRegistered = { navController.entrarALaApp() }
                )
            }
            composable(Routes.FORGOT) {
                ForgotPasswordRoute(
                    onBack = { navController.popBackStack() },
                    onPasswordChanged = { navController.popBackStack() }
                )
            }

            // ---------- Actividades ----------
            composable(Routes.EXPLORE) {
                ExploreRoute(
                    onNewActivity = { navController.abrir(Routes.NEW_ACTIVITY) },
                    onOpenActivity = { id -> navController.abrir(Routes.activityDetail(id)) }
                )
            }
            composable(Routes.NEW_ACTIVITY) {
                NewActivityRoute(
                    onBack = { navController.popBackStack() },
                    onPublished = { navController.popBackStack() }
                )
            }
            composable(Routes.CALENDAR) {
                CalendarRoute(
                    onBack = { navController.volverO(Routes.EXPLORE) },
                    onExplore = { navController.abrirPestana(Routes.EXPLORE) },
                    onOpenActivity = { id -> navController.abrir(Routes.activityDetail(id)) },
                    onRequests = { navController.abrir(Routes.PARTICIPATION_REQUESTS) }
                )
            }
            composable(Routes.PARTICIPATION_REQUESTS) {
                ParticipationRequestsRoute(
                    onOpenActivity = { id -> navController.abrir(Routes.activityDetail(id)) },
                    onExplore = { navController.abrirPestana(Routes.EXPLORE) },
                    onBack = { navController.volverO(Routes.CALENDAR) },
                    onOpenCalendar = { navController.abrirPestana(Routes.CALENDAR) }
                )
            }
            composable(
                route = Routes.ACTIVITY_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_ACTIVITY_ID) { type = NavType.IntType })
            ) { entrada ->
                ActivityDetailRoute(
                    activityId = entrada.arguments?.getInt(Routes.ARG_ACTIVITY_ID) ?: return@composable,
                    onBack = { navController.popBackStack() },
                    onDeleted = { navController.popBackStack(Routes.ACTIVITY_DETAIL, inclusive = true) }
                )
            }

            // ---------- Perfil ----------
            composable(Routes.PROFILE) {
                ProfileRoute(
                    onSettings = { navController.abrir(Routes.SETTINGS) },
                    onStatistics = { navController.abrir(Routes.STATISTICS) },
                    onCalendar = { navController.abrirPestana(Routes.CALENDAR) },
                    onNewActivity = { navController.abrir(Routes.NEW_ACTIVITY) },
                    onExplore = { navController.abrirPestana(Routes.EXPLORE) },
                    onOpenActivity = { id -> navController.abrir(Routes.activityDetail(id)) },
                    onFriends = { navController.abrir(Routes.FRIENDS) },
                    onLoggedOut = { navController.irAlLogin() }
                )
            }
            composable(Routes.FRIENDS) {
                FriendsRoute(onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsRoute(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onChangePassword = { navController.abrir(Routes.FORGOT) },
                    onLoggedOut = { navController.irAlLogin() }
                )
            }
            composable(Routes.STATISTICS) {
                StatisticsRoute(onBack = { navController.popBackStack() })
            }
            composable(Routes.NOTIFICATIONS) {
                NotificationsRoute(
                    onOpenRequests = { navController.abrir(Routes.PARTICIPATION_REQUESTS) },
                    onOpenActivity = { id -> navController.abrir(Routes.activityDetail(id)) },
                    onOpenStatistics = { navController.abrir(Routes.STATISTICS) },
                    onOpenSettings = { navController.abrir(Routes.SETTINGS) },
                    onOpenFriends = { navController.abrir(Routes.FRIENDS) }
                )
            }
        }
    }
}
