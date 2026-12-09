package servando.contreras.buscadordecompaerosdeactividades.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ActividadDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.AmistadDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.AjustesDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.NotificacionDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ParticipationRequestDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.UserDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.UsuarioDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityParticipation
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AjustesEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AmistadEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UsuarioEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ActivityDao

@Database(
    entities = [
        UserEntity::class,
        ActivityEntity::class,
        ParticipationRequestEntity::class,
        ActivityParticipation::class,
        UsuarioEntity::class,
        AjustesEntity::class,
        NotificacionEntity::class,
        AmistadEntity::class
    ],
    version = 11,
    exportSchema = false
)
@TypeConverters(Convertidores::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun activityDao(): ActivityDao
    abstract fun participationRequestDao(): ParticipationRequestDao
    abstract fun usuarioDao(): UsuarioDao
    abstract fun ajustesDao(): AjustesDao
    abstract fun notificacionDao(): NotificacionDao
    abstract fun amistadDao(): AmistadDao
    /** Mis planes (próximos e historial) leídos de activities + participation_requests. No agrega tablas. */
    abstract fun actividadDao(): ActividadDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `participation_requests` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `activityId` INTEGER NOT NULL, `requesterId` INTEGER NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, FOREIGN KEY(`activityId`) REFERENCES `activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`requesterId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_participation_requests_activityId_requesterId` ON `participation_requests` (`activityId`, `requesterId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_participation_requests_activityId` ON `participation_requests` (`activityId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_participation_requests_requesterId` ON `participation_requests` (`requesterId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2.migrate(db)
                val hasApproval = db.query("SELECT * FROM activities LIMIT 0").use {
                    it.getColumnIndex("requiresApproval") >= 0
                }
                if (!hasApproval) {
                    db.execSQL("ALTER TABLE activities ADD COLUMN requiresApproval INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("UPDATE activities SET requiresApproval = 1 WHERE participation = 'PENDING'")
                }
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS activity_participation (
                        activityId INTEGER NOT NULL, userId INTEGER NOT NULL,
                        name TEXT NOT NULL, state TEXT NOT NULL, PRIMARY KEY(activityId, userId),
                        FOREIGN KEY(activityId) REFERENCES activities(id) ON DELETE CASCADE
                    )
                """.trimIndent())
                db.execSQL("""
                    UPDATE activities SET confirmed =
                        CASE WHEN confirmed = '' THEN '' ELSE confirmed || '|' END ||
                        (SELECT group_concat(p.name, '|') FROM activity_participation p
                         JOIN users u ON u.id = p.userId
                         WHERE p.activityId = activities.id AND p.state = 'PARTICIPANT')
                    WHERE id IN (SELECT p.activityId FROM activity_participation p
                                 JOIN users u ON u.id = p.userId WHERE p.state = 'PARTICIPANT')
                """.trimIndent())
                db.execSQL("""
                    INSERT OR IGNORE INTO participation_requests(activityId, requesterId, status, createdAtMillis)
                    SELECT p.activityId, p.userId,
                           CASE p.state WHEN 'PARTICIPANT' THEN 'ACCEPTED' ELSE 'PENDING' END, 0
                    FROM activity_participation p JOIN users u ON u.id = p.userId
                """.trimIndent())
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN isPublic INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE activities ADD COLUMN priceRange TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.agregarColumnaSiFalta("activities", "imageUri", "TEXT")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.agregarColumnaSiFalta("activities", "remoteId", "TEXT")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_activities_remoteId` ON `activities` (`remoteId`)")
            }
        }

        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.agregarColumnaSiFalta("activities", "latitude", "REAL")
                db.agregarColumnaSiFalta("activities", "longitude", "REAL")
            }
        }

        internal val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `amistades` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `deUsuarioId` INTEGER NOT NULL, `paraUsuarioId` INTEGER NOT NULL, `deUsuario` TEXT NOT NULL, `paraUsuario` TEXT NOT NULL, `estado` TEXT NOT NULL, `creadaMillis` INTEGER NOT NULL, `actualizadaMillis` INTEGER NOT NULL, FOREIGN KEY(`deUsuarioId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`paraUsuarioId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_amistades_deUsuarioId_paraUsuarioId` ON `amistades` (`deUsuarioId`, `paraUsuarioId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_amistades_paraUsuarioId` ON `amistades` (`paraUsuarioId`)")
            }
        }

        internal val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.agregarColumnaSiFalta("activities", "organizerUsername", "TEXT NOT NULL DEFAULT ''")
            }
        }

        private fun SupportSQLiteDatabase.agregarColumnaSiFalta(tabla: String, columna: String, tipo: String) {
            val existe = query("PRAGMA table_info(`$tabla`)").use { cursor ->
                val nombre = cursor.getColumnIndex("name")
                generateSequence { if (cursor.moveToNext()) cursor.getString(nombre) else null }.any { it == columna }
            }
            if (!existe) execSQL("ALTER TABLE `$tabla` ADD COLUMN `$columna` $tipo")
        }

        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "coincide.db"
            )
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_5_6, MIGRATION_6_7,
                    MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11
                )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { INSTANCE = it }
        }
    }
}
