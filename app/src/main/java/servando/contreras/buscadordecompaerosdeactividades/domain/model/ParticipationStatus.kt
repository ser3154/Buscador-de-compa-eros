package servando.contreras.buscadordecompaerosdeactividades.domain.model

enum class ParticipationStatus(val label: String) {
    PENDING("Pendiente"),
    ACCEPTED("Aceptada"),
    REJECTED("Rechazada");

    companion object {
        fun fromStored(value: String) = entries.firstOrNull { it.name == value } ?: PENDING
    }
}