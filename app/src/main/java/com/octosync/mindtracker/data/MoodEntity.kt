package com.octosync.mindtracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One mood check-in.
 *
 * IMPORTANT: column names, order and nullability must stay identical to the v1 Java entity
 * (schema identity hash 966e610e84b68f70135bea5a2c61cccc) so existing installs open without a migration.
 * Any schema change needs a Room version bump + Migration.
 */
@Entity(tableName = "mood_entries")
data class MoodEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long,
    /** "yyyy_MM_dd", always formatted with Locale.US (see DateKeys). */
    val dateKey: String,
    /** Stored key of [com.octosync.mindtracker.domain.Mood], e.g. "Happy". */
    val mood: String,
    /** 1..10 */
    val intensity: Int,
    /** Comma separated influence keys, e.g. "Work, Sleep". */
    val tags: String,
    val note: String,
)
