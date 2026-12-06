package servando.contreras.buscadordecompaerosdeactividades.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ActividadDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ActivityDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.AjustesDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.NotificacionDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.ParticipationRequestDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.UserDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.dao.UsuarioDao
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActividadPasadaEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityParticipation
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.AjustesEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.NotificacionEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ParticipationRequestEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UserEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.UsuarioEntity

@Database(
    entities = [
        UserEntity::class,
        ActivityEntity::class,
        ParticipationRequestEntity::class,
        ActivityParticipation::class,
        UsuarioEntity::class,
        AjustesEntity::class,
        ActividadPasadaEntity::class,
        NotificacionEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Convertidores::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun activityDao(): ActivityDao
    abstract fun participationRequestDao(): ParticipationRequestDao
    abstract fun usuarioDao(): UsuarioDao
    abstract fun ajustesDao(): AjustesDao
    abstract fun actividadDao(): ActividadDao
    abstract fun notificacionDao(): NotificacionDao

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

        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "coincide.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                //la consolidación reinicia las bases locales anteriores en cada dispositivo.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
                .also { INSTANCE = it }
        }
    }
}
