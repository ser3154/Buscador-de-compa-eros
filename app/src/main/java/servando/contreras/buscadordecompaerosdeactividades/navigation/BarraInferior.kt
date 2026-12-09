package servando.contreras.buscadordecompaerosdeactividades.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import servando.contreras.buscadordecompaerosdeactividades.components.CoincideNavigationBar
import servando.contreras.buscadordecompaerosdeactividades.viewmodel.NotificacionesViewModel

/** Las 4 pestañas de abajo, en orden: Explorar, Calendario, Notificaciones, Perfil. */
private val pestanas = listOf(Routes.EXPLORE, Routes.CALENDAR, Routes.NOTIFICATIONS, Routes.PROFILE)

/** Qué pestaña se marca en cada ruta. Las rutas que no están aquí no muestran la barra. */
private val pestanaDeRuta = mapOf(
    Routes.EXPLORE to 0,
    Routes.NEW_ACTIVITY to 0,
    Routes.CALENDAR to 1,
    Routes.PARTICIPATION_REQUESTS to 1,
    Routes.NOTIFICATIONS to 2,
    Routes.PROFILE to 3,
    Routes.FRIENDS to 3
)

@Composable
fun BarraInferior(
    navController: NavController,
    notificacionesViewModel: NotificacionesViewModel = viewModel(factory = NotificacionesViewModel.Factory)
) {
    val entrada by navController.currentBackStackEntryAsState()
    val pestana = pestanaDeRuta[entrada?.destination?.route] ?: return
    val noLeidas by notificacionesViewModel.noLeidas.collectAsStateWithLifecycle()
    CoincideNavigationBar(
        selectedTab = pestana,
        onSelect = { indice -> navController.abrirPestana(pestanas[indice]) },
        notificationCount = noLeidas
    )
}
