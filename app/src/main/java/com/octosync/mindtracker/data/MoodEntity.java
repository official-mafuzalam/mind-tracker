package com.octosync.mindtracker.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "mood_entries")
public class MoodEntity {
    @PrimaryKey(autoGenerate = true)
    private long id;

    private long timestamp;
    @NonNull
    private String dateKey; // format "yyyy_MM_dd"
    @NonNull
    private String mood; // "Happy", "Neutral", "Sad", "Angry", "Tired"
    private int intensity; // 1 to 10 scale (default 5)
    @NonNull
    private String tags; // comma-separated activity tags
    @NonNull
    private String note; // journal note

    public MoodEntity(long timestamp, @NonNull String dateKey, @NonNull String mood, int intensity, @NonNull String tags, @NonNull String note) {
        this.timestamp = timestamp;
        this.dateKey = dateKey;
        this.mood = mood;
        this.intensity = intensity;
        this.tags = tags;
        this.note = note;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    @NonNull
    public String getDateKey() { return dateKey; }
    public void setDateKey(@NonNull String dateKey) { this.dateKey = dateKey; }

    @NonNull
    public String getMood() { return mood; }
    public void setMood(@NonNull String mood) { this.mood = mood; }

    public int getIntensity() { return intensity; }
    public void setIntensity(int intensity) { this.intensity = intensity; }

    @NonNull
    public String getTags() { return tags; }
    public void setTags(@NonNull String tags) { this.tags = tags; }

    @NonNull
    public String getNote() { return note; }
    public void setNote(@NonNull String note) { this.note = note; }
}
