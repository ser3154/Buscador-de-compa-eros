package servando.contreras.buscadordecompaerosdeactividades.data.local

import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationState
import java.time.LocalDateTime
import java.time.ZoneId

object SeedData {
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) =
        LocalDateTime.of(y, m, d, h, min).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val activities = listOf(
        ActivityEntity(
            id = 1, title = "Una vuelta al Retiro, sin prisa", category = "Deporte",
            description = "Caminamos por el Retiro a ritmo tranquilo y terminamos con un café. ¡Todos los niveles son bienvenidos!",
            dateTimeMillis = at(2026, 10, 24, 10, 0),
            place = "Puerta de Alcalá, Parque del Retiro", distance = "1.4 km",
            organizerName = "Andrea López", maxParticipants = 8,
            confirmed = "Andrea López|Marcos Ruiz|Sofía García",
            participation = ParticipationState.VISITOR.name
        ),
        ActivityEntity(
            id = 2, title = "Café, apuntes y foco", category = "Estudio",
            description = "Sesión de estudio tranquila con café.",
            dateTimeMillis = at(2026, 10, 17, 16, 30),
            place = "Café La Bicicleta, Malasaña", distance = "0.8 km",
            organizerName = "Andrea López", maxParticipants = 6,
            requiresApproval = true, participation = ParticipationState.PENDING.name
        ),
        ActivityEntity(
            id = 3, title = "Kilómetros y buena compañía", category = "Deporte",
            description = "Salida de running a ritmo suave.",
            dateTimeMillis = at(2026, 10, 18, 9, 0),
            place = "Parque Juan Carlos I", distance = "3.2 km",
            organizerName = "Marcos Ruiz", maxParticipants = 10,
            confirmed = "Marcos Ruiz|Lucía Martín|Elena Torres",
            participation = ParticipationState.PARTICIPANT.name
        ),
        ActivityEntity(
            id = 4, title = "Dibuja, charla, repite", category = "Hobby",
            description = "Tarde de dibujo libre y conversación.",
            dateTimeMillis = at(2026, 10, 25, 17, 0),
            place = "Centro Cultural, Lavapiés", distance = "2.1 km",
            organizerName = "Lucía Martín", maxParticipants = 12,
            confirmed = "Lucía Martín|Diego Pérez",
            participation = ParticipationState.CREATOR.name
        )
    )
}