package servando.contreras.buscadordecompaerosdeactividades.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities ORDER BY dateTimeMillis ASC")
    fun observeAll(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE id = :id")
    fun observeById(id: Int): Flow<ActivityEntity?>

    @androidx.room.Transaction
    @Query("SELECT * FROM activities WHERE id = :id")
    fun observeDetail(id: Int): Flow<ActivityWithParticipants?>

    @androidx.room.Transaction
    @Query("SELECT * FROM activities WHERE id = :id")
    suspend fun getDetail(id: Int): ActivityWithParticipants?

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun join(participation: ActivityParticipation)

    @Query("DELETE FROM activity_participation WHERE activityId = :id AND userId = :userId")
    suspend fun leave(id: Int, userId: Int)

    @Query("UPDATE activities SET title = :title, description = :description, place = :place WHERE id = :id AND creatorId = :userId")
    suspend fun edit(id: Int, userId: Int, title: String, description: String, place: String)

    @Query("DELETE FROM activities WHERE id = :id AND creatorId = :userId")
    suspend fun delete(id: Int, userId: Int)

    @Query("SELECT COUNT(*) FROM activities")
    suspend fun count(): Int

    @Insert
    suspend fun insert(activity: ActivityEntity): Long

    @Insert
    suspend fun insertAll(activities: List<ActivityEntity>)
}