package servando.contreras.buscadordecompaerosdeactividades.navigation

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