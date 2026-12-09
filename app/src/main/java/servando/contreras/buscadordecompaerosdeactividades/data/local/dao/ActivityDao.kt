package servando.contreras.buscadordecompaerosdeactividades.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityEntity
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityParticipation
import servando.contreras.buscadordecompaerosdeactividades.data.local.entity.ActivityWithParticipants

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activities ORDER BY dateTimeMillis ASC")
    fun observeAll(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE isPublic = 1 ORDER BY dateTimeMillis ASC")
    fun observePublic(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE isPublic = 1 OR creatorId = :userId ORDER BY dateTimeMillis ASC")
    fun observeVisibleTo(userId: Int): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activities WHERE id = :id")
    fun observeById(id: Int): Flow<ActivityEntity?>

    @Transaction
    @Query("SELECT * FROM activities WHERE id = :id")
    fun observeDetail(id: Int): Flow<ActivityWithParticipants?>

    @Transaction
    @Query("SELECT * FROM activities WHERE id = :id")
    suspend fun getDetail(id: Int): ActivityWithParticipants?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun join(participation: ActivityParticipation)

    @Query("DELETE FROM activity_participation WHERE activityId = :id AND userId = :userId")
    suspend fun leave(id: Int, userId: Int)

    @Query("UPDATE activities SET title = :title, description = :description, place = :place, latitude = :latitude, longitude = :longitude WHERE id = :id AND creatorId = :userId")
    suspend fun edit(id: Int, userId: Int, title: String, description: String, place: String, latitude: Double?, longitude: Double?): Int

    @Query("DELETE FROM activities WHERE id = :id AND creatorId = :userId")
    suspend fun delete(id: Int, userId: Int)

    @Query("SELECT COUNT(*) FROM activities")
    suspend fun count(): Int

    @Query("SELECT * FROM activities WHERE id = :id")
    suspend fun findById(id: Int): ActivityEntity?

    @Query("SELECT * FROM activities WHERE remoteId = :remoteId LIMIT 1")
    suspend fun findByRemoteId(remoteId: String): ActivityEntity?

    @Query("SELECT remoteId FROM activities WHERE remoteId IS NOT NULL")
    suspend fun remoteIds(): List<String>

    @Query("DELETE FROM activities WHERE remoteId = :remoteId")
    suspend fun deleteByRemoteId(remoteId: String)

    @Query("SELECT * FROM activities WHERE remoteId IS NULL AND creatorId = :userId")
    suspend fun sinSubir(userId: Int): List<ActivityEntity>

    @Update
    suspend fun update(activity: ActivityEntity)

    @Insert
    suspend fun insert(activity: ActivityEntity): Long

    @Insert
    suspend fun insertAll(activities: List<ActivityEntity>)
}