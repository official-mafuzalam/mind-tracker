package com.octosync.mindtracker.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface MoodDao {

    @Insert
    long insert(MoodEntity entry);

    @Insert
    void insertAll(List<MoodEntity> entries);

    @Update
    void update(MoodEntity entry);

    @Delete
    void delete(MoodEntity entry);

    @Query("DELETE FROM mood_entries")
    void deleteAll();

    @Query("SELECT * FROM mood_entries ORDER BY timestamp DESC")
    LiveData<List<MoodEntity>> getAllEntries();

    @Query("SELECT * FROM mood_entries ORDER BY timestamp DESC")
    List<MoodEntity> getAllEntriesSync();

    @Query("SELECT * FROM mood_entries WHERE dateKey = :dateKey ORDER BY timestamp DESC")
    LiveData<List<MoodEntity>> getEntriesForDate(String dateKey);

    @Query("SELECT * FROM mood_entries WHERE dateKey = :dateKey ORDER BY timestamp DESC")
    List<MoodEntity> getEntriesForDateSync(String dateKey);
}
