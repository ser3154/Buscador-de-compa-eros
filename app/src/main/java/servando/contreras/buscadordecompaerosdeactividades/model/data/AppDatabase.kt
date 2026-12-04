package servando.contreras.buscadordecompaerosdeactividades.model.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [UsuarioEntity::class, AjustesEntity::class, ActividadPasadaEntity::class, NotificacionEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(Convertidores::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun usuarioDao(): UsuarioDao
    abstract fun ajustesDao(): AjustesDao
    abstract fun actividadDao(): ActividadDao
    abstract fun notificacionDao(): NotificacionDao

    companion object {
        @Volatile
        private var instancia: AppDatabase? = null

        val MIGRACION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notificaciones` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`usuarioId` INTEGER NOT NULL, `tipo` TEXT NOT NULL, `titulo` TEXT NOT NULL, `mensaje` TEXT NOT NULL, " +
                        "`fechaHora` INTEGER NOT NULL, `leida` INTEGER NOT NULL, `persona` TEXT, `estado` TEXT, " +
                        "FOREIGN KEY(`usuarioId`) REFERENCES `usuarios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notificaciones_usuarioId` ON `notificaciones` (`usuarioId`)")
            }
        }

        fun obtener(context: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "coincide_perfil.db")
                    .addMigrations(MIGRACION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instancia = it }
            }
    }
}
