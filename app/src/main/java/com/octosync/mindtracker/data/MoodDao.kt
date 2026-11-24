package com.octosync.mindtracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodDao {

    @Insert
    suspend fun insert(entry: MoodEntity): Long

    @Insert
    suspend fun insertAll(entries: List<MoodEntity>)

    @Update
    suspend fun update(entry: MoodEntity)

    @Delete
    suspend fun delete(entry: MoodEntity)

    @Query("DELETE FROM mood_entries")
    suspend fun deleteAll()

    @Query("SELECT * FROM mood_entries ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<MoodEntity>>

    @Query("SELECT * FROM mood_entries ORDER BY timestamp DESC")
    suspend fun getAll(): List<MoodEntity>

    @Query("SELECT COUNT(*) FROM mood_entries")
    suspend fun count(): Int

    @Query("SELECT * FROM mood_entries WHERE dateKey = :dateKey ORDER BY timestamp DESC LIMIT 1")
    suspend fun latestForDate(dateKey: String): MoodEntity?
}
