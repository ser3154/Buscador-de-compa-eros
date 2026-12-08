package servando.contreras.buscadordecompaerosdeactividades.navigation

import androidx.navigation.NavController

/*
 * Movimientos que se repiten al navegar. Así AppNavigation solo dice "a dónde", no "cómo".
 */

/** Abre una pantalla encima de la actual, sin duplicarla si ya está arriba. */
fun NavController.abrir(ruta: String) = navigate(ruta) { launchSingleTop = true }

/** Abre una pestaña de la barra inferior y recuerda dónde te quedaste en cada una. */
fun NavController.abrirPestana(ruta: String) = navigate(ruta) {
    popUpTo(Routes.EXPLORE) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Regresa a la pantalla anterior; si no hay, abre la pestaña [siNoHay]. */
fun NavController.volverO(siNoHay: String) {
    if (!popBackStack()) abrirPestana(siNoHay)
}

/** Después de iniciar sesión o registrarse: entra a Explorar y quita el login del historial. */
fun NavController.entrarALaApp() = navigate(Routes.EXPLORE) {
    popUpTo(Routes.LOGIN) { inclusive = true }
}

/** Al cerrar sesión: olvida todas las pantallas abiertas y vuelve al login. */
fun NavController.irAlLogin() {
    Routes.PESTANAS_GUARDADAS.forEach { clearBackStack(it) }
    navigate(Routes.LOGIN) { popUpTo(graph.id) { inclusive = true } }
}
