package com.octosync.mindtracker.data

import android.content.Context
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.Tags
import com.octosync.mindtracker.widget.MoodGlanceWidget
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Everything the UI needs to read and write check-ins. Writes also refresh the home screen widget. */
class MoodRepository(
    private val context: Context,
    private val dao: MoodDao,
) {
    val entries: Flow<List<MoodEntity>> = dao.observeAll()

    suspend fun getAll(): List<MoodEntity> = dao.getAll()

    suspend fun count(): Int = dao.count()

    suspend fun latestForDate(dateKey: String): MoodEntity? = dao.latestForDate(dateKey)

    /**
     * Saves a check-in. When [existing] is given it is updated in place (fixes v1, where every
     * edit inserted a duplicate row). New entries for past days get a midday timestamp.
     */
    suspend fun save(
        existing: MoodEntity?,
        date: LocalDate,
        mood: Mood,
        intensity: Int,
        tags: Collection<String>,
        note: String,
    ): MoodEntity {
        val tagString = Tags.join(tags)
        val saved = if (existing != null) {
            existing.copy(mood = mood.key, intensity = intensity, tags = tagString, note = note)
                .also { dao.update(it) }
        } else {
            val timestamp = if (date == LocalDate.now()) System.currentTimeMillis() else DateKeys.noonMillis(date)
            val entry = MoodEntity(
                timestamp = timestamp,
                dateKey = DateKeys.of(date),
                mood = mood.key,
                intensity = intensity,
                tags = tagString,
                note = note,
            )
            entry.copy(id = dao.insert(entry))
        }
        MoodGlanceWidget.refresh(context)
        return saved
    }

    suspend fun delete(entry: MoodEntity) {
        dao.delete(entry)
        MoodGlanceWidget.refresh(context)
    }

    /** Re-inserts a deleted entry (undo). */
    suspend fun restore(entry: MoodEntity) {
        dao.insert(entry)
        MoodGlanceWidget.refresh(context)
    }

    suspend fun deleteAll() {
        dao.deleteAll()
        MoodGlanceWidget.refresh(context)
    }
}
