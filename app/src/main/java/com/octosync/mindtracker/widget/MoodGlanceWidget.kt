package com.octosync.mindtracker.widget

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.Image
import androidx.glance.layout.size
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
import androidx.glance.unit.ColorProvider as GlanceColorProvider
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
            MoodImage(mood, size = 44)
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
                        MoodImage(mood, size = 30)
                        Spacer(GlanceModifier.height(4.dp))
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

/** Same mood colours as the app theme, so the widget matches in light and dark. */
private fun moodColor(mood: Mood): GlanceColorProvider = when (mood) {
    Mood.GOOD -> ColorProvider(day = Color(0xFF2E9E6B), night = Color(0xFF5CC995))
    Mood.OKAY -> ColorProvider(day = Color(0xFFD1922A), night = Color(0xFFF2B84B))
    Mood.TIRED -> ColorProvider(day = Color(0xFF7A6BD1), night = Color(0xFFA295F0))
    Mood.LOW -> ColorProvider(day = Color(0xFF3D82CC), night = Color(0xFF6AA8EE))
    Mood.ANXIOUS -> ColorProvider(day = Color(0xFFD45A50), night = Color(0xFFF07F74))
}

@Composable
private fun MoodImage(mood: Mood, size: Int) {
    Image(
        provider = ImageProvider(mood.icon),
        contentDescription = null,
        colorFilter = ColorFilter.tint(moodColor(mood)),
        modifier = GlanceModifier.size(size.dp),
    )
}
