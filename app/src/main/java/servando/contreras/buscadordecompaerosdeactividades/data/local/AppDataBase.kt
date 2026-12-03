package servando.contreras.buscadordecompaerosdeactividades.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.RoomDatabase

@Database(entities = [UserEntity::class, ActivityEntity::class, ActivityParticipation::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun activityDao(): ActivityDao

    companion object {
        private val migration1to2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activities ADD COLUMN requiresApproval INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE activities SET requiresApproval = 1 WHERE participation = 'PENDING'")
                db.execSQL("""
                    CREATE TABLE activity_participation (
                        activityId INTEGER NOT NULL, userId INTEGER NOT NULL,
                        name TEXT NOT NULL, state TEXT NOT NULL,
                        PRIMARY KEY(activityId, userId),
                        FOREIGN KEY(activityId) REFERENCES activities(id) ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "coincide.db"
            ).addMigrations(migration1to2).build().also { INSTANCE = it }
        }
    }
}