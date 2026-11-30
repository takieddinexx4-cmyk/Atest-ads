package com.apkzero.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "job_history")
data class JobHistoryEntity(
    @PrimaryKey val jobId: String,
    val packageName: String,
    val status: String,
    val mode: String,
    val appliedCount: Int,
    val warningsCount: Int,
    val createdAtEpochMs: Long,
    val outputPath: String?
)

@Entity(tableName = "job_journal")
data class JobJournalEntity(
    @PrimaryKey val jobId: String,
    val stage: String,
    val workDirPath: String,
    val updatedAtEpochMs: Long
)

@Dao
interface JobHistoryDao {
    @Query("SELECT * FROM job_history ORDER BY createdAtEpochMs DESC")
    fun observeHistory(): Flow<List<JobHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: JobHistoryEntity)

    @Query("DELETE FROM job_history WHERE jobId = :jobId")
    suspend fun deleteById(jobId: String)
}

@Dao
interface JobJournalDao {
    @Query("SELECT * FROM job_journal")
    suspend fun getActiveJournals(): List<JobJournalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(journal: JobJournalEntity)

    @Query("DELETE FROM job_journal WHERE jobId = :jobId")
    suspend fun clear(jobId: String)
}

@Database(entities = [JobHistoryEntity::class, JobJournalEntity::class], version = 1, exportSchema = true)
abstract class PurifyDatabase : RoomDatabase() {
    abstract fun historyDao(): JobHistoryDao
    abstract fun journalDao(): JobJournalDao
}
