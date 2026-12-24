package com.octosync.mindtracker.ui.onboarding

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octosync.mindtracker.R
import com.octosync.mindtracker.appContainer
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.ui.components.SectionCard
import com.octosync.mindtracker.ui.components.MoodBadge
import com.octosync.mindtracker.ui.formatTimeOfDay
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ScreenPreviews
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 3

@Composable
fun OnboardingScreen(onFinished: () -> Unit, initialPage: Int = 0) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = initialPage) { PAGE_COUNT }
    var name by rememberSaveable { mutableStateOf("") }
    var hour by rememberSaveable { mutableIntStateOf(20) }
    var minute by rememberSaveable { mutableIntStateOf(0) }

    fun finish() {
        scope.launch {
            context.appContainer.settingsRepository.completeOnboarding(name, hour, minute)
            onFinished()
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { finish() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            if (pager.currentPage < PAGE_COUNT - 1) {
                TextButton(onClick = { scope.launch { pager.animateScrollToPage(PAGE_COUNT - 1) } }) {
                    Text(stringResource(R.string.onboarding_skip))
                }
            }
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                when (page) {
                    0 -> IntroPage(
                        art = { FloatingMoods() },
                        title = stringResource(R.string.onboarding_1_title),
                        body = stringResource(R.string.onboarding_1_body),
                    )
                    1 -> IntroPage(
                        art = { com.octosync.mindtracker.ui.components.IconBadge(androidx.compose.material.icons.Icons.Rounded.Lock, size = 140.dp) },
                        title = stringResource(R.string.onboarding_2_title),
                        body = stringResource(R.string.onboarding_2_body),
                    )
                    else -> SetupPage(
                        name = name,
                        onName = { name = it.take(40) },
                        timeLabel = formatTimeOfDay(context, hour, minute),
                        onPickTime = {
                            TimePickerDialog(context, { _, h, m ->
                                hour = h
                                minute = m
                            }, hour, minute, DateFormat.is24HourFormat(context)).show()
                        },
                    )
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            PageDots(current = pager.currentPage)
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (pager.currentPage < PAGE_COUNT - 1) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        finish()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    stringResource(if (pager.currentPage < PAGE_COUNT - 1) R.string.onboarding_next else R.string.onboarding_start),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun IntroPage(art: @Composable () -> Unit, title: String, body: String) {
    Box(Modifier.height(220.dp), contentAlignment = Alignment.Center) { art() }
    Spacer(Modifier.height(24.dp))
    Text(title, style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun FloatingMoods() {
    val transition = rememberInfiniteTransition(label = "float")
    val moods = Mood.entries
    Box(Modifier.size(240.dp, 200.dp)) {
        moods.forEachIndexed { i, mood ->
            val drift by transition.animateFloat(
                initialValue = -8f,
                targetValue = 8f,
                animationSpec = infiniteRepeatable(tween(1600 + i * 270), RepeatMode.Reverse),
                label = "drift$i",
            )
            val positions = listOf(0 to 20, 90 to 0, 170 to 40, 30 to 120, 140 to 130)
            val (x, y) = positions[i]
            MoodBadge(
                mood,
                size = if (i == 1) 76.dp else 56.dp,
                modifier = Modifier.offset { IntOffset(x.dp.roundToPx(), (y + drift).dp.roundToPx()) },
            )
        }
    }
}

@Composable
private fun SetupPage(name: String, onName: (String) -> Unit, timeLabel: String, onPickTime: () -> Unit) {
    com.octosync.mindtracker.ui.components.IconBadge(
        androidx.compose.material.icons.Icons.Rounded.NightsStay,
        size = 96.dp,
        tint = MaterialTheme.colorScheme.secondary,
    )
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.onboarding_3_title), style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(R.string.onboarding_3_body),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))
    OutlinedTextField(
        value = name,
        onValueChange = onName,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.onboarding_name_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        shape = MaterialTheme.shapes.medium,
    )
    Spacer(Modifier.height(12.dp))
    SectionCard(modifier = Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onPickTime)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.onboarding_reminder_label), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.onboarding_reminder_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(timeLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun PageDots(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(PAGE_COUNT) { i ->
            val width by animateDpAsState(if (i == current) 24.dp else 8.dp, label = "dot")
            val color by animateColorAsState(
                if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                label = "dotColor",
            )
            Box(Modifier.height(8.dp).width(width).clip(CircleShape).background(color))
        }
    }
}

@ScreenPreviews
@Composable
private fun OnboardingWelcomePreview() {
    PreviewSurface { OnboardingScreen(onFinished = {}) }
}

@ScreenPreviews
@Composable
private fun OnboardingSetupPreview() {
    PreviewSurface { OnboardingScreen(onFinished = {}, initialPage = 2) }
}
