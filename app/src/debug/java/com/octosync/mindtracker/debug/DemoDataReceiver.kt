package com.octosync.mindtracker.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.octosync.mindtracker.appContainer
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.Influence
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.Tags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.random.Random

/**
 * Debug-only. Replaces the journal with ~60 days of believable demo entries for store screenshots:
 * adb shell am broadcast -n com.octosync.mindtracker/.debug.DemoDataReceiver
 */
class DemoDataReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val container = context.appContainer
        CoroutineScope(Dispatchers.IO).launch {
            try {
                container.settingsRepository.completeOnboarding(intent.getStringExtra("name") ?: "Ayesha", 21, 0)
                val dao = container.database.moodDao()
                dao.deleteAll()
                dao.insertAll(demoEntries())
            } finally {
                pending.finish()
            }
        }
    }

    private fun demoEntries(): List<MoodEntity> {
        val random = Random(7)
        val today = LocalDate.now()
        val notes = mapOf(
            Mood.GOOD to listOf("Long walk with my sister, felt light all evening.", "Finished the project early!", "Great workout and a proper dinner."),
            Mood.OKAY to listOf("Quiet day, nothing special.", "Productive morning, slow afternoon.", ""),
            Mood.TIRED to listOf("Stayed up too late again.", "Back-to-back meetings.", ""),
            Mood.LOW to listOf("Missing home today.", "Rainy and unmotivated.", ""),
            Mood.ANXIOUS to listOf("Deadline tomorrow, mind racing.", "Couldn't switch off before bed.", ""),
        )
        val tagsFor = mapOf(
            Mood.GOOD to listOf(Influence.EXERCISE, Influence.FAMILY, Influence.SOCIAL, Influence.HOBBIES),
            Mood.OKAY to listOf(Influence.WORK, Influence.RELAXATION, Influence.WEATHER),
            Mood.TIRED to listOf(Influence.SLEEP, Influence.WORK),
            Mood.LOW to listOf(Influence.WEATHER, Influence.SLEEP, Influence.HEALTH),
            Mood.ANXIOUS to listOf(Influence.WORK, Influence.STUDY),
        )
        // Mostly positive with a realistic wobble; the last 9 days are an unbroken streak
        val weights = listOf(Mood.GOOD to 34, Mood.OKAY to 30, Mood.TIRED to 16, Mood.LOW to 11, Mood.ANXIOUS to 9)
        fun pick(): Mood {
            var r = random.nextInt(100)
            for ((mood, w) in weights) { if (r < w) return mood; r -= w }
            return Mood.OKAY
        }
        return (1..60).mapNotNull { back ->
            val date = today.minusDays(back.toLong())
            if (back > 9 && random.nextInt(100) < 18) return@mapNotNull null // a few missed days
            val mood = pick()
            val tags = tagsFor.getValue(mood).shuffled(random).take(1 + random.nextInt(2)).map { it.key }
            MoodEntity(
                timestamp = DateKeys.noonMillis(date) + random.nextLong(-3, 9) * 3_600_000,
                dateKey = DateKeys.of(date),
                mood = mood.key,
                intensity = 4 + random.nextInt(6),
                tags = Tags.join(tags),
                note = notes.getValue(mood).random(random),
            )
        }
    }
}
