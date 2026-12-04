package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    @Query("SELECT * FROM cached_students WHERE deleted = 0 ORDER BY fullName ASC")
    fun observeActiveCachedStudents(): Flow<List<CachedStudentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudents(students: List<CachedStudentEntity>)

    @Query("DELETE FROM cached_students")
    suspend fun clearCachedStudents()

    @Query("SELECT * FROM pending_sync_actions ORDER BY createdAtMillis ASC")
    fun observePendingActions(): Flow<List<PendingSyncActionEntity>>

    @Query("SELECT * FROM pending_sync_actions ORDER BY createdAtMillis ASC")
    suspend fun getPendingActionsOnce(): List<PendingSyncActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueAction(action: PendingSyncActionEntity)

    @Query("DELETE FROM pending_sync_actions WHERE id = :actionId")
    suspend fun removeAction(actionId: String)

    @Query("UPDATE pending_sync_actions SET status = :status, errorMessage = :error WHERE id = :actionId")
    suspend fun markActionStatus(actionId: String, status: String, error: String)
}

@Database(
    entities = [CachedStudentEntity::class, PendingSyncActionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun schoolDao(): SchoolDao
}
