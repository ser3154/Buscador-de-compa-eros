package servando.contreras.buscadordecompaerosdeactividades

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import servando.contreras.buscadordecompaerosdeactividades.data.ActivityCategories
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.parseConfirmedParticipants
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PastActivity
import servando.contreras.buscadordecompaerosdeactividades.domain.model.statsFor
import servando.contreras.buscadordecompaerosdeactividades.utilities.Filtro
import servando.contreras.buscadordecompaerosdeactividades.utilities.PasswordHasher
import servando.contreras.buscadordecompaerosdeactividades.utilities.Validar
import java.time.LocalDate

class IntegrationUnitTest {

    @Test
    fun participationStatusMapsKnownAndUnknownValuesSafely() {
        assertEquals(ParticipationStatus.PENDING, ParticipationStatus.fromStored("PENDING"))
        assertEquals(ParticipationStatus.ACCEPTED, ParticipationStatus.fromStored("ACCEPTED"))
        assertEquals(ParticipationStatus.REJECTED, ParticipationStatus.fromStored("REJECTED"))
        assertEquals(ParticipationStatus.UNKNOWN, ParticipationStatus.fromStored("LEGACY_STATE"))
        assertEquals(ParticipationStatus.UNKNOWN, ParticipationStatus.fromStored(null))
    }

    @Test
    fun parseConfirmedParticipantsIgnoresBlankEntries() {
        assertEquals(emptyList<String>(), parseConfirmedParticipants(""))
        assertEquals(listOf("Ana", "Luis"), parseConfirmedParticipants("Ana | | Luis "))
    }

    @Test
    fun statsForCountsOnlyActivitiesInRangeAndTracksConnections() {
        val base = LocalDate.of(2026, 6, 15)
        val history = listOf(
            PastActivity(1, base.minusDays(2), "Caminata", "Deporte", organized = true, people = listOf("Elena", "Luis")),
            PastActivity(2, base.minusDays(5), "Café", "Social", organized = false, people = listOf("Elena")),
            PastActivity(3, base.minusDays(40), "Lectura", "Estudio", organized = false, people = listOf("Luis"))
        )
        val stats = history.statsFor(base.minusDays(10), base, ActivityCategories.all)
        assertEquals(2, stats.total)
        assertEquals(1, stats.organized)
        assertEquals(1, stats.joined)
        assertEquals(listOf("Elena"), stats.newPeople)
        assertEquals("Elena" to 2, stats.topCompanion)
    }

    @Test
    fun validationsAndPasswordHashBehaveConsistently() {
        assertEquals("ana.gomez", Filtro.usuario("Ana.Gomez!@#"))
        assertNull(Validar.requerido("Parque", "el lugar"))
        assertEquals(PasswordHasher.hash("Clave1234"), PasswordHasher.hash("Clave1234"))
        assertNotEquals(PasswordHasher.hash("Clave1234"), PasswordHasher.hash("Otra5678"))
    }
}
