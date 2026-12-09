package servando.contreras.buscadordecompaerosdeactividades

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import servando.contreras.buscadordecompaerosdeactividades.data.local.AppDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.parseConfirmedParticipants
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomActivityRepository
import servando.contreras.buscadordecompaerosdeactividades.data.repository.RoomAmigosRepository
import servando.contreras.buscadordecompaerosdeactividades.domain.model.EstadoAmistad
import servando.contreras.buscadordecompaerosdeactividades.domain.model.ParticipationStatus
import servando.contreras.buscadordecompaerosdeactividades.domain.model.PersonaEncontrada

@RunWith(AndroidJUnit4::class)
class RoomIntegrationTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var activityRepo: RoomActivityRepository
    private lateinit var amigosRepo: RoomAmigosRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        activityRepo = RoomActivityRepository(db)
        amigosRepo = RoomAmigosRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insertUser(name: String, nickname: String, email: String): Int =
        db.userDao().insert(
            UserEntity(
                fullName = name,
                nickname = nickname,
                gender = "",
                email = email,
                birthDate = "01/01/2000",
                passwordHash = "hash",
                photoUri = null
            )
        ).toInt()

    private suspend fun insertActivity(
        creatorId: Int,
        organizer: String,
        maxParticipants: Int = 3,
        requiresApproval: Boolean = true,
        isPublic: Boolean = true,
        dateTimeMillis: Long = System.currentTimeMillis() + 86_400_000L
    ): Int = db.activityDao().insert(
        ActivityEntity(
            title = "Caminata",
            category = "Deporte",
            description = "Recorrido tranquilo",
            dateTimeMillis = dateTimeMillis,
            place = "Parque",
            organizerName = organizer,
            maxParticipants = maxParticipants,
            confirmed = organizer,
            participation = "CREATOR",
            creatorId = creatorId,
            requiresApproval = requiresApproval,
            isPublic = isPublic
        )
    ).toInt()

    @Test
    fun requestAcceptUndoAndDuplicateFlowAcrossTwoAccounts() = runBlocking {
        val userA = insertUser("Ana López", "analopez", "ana@test.com")
        val userB = insertUser("Beto Ruiz", "betoruiz", "beto@test.com")
        val activityId = insertActivity(userA, "Ana López", maxParticipants = 3, requiresApproval = true)

        val firstReq = activityRepo.requestParticipation(activityId, userB)
        assertFalse(firstReq.isError)
        // Segundo toque no duplica la fila en Room.
        activityRepo.requestParticipation(activityId, userB)
        assertEquals(1, db.participationRequestDao().all().size)

        val receivedA = activityRepo.receivedRequests(userA).first()
        val sentB = activityRepo.sentRequests(userB).first()
        assertEquals(1, receivedA.size)
        assertEquals(1, sentB.size)
        assertEquals(ParticipationStatus.PENDING, sentB.first().status)

        // A acepta a B -> ocupa lugar y aparece en el calendario de B.
        val accept = activityRepo.updateRequestStatus(receivedA.first().requestId, userA, ParticipationStatus.ACCEPTED)
        assertFalse(accept.isError)
        assertEquals(2, parseConfirmedParticipants(db.activityDao().findById(activityId)!!.confirmed).size)
        assertEquals(1, activityRepo.calendarActivities(userB).first().size)

        // A deshace -> vuelve a Pendiente, libera 1 lugar y desaparece del calendario de B.
        val undo = activityRepo.updateRequestStatus(receivedA.first().requestId, userA, ParticipationStatus.PENDING)
        assertFalse(undo.isError)
        assertEquals(1, parseConfirmedParticipants(db.activityDao().findById(activityId)!!.confirmed).size)
        assertTrue(activityRepo.calendarActivities(userB).first().isEmpty())
        assertEquals(1, activityRepo.calendarActivities(userA).first().size)
    }

    @Test
    fun freeActivityAdmitsDirectlyAndLastSpotAllowsOnlyOne() = runBlocking {
        val org = insertUser("Organizador", "org", "org@test.com")
        val u1 = insertUser("Carlos", "carlos1", "c1@test.com")
        val u2 = insertUser("Diana", "diana2", "d2@test.com")

        // Actividad libre con 2 lugares (organizador + 1).
        val freeId = insertActivity(org, "Organizador", maxParticipants = 2, requiresApproval = false)
        val join1 = activityRepo.requestParticipation(freeId, u1)
        assertFalse(join1.isError)
        assertEquals(1, activityRepo.calendarActivities(u1).first().size)

        val join2 = activityRepo.requestParticipation(freeId, u2)
        assertTrue(join2.isError)
        assertEquals(2, parseConfirmedParticipants(db.activityDao().findById(freeId)!!.confirmed).size)
    }

    @Test
    fun undoAfterRenameAndSameNamePreservesOtherParticipant() = runBlocking {
        val org = insertUser("Organizador", "org", "org@test.com")
        val p1 = insertUser("María Pérez", "maria1", "m1@test.com")
        val p2 = insertUser("María Pérez", "maria2", "m2@test.com")
        val activityId = insertActivity(org, "Organizador", maxParticipants = 4, requiresApproval = true)

        activityRepo.requestParticipation(activityId, p1)
        activityRepo.requestParticipation(activityId, p2)
        val req1 = db.participationRequestDao().findByActivityAndRequester(activityId, p1)!!
        val req2 = db.participationRequestDao().findByActivityAndRequester(activityId, p2)!!

        activityRepo.updateRequestStatus(req1.id, org, ParticipationStatus.ACCEPTED)
        activityRepo.updateRequestStatus(req2.id, org, ParticipationStatus.ACCEPTED)

        // P1 cambia de nombre antes de deshacer su aceptación.
        db.userDao().updateNames("m1@test.com", "María Renovada", "maria1")
        val undo = activityRepo.updateRequestStatus(req1.id, org, ParticipationStatus.PENDING)
        assertFalse(undo.isError)

        val remaining = parseConfirmedParticipants(db.activityDao().findById(activityId)!!.confirmed)
        assertEquals(listOf("Organizador", "María Pérez"), remaining)
        assertNotNull(db.participationRequestDao().findParticipation(activityId, p2))
        assertNull(db.participationRequestDao().findParticipation(activityId, p1))
    }

    @Test
    fun pastActivityCannotBeAcceptedAndUnknownStatusDoesNotCrash() = runBlocking {
        val org = insertUser("Org", "org", "org@test.com")
        val user = insertUser("Luis", "luis", "luis@test.com")
        val pastId = insertActivity(
            org,
            "Org",
            maxParticipants = 3,
            requiresApproval = true,
            dateTimeMillis = System.currentTimeMillis() - 60_000L
        )
        val reqId = db.participationRequestDao().insertIgnore(
            ParticipationRequestEntity(activityId = pastId, requesterId = user, status = "PENDING")
        ).toInt()

        val result = activityRepo.updateRequestStatus(reqId, org, ParticipationStatus.ACCEPTED)
        assertTrue(result.isError)
        assertEquals(1, parseConfirmedParticipants(db.activityDao().findById(pastId)!!.confirmed).size)

        // Estado desconocido en la base se lee como UNKNOWN sin lanzar excepción.
        db.participationRequestDao().updateFromRemote(reqId, "ESTADO_RARO", 0L)
        val rows = activityRepo.receivedRequests(org).first()
        assertEquals(ParticipationStatus.UNKNOWN, rows.first().status)
        assertTrue(activityRepo.updateRequestStatus(reqId, org, ParticipationStatus.REJECTED).isError)
    }

    @Test
    fun friendsPreventSelfRequestDuplicatesAndMergeMutualRequest() = runBlocking {
        val a = insertUser("Ana", "ana", "ana@test.com")
        val b = insertUser("Beto", "beto", "beto@test.com")

        val selfError = amigosRepo.enviarSolicitud(a, PersonaEncontrada("Ana", "ana", "ana@test.com"))
        assertNotNull(selfError)

        assertNull(amigosRepo.enviarSolicitud(a, PersonaEncontrada("Beto", "beto", "beto@test.com")))
        assertNotNull(amigosRepo.enviarSolicitud(a, PersonaEncontrada("Beto", "beto", "beto@test.com")))

        // Solicitud mutua de B hacia A acepta automáticamente sin duplicar.
        assertNull(amigosRepo.enviarSolicitud(b, PersonaEncontrada("Ana", "ana", "ana@test.com")))
        val amigosDeA = amigosRepo.amistades(a).first()
        assertEquals(1, amigosDeA.size)
        assertEquals(EstadoAmistad.ACEPTADA, amigosDeA.first().estado)

        amigosRepo.eliminar(a, amigosDeA.first().id)
        assertTrue(amigosRepo.amistades(a).first().isEmpty())
    }

    @Test
    fun migrationFromVersion8To10PreservesUsersActivitiesAndRequests() = runBlocking {
        val dbName = "migration_v8_v10_test.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Creamos manualmente una base SQLite con el esquema de versión 8.
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
            sqlite.version = 8
            sqlite.execSQL("CREATE TABLE `users` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fullName` TEXT NOT NULL, `nickname` TEXT NOT NULL, `gender` TEXT NOT NULL, `email` TEXT NOT NULL, `birthDate` TEXT NOT NULL, `passwordHash` TEXT NOT NULL, `photoUri` TEXT)")
            sqlite.execSQL("CREATE UNIQUE INDEX `index_users_email` ON `users` (`email`)")
            sqlite.execSQL("CREATE TABLE `activities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `dateTimeMillis` INTEGER NOT NULL, `place` TEXT NOT NULL, `distance` TEXT NOT NULL, `organizerName` TEXT NOT NULL, `maxParticipants` INTEGER NOT NULL, `confirmed` TEXT NOT NULL, `participation` TEXT NOT NULL, `creatorId` INTEGER, `requiresApproval` INTEGER NOT NULL DEFAULT 0, `isPublic` INTEGER NOT NULL DEFAULT 1, `priceRange` TEXT NOT NULL DEFAULT '', `imageUri` TEXT, `remoteId` TEXT)")
            sqlite.execSQL("CREATE UNIQUE INDEX `index_activities_remoteId` ON `activities` (`remoteId`)")
            sqlite.execSQL("CREATE TABLE `participation_requests` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activityId` INTEGER NOT NULL, `requesterId` INTEGER NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`requesterId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            sqlite.execSQL("CREATE UNIQUE INDEX `index_participation_requests_activityId_requesterId` ON `participation_requests` (`activityId`, `requesterId`)")
            sqlite.execSQL("CREATE INDEX `index_participation_requests_activityId` ON `participation_requests` (`activityId`)")
            sqlite.execSQL("CREATE INDEX `index_participation_requests_requesterId` ON `participation_requests` (`requesterId`)")
            sqlite.execSQL("CREATE TABLE `activity_participation` (`activityId` INTEGER NOT NULL, `userId` INTEGER NOT NULL, `name` TEXT NOT NULL, `state` TEXT NOT NULL, PRIMARY KEY(`activityId`, `userId`), FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            sqlite.execSQL("CREATE TABLE `usuarios` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nombreCompleto` TEXT NOT NULL, `usuario` TEXT NOT NULL, `correo` TEXT NOT NULL, `genero` TEXT NOT NULL, `fechaNacimiento` INTEGER NOT NULL, `hashContrasena` TEXT NOT NULL, `sal` TEXT NOT NULL, `ciudad` TEXT NOT NULL, `biografia` TEXT NOT NULL, `intereses` TEXT NOT NULL, `fotoUri` TEXT, `amigos` INTEGER NOT NULL, `solicitudesPendientes` INTEGER NOT NULL)")
            sqlite.execSQL("CREATE UNIQUE INDEX `index_usuarios_correo` ON `usuarios` (`correo`)")
            sqlite.execSQL("CREATE UNIQUE INDEX `index_usuarios_usuario` ON `usuarios` (`usuario`)")
            sqlite.execSQL("CREATE TABLE `ajustes` (`id` INTEGER NOT NULL, `modoOscuro` INTEGER, `biometria` INTEGER NOT NULL, `usuarioActivoId` INTEGER, PRIMARY KEY(`id`))")
            sqlite.execSQL("CREATE TABLE `notificaciones` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `usuarioId` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `titulo` TEXT NOT NULL, `mensaje` TEXT NOT NULL, `fechaHora` INTEGER NOT NULL, `leida` INTEGER NOT NULL, `persona` TEXT, `estado` TEXT, FOREIGN KEY(`usuarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            sqlite.execSQL("CREATE INDEX `index_notificaciones_usuarioId` ON `notificaciones` (`usuarioId`)")

            sqlite.execSQL("INSERT INTO users(id, fullName, nickname, gender, email, birthDate, passwordHash, photoUri) VALUES (1, 'Ana', 'ana', '', 'ana@v8.com', '', 'h', NULL)")
            sqlite.execSQL("INSERT INTO users(id, fullName, nickname, gender, email, birthDate, passwordHash, photoUri) VALUES (2, 'Luis', 'luis', '', 'luis@v8.com', '', 'h', NULL)")
            sqlite.execSQL("INSERT INTO activities(id, title, category, description, dateTimeMillis, place, distance, organizerName, maxParticipants, confirmed, participation, creatorId, requiresApproval, isPublic, priceRange, imageUri, remoteId) VALUES (10, 'Plan V8', 'Social', 'Desc', 4102444800000, 'Plaza', '1 km', 'Ana', 5, 'Ana|Luis', 'CREATOR', 1, 1, 1, '', NULL, 'rem-10')")
            sqlite.execSQL("INSERT INTO participation_requests(id, activityId, requesterId, status, createdAtMillis) VALUES (100, 10, 2, 'ACCEPTED', 1000)")
        }

        val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11)
            .allowMainThreadQueries()
            .build()
        try {
            assertEquals("Ana", migrated.userDao().findByEmail("ana@v8.com")?.fullName)
            val act = migrated.activityDao().findById(10)
            assertNotNull(act)
            assertEquals("Plan V8", act?.title)
            assertNull(act?.latitude)
            assertEquals("", act?.organizerUsername)
            assertEquals(1, migrated.participationRequestDao().all().size)
            // Verifica que detail() resuelve correo y pista de @usuario en actividades migradas.
            val detail = RoomActivityRepository(migrated).detail(10, 2).first()
            assertEquals("ana@v8.com", detail?.organizerEmail)
            assertEquals("ana", detail?.organizerUsername)
            // Verifica que la tabla amistades quedó operable tras v9->v10.
            assertTrue(migrated.amistadDao().todasDe(1).isEmpty())
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }
}
