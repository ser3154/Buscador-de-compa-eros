package servando.contreras.buscadordecompaerosdeactividades.navigation

/** Todas las rutas de la app en un solo lugar. */
object Routes {
    // Inicio de sesión
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT = "forgot_password"

    // Actividades
    const val EXPLORE = "explore"
    const val NEW_ACTIVITY = "new_activity"
    const val CALENDAR = "calendar"
    const val PARTICIPATION_REQUESTS = "participation_requests"
    const val ACTIVITY_DETAIL = "activity_detail/{activityId}"
    const val ARG_ACTIVITY_ID = "activityId"

    // Perfil
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val STATISTICS = "statistics"
    const val NOTIFICATIONS = "notifications"
    const val FRIENDS = "friends"

    /** Pestañas cuyo historial se guarda; al cerrar sesión se borra. */
    val PESTANAS_GUARDADAS = listOf(CALENDAR, PARTICIPATION_REQUESTS, PROFILE, NEW_ACTIVITY, NOTIFICATIONS)

    fun activityDetail(id: Int) = "activity_detail/$id"
}
