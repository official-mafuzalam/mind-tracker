package com.octosync.mindtracker.data;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

@Database(entities = {MoodEntity.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    public abstract MoodDao moodDao();

    private static volatile AppDatabase INSTANCE;

    public static final ExecutorService databaseWriteExecutor = Executors.newFixedThreadPool(2);

    private static final String LEGACY_PREFS = "MoodPrefs";
    private static final String MIGRATION_FLAG = "room_migration_done";
    private static final Pattern DATE_KEY = Pattern.compile("\\d{4}_\\d{2}_\\d{2}");

    public static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                                    AppDatabase.class, "mind_tracker_db")
                            // Small dataset; export and reminder worker read synchronously
                            .allowMainThreadQueries()
                            .build();
                }
            }
        }
        return INSTANCE;
    }

    /**
     * One-time copy of legacy SharedPreferences entries ("yyyy_MM_dd" -> mood,
     * "yyyy_MM_dd_note", "yyyy_MM_dd_tags") into Room.
     */
    public static void migrateFromSharedPreferencesIfNeeded(Context context) {
        final Context appContext = context.getApplicationContext();
        final SharedPreferences prefs = appContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(MIGRATION_FLAG, false)) return;

        databaseWriteExecutor.execute(() -> {
            synchronized (AppDatabase.class) {
                if (prefs.getBoolean(MIGRATION_FLAG, false)) return;

                SimpleDateFormat fmt = new SimpleDateFormat("yyyy_MM_dd", Locale.US);
                List<MoodEntity> entries = new ArrayList<>();
                for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                    String key = e.getKey();
                    if (!DATE_KEY.matcher(key).matches() || !(e.getValue() instanceof String)) continue;
                    String mood = (String) e.getValue();
                    if (mood.isEmpty()) continue;

                    long timestamp;
                    try {
                        Date d = fmt.parse(key);
                        timestamp = d != null ? d.getTime() + 12L * 60 * 60 * 1000 : System.currentTimeMillis();
                    } catch (ParseException ex) {
                        continue;
                    }
                    String note = prefs.getString(key + "_note", "");
                    String tags = prefs.getString(key + "_tags", "");
                    entries.add(new MoodEntity(timestamp, key, mood, 5,
                            tags != null ? tags : "", note != null ? note : ""));
                }

                if (!entries.isEmpty()) {
                    getDatabase(appContext).moodDao().insertAll(entries);
                }
                prefs.edit().putBoolean(MIGRATION_FLAG, true).apply();
            }
        });
    }
}
