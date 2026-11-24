package com.octosync.mindtracker.widget

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider
import com.octosync.mindtracker.MainActivity
import com.octosync.mindtracker.R
import com.octosync.mindtracker.appContainer
import com.octosync.mindtracker.domain.DateKeys
import com.octosync.mindtracker.domain.Mood

// Mirrors res/values(-night)/colors.xml widget_* colours
private val OnSurface = ColorProvider(day = Color(0xFF1B1F24), night = Color(0xFFF1F5F9))
private val OnSurfaceVariant = ColorProvider(day = Color(0xFF5C6470), night = Color(0xFF94A3B8))

class MoodGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = context.appContainer.moodRepository.latestForDate(DateKeys.today())
        val mood = Mood.fromKey(today?.mood)
        val title = context.getString(R.string.widget_title_today)
        val prompt = context.getString(R.string.widget_prompt)
        val tapHint = context.getString(R.string.widget_tap_to_open)
        val moodLabel = mood?.let { context.getString(it.label) }
        val moodLabels = Mood.entries.associateWith { context.getString(it.label) }

        provideContent {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_background))
                    .padding(16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (mood != null && moodLabel != null) {
                    LoggedContent(context, mood, title, moodLabel, tapHint)
                } else {
                    PickerContent(context, prompt, moodLabels)
                }
            }
        }
    }

    @Composable
    private fun LoggedContent(context: Context, mood: Mood, title: String, label: String, hint: String) {
        Row(
            modifier = GlanceModifier.fillMaxSize().clickable(actionStartActivity(openIntent(context, null))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = mood.emoji, style = TextStyle(fontSize = 40.sp))
            Spacer(GlanceModifier.width(14.dp))
            Column {
                Text(text = title, style = TextStyle(color = OnSurfaceVariant, fontSize = 12.sp))
                Text(
                    text = label,
                    style = TextStyle(
                        color = OnSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(text = hint, style = TextStyle(color = OnSurfaceVariant, fontSize = 12.sp))
            }
        }
    }

    @Composable
    private fun PickerContent(context: Context, prompt: String, labels: Map<Mood, String>) {
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = prompt,
                style = TextStyle(
                    color = OnSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(GlanceModifier.height(10.dp))
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Mood.entries.forEach { mood ->
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity(openIntent(context, mood))),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(text = mood.emoji, style = TextStyle(fontSize = 28.sp))
                        Text(
                            text = labels.getValue(mood),
                            maxLines = 1,
                            style = TextStyle(color = OnSurfaceVariant, fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_MOOD = "com.octosync.mindtracker.extra.MOOD"

        fun openIntent(context: Context, mood: Mood?): Intent =
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                // Unique data per mood so each button gets its own PendingIntent
                .setData("mindtracker://checkin/${mood?.key ?: "open"}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (mood != null) putExtra(EXTRA_MOOD, mood.key) }

        suspend fun refresh(context: Context) {
            runCatching { MoodGlanceWidget().updateAll(context) }
        }
    }
}
