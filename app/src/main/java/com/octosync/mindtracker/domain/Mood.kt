package com.octosync.mindtracker.domain

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.octosync.mindtracker.R

/**
 * The five moods. [key] is what is stored in the database and must never change
 * (v1 stored "Happy", "Neutral", "Sad", "Angry", "Tired").
 * [valence] is a 1..5 wellbeing score used for averages and trends.
 * [icon] is the face shown in the UI and widget; [emoji] is kept only for plain-text sharing.
 */
enum class Mood(
    val key: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val emoji: String,
    val valence: Int,
) {
    GOOD("Happy", R.string.mood_good, R.drawable.ic_mood_good, "😊", 5),
    OKAY("Neutral", R.string.mood_okay, R.drawable.ic_mood_okay, "🙂", 4),
    TIRED("Tired", R.string.mood_tired, R.drawable.ic_mood_tired, "😴", 3),
    LOW("Sad", R.string.mood_low, R.drawable.ic_mood_low, "😔", 2),
    ANXIOUS("Angry", R.string.mood_anxious, R.drawable.ic_mood_anxious, "😣", 1);

    val isPositive: Boolean get() = valence >= 4

    companion object {
        fun fromKey(key: String?): Mood? = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }

        /** Mood whose valence is closest to an average score. */
        fun nearest(valence: Float): Mood = entries.minBy { kotlin.math.abs(it.valence - valence) }
    }
}

/** Things that influenced the mood. [key] is stored (English, stable). */
enum class Influence(val key: String, @StringRes val label: Int, val emoji: String) {
    WORK("Work", R.string.influence_work, "💼"),
    STUDY("Study", R.string.influence_study, "📚"),
    FAMILY("Family", R.string.influence_family, "🏡"),
    SOCIAL("Social", R.string.influence_social, "👥"),
    EXERCISE("Exercise", R.string.influence_exercise, "🏃"),
    SLEEP("Sleep", R.string.influence_sleep, "💤"),
    HEALTH("Health", R.string.influence_health, "🥗"),
    RELAXATION("Relaxation", R.string.influence_relaxation, "🧘"),
    HOBBIES("Hobbies", R.string.influence_hobbies, "🎨"),
    WEATHER("Weather", R.string.influence_weather, "🌦️");

    companion object {
        fun fromKey(key: String): Influence? = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

object Tags {
    const val SEPARATOR = ", "

    /**
     * Splits a stored tag string into clean keys. v1 stored the chip text including an emoji
     * ("💼 Work"), so anything before the first letter is dropped.
     */
    fun parse(raw: String): List<String> =
        raw.split(',')
            .map { part -> part.trim().dropWhile { !it.isLetter() }.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun join(keys: Collection<String>): String = keys.joinToString(SEPARATOR)
}
