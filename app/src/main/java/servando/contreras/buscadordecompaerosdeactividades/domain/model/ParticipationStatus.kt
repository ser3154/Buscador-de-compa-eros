package servando.contreras.buscadordecompaerosdeactividades.domain.model

enum class ParticipationStatus(val label: String) {
    PENDING("Pendiente"),
    ACCEPTED("Aceptada"),
    REJECTED("Rechazada"),
    UNKNOWN("En revisión");

    companion object {
        fun fromStored(value: String?) =
            entries.firstOrNull { it != UNKNOWN && it.name == value } ?: UNKNOWN
    }
}