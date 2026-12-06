package servando.contreras.buscadordecompaerosdeactividades.domain.model

import servando.contreras.buscadordecompaerosdeactividades.data.initialsOf

data class UserProfile(
    val fullName: String,
    val username: String,
    val email: String,
    val city: String,
    val bio: String,
    val photoUri: String? = null,
    val interests: List<String> = emptyList(),
    val friends: Int = 0,
    val pendingFriendRequests: Int = 0
) {
    val initials: String
        get() = initialsOf(fullName).ifEmpty { "?" }

    val firstName: String
        get() = fullName.trim().substringBefore(" ").ifEmpty { fullName }

    companion object {
        val INTERESES_DISPONIBLES = listOf(
            "Deporte", "Estudio", "Hobby", "Social", "Comida", "Cine", "Música", "Café", "Arte", "Viajes"
        )

        val Sample = UserProfile(
            fullName = "Lucía Martín",
            username = "lucia.en.movimiento",
            email = "lucia.martin@correo.com",
            city = "Madrid, España",
            bio = "Corredora de domingo, fan de los juegos de mesa y siempre con un libro a mano. " +
                "Me apunto a planes tranquilos y buena conversación.",
            interests = listOf("Deporte", "Estudio", "Hobby", "Social"),
            friends = 24,
            pendingFriendRequests = 3
        )
    }
}
