package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    @Query("SELECT * FROM cached_students WHERE deleted = 0 ORDER BY fullName ASC")
    fun observeActiveCachedStudents(): Flow<List<CachedStudentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStudents(students: List<CachedStudentEntity>)

    @Query("DELETE FROM cached_students")
    suspend fun clearCachedStudents()

    @Query("SELECT * FROM cached_attendance WHERE dateKey = :dateKey ORDER BY studentName ASC")
    fun observeCachedAttendanceByDate(dateKey: String): Flow<List<CachedAttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(records: List<CachedAttendanceEntity>)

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
    entities = [CachedStudentEntity::class, PendingSyncActionEntity::class, CachedAttendanceEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun schoolDao(): SchoolDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_attendance (
                        id TEXT NOT NULL PRIMARY KEY,
                        studentId TEXT NOT NULL,
                        admissionNo TEXT NOT NULL,
                        studentName TEXT NOT NULL,
                        branchId TEXT NOT NULL,
                        wing TEXT NOT NULL,
                        board TEXT NOT NULL,
                        classId TEXT NOT NULL,
                        className TEXT NOT NULL,
                        section TEXT NOT NULL,
                        dateKey TEXT NOT NULL,
                        session TEXT NOT NULL,
                        status TEXT NOT NULL,
                        remarks TEXT NOT NULL,
                        parentUidsCsv TEXT NOT NULL,
                        markedByUid TEXT NOT NULL,
                        markedByName TEXT NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
