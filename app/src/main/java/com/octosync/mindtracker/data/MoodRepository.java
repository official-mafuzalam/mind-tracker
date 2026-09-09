package com.octosync.mindtracker.data;

import android.app.Application;

import androidx.lifecycle.LiveData;

import java.util.List;

public class MoodRepository {

    private final MoodDao moodDao;
    private final LiveData<List<MoodEntity>> allEntries;

    public MoodRepository(Application application) {
        AppDatabase db = AppDatabase.getDatabase(application);
        moodDao = db.moodDao();
        allEntries = moodDao.getAllEntries();
        AppDatabase.migrateFromSharedPreferencesIfNeeded(application);
    }

    public LiveData<List<MoodEntity>> getAllEntries() {
        return allEntries;
    }

    public LiveData<List<MoodEntity>> getEntriesForDate(String dateKey) {
        return moodDao.getEntriesForDate(dateKey);
    }

    public List<MoodEntity> getAllEntriesSync() {
        return moodDao.getAllEntriesSync();
    }

    public void insert(MoodEntity entry) {
        AppDatabase.databaseWriteExecutor.execute(() -> moodDao.insert(entry));
    }

    public void update(MoodEntity entry) {
        AppDatabase.databaseWriteExecutor.execute(() -> moodDao.update(entry));
    }

    public void delete(MoodEntity entry) {
        AppDatabase.databaseWriteExecutor.execute(() -> moodDao.delete(entry));
    }

    public void deleteAll() {
        AppDatabase.databaseWriteExecutor.execute(() -> moodDao.deleteAll());
    }
}
