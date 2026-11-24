package com.octosync.mindtracker.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.octosync.mindtracker.R
import com.octosync.mindtracker.data.MoodEntity
import com.octosync.mindtracker.domain.Influence
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.Tags
import com.octosync.mindtracker.ui.appLocale
import com.octosync.mindtracker.ui.localized

/** In-progress check-in. Nothing is saved until the user taps Save (v1 saved on mood tap). */
data class CheckInDraft(
    val mood: Mood? = null,
    val intensity: Int = 5,
    val tags: Set<String> = emptySet(),
    val note: String = "",
) {
    companion object {
        const val NOTE_LIMIT = 280

        fun from(entry: MoodEntity) = CheckInDraft(
            mood = Mood.fromKey(entry.mood),
            intensity = entry.intensity.coerceIn(1, 10),
            tags = Tags.parse(entry.tags).toSet(),
            note = entry.note,
        )
    }
}

@Composable
fun influenceLabel(key: String): String =
    Influence.fromKey(key)?.let { "${it.emoji} ${stringResource(it.label)}" } ?: key

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckInForm(
    draft: CheckInDraft,
    title: String,
    saving: Boolean,
    onMood: (Mood) -> Unit,
    onIntensity: (Int) -> Unit,
    onToggleTag: (String) -> Unit,
    onNote: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    onCancel: (() -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val locale = appLocale()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionCard {
            CardTitle(title, stringResource(R.string.checkin_mood_subtitle))
            Spacer(Modifier.height(16.dp))
            MoodPicker(selected = draft.mood, onSelect = onMood)
        }

        AnimatedVisibility(
            visible = draft.mood != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            CardTitle(stringResource(R.string.intensity_title), stringResource(R.string.intensity_subtitle))
                        }
                        Pill(stringResource(R.string.intensity_value, draft.intensity.localized(locale)), color = MaterialTheme.colorScheme.secondaryContainer)
                    }
                    Spacer(Modifier.height(8.dp))
                    Slider(
                        value = draft.intensity.toFloat(),
                        onValueChange = {
                            val v = it.toInt()
                            if (v != draft.intensity) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            onIntensity(v)
                        },
                        valueRange = 1f..10f,
                        steps = 8,
                    )
                    Row {
                        Text(stringResource(R.string.intensity_mild), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        Text(stringResource(R.string.intensity_moderate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.weight(1f))
                        Text(stringResource(R.string.intensity_intense), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                SectionCard {
                    CardTitle(stringResource(R.string.influences_title), stringResource(R.string.influences_subtitle))
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val known = Influence.entries.map { it.key }
                        // Keep custom/legacy tags visible so editing never silently drops them
                        val extra = draft.tags.filter { tag -> known.none { it.equals(tag, ignoreCase = true) } }
                        (known + extra).forEach { key ->
                            val selected = draft.tags.any { it.equals(key, ignoreCase = true) }
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleTag(key) },
                                label = { Text(influenceLabel(key)) },
                            )
                        }
                    }
                }

                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.note_private_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft.note,
                        onValueChange = onNote,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.note_placeholder)) },
                        minLines = 3,
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        supportingText = {
                            Text(
                                stringResource(
                                    R.string.note_counter,
                                    draft.note.length.localized(locale),
                                    CheckInDraft.NOTE_LIMIT.localized(locale),
                                ),
                            )
                        },
                        shape = MaterialTheme.shapes.medium,
                    )
                }

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSave()
                    },
                    enabled = !saving && draft.mood != null,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    if (saving) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.save_checkin), style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (onCancel != null) {
                    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }
}
