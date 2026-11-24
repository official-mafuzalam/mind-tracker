package com.octosync.mindtracker.data

import android.content.Context
import androidx.core.content.edit
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.octosync.mindtracker.domain.DateKeys

@Database(entities = [MoodEntity::class], version = 1, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {

    abstract fun moodDao(): MoodDao

    companion object {
        private const val DB_NAME = "mind_tracker_db"
        private const val LEGACY_PREFS = "MoodPrefs"
        private const val MIGRATION_FLAG = "room_migration_done"
        private val LEGACY_DATE_KEY = Regex("\\d{4}_\\d{2}_\\d{2}")

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                    .build()
                    .also { instance = it }
            }

        /**
         * One-time copy of pre-1.0.4 SharedPreferences entries ("yyyy_MM_dd" -> mood,
         * "yyyy_MM_dd_note", "yyyy_MM_dd_tags") into Room. Call from a background coroutine.
         */
        suspend fun migrateLegacyPreferencesIfNeeded(context: Context) {
            val prefs = context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(MIGRATION_FLAG, false)) return

            val entries = prefs.all.mapNotNull { (key, value) ->
                if (!LEGACY_DATE_KEY.matches(key) || value !is String || value.isEmpty()) return@mapNotNull null
                val date = DateKeys.parse(key) ?: return@mapNotNull null
                MoodEntity(
                    timestamp = DateKeys.noonMillis(date),
                    dateKey = key,
                    mood = value,
                    intensity = 5,
                    tags = prefs.getString("${key}_tags", "").orEmpty(),
                    note = prefs.getString("${key}_note", "").orEmpty(),
                )
            }
            if (entries.isNotEmpty()) get(context).moodDao().insertAll(entries)
            prefs.edit { putBoolean(MIGRATION_FLAG, true) }
        }
    }
}
