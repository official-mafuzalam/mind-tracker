package com.octosync.mindtracker.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.octosync.mindtracker.data.MoodEntity;
import com.octosync.mindtracker.data.MoodRepository;

import java.util.List;

public class MoodViewModel extends AndroidViewModel {

    private final MoodRepository repository;
    private final LiveData<List<MoodEntity>> allEntries;

    public MoodViewModel(@NonNull Application application) {
        super(application);
        repository = new MoodRepository(application);
        allEntries = repository.getAllEntries();
    }

    public LiveData<List<MoodEntity>> getAllEntries() {
        return allEntries;
    }

    public LiveData<List<MoodEntity>> getEntriesForDate(String dateKey) {
        return repository.getEntriesForDate(dateKey);
    }

    public void insert(MoodEntity entry) {
        repository.insert(entry);
    }

    public void update(MoodEntity entry) {
        repository.update(entry);
    }

    public void delete(MoodEntity entry) {
        repository.delete(entry);
    }
}
