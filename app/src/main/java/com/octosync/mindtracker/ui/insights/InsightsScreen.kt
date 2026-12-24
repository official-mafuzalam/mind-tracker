package com.octosync.mindtracker.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import com.octosync.mindtracker.ui.theme.MindTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.octosync.mindtracker.R
import com.octosync.mindtracker.ads.AdBanner
import com.octosync.mindtracker.remote.AdPlacement
import com.octosync.mindtracker.remote.Feature
import com.octosync.mindtracker.remote.rememberRemoteConfig
import com.octosync.mindtracker.domain.InsightPeriod
import com.octosync.mindtracker.domain.InsightsCalculator
import com.octosync.mindtracker.domain.InsightsSummary
import com.octosync.mindtracker.domain.Mood
import com.octosync.mindtracker.domain.TagImpact
import com.octosync.mindtracker.ui.ShareSummary
import com.octosync.mindtracker.ui.appLocale
import com.octosync.mindtracker.ui.components.CardTitle
import com.octosync.mindtracker.ui.components.EmptyState
import com.octosync.mindtracker.ui.components.MoodDonut
import com.octosync.mindtracker.ui.components.MoodLegend
import com.octosync.mindtracker.ui.components.MoodTrendChart
import com.octosync.mindtracker.ui.components.ScreenHeader
import com.octosync.mindtracker.ui.components.SectionCard
import com.octosync.mindtracker.ui.components.StatTile
import com.octosync.mindtracker.ui.components.influenceLabel
import com.octosync.mindtracker.ui.localized
import com.octosync.mindtracker.ui.oneDecimal
import com.octosync.mindtracker.ui.preview.PreviewData
import com.octosync.mindtracker.ui.preview.PreviewSurface
import com.octosync.mindtracker.ui.preview.ScreenPreviews
import com.octosync.mindtracker.ui.shareText

@Composable
fun InsightsScreen(
    contentPadding: PaddingValues,
    onStartCheckIn: () -> Unit,
    viewModel: InsightsViewModel = viewModel(factory = InsightsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    InsightsContent(
        state = state,
        contentPadding = contentPadding,
        onPeriod = viewModel::setPeriod,
        onShare = { summary -> context.shareText(ShareSummary.build(context, summary, state.period)) },
        onStartCheckIn = onStartCheckIn,
        showShare = rememberRemoteConfig().isFeatureEnabled(Feature.INSIGHTS_SHARE),
    )
}

/** Stateless Insights screen (previewable). */
@Composable
fun InsightsContent(
    state: InsightsUiState,
    contentPadding: PaddingValues,
    onPeriod: (InsightPeriod) -> Unit,
    onShare: (InsightsSummary) -> Unit,
    onStartCheckIn: () -> Unit,
    showShare: Boolean = true,
) {
    val summary = state.summary

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        ScreenHeader(title = stringResource(R.string.insights_title), subtitle = stringResource(R.string.insights_subtitle)) {
            if (showShare && summary != null && !summary.isEmpty) {
                IconButton(onClick = { onShare(summary) }) {
                    Icon(Icons.Rounded.IosShare, contentDescription = stringResource(R.string.share_summary))
                }
            }
        }

        PeriodSelector(state.period, onPeriod)

        when {
            state.loading || summary == null -> Unit
            summary.isEmpty -> EmptyState(
                icon = androidx.compose.material.icons.Icons.Rounded.Spa,
                title = stringResource(if (state.hasAnyEntries) R.string.insights_empty_period_title else R.string.insights_empty_title),
                body = stringResource(R.string.insights_empty_body),
                action = {
                    Button(onClick = onStartCheckIn) { Text(stringResource(R.string.checkin_now)) }
                },
            )
            else -> InsightsBody(summary)
        }

        AdBanner(placement = AdPlacement.INSIGHTS_BANNER, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PeriodSelector(selected: InsightPeriod, onSelect: (InsightPeriod) -> Unit) {
    val labels = listOf(
        InsightPeriod.WEEK to R.string.period_week,
        InsightPeriod.MONTH to R.string.period_month,
        InsightPeriod.YEAR to R.string.period_year,
        InsightPeriod.ALL to R.string.period_all,
    )
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { index, (period, label) ->
            SegmentedButton(
                selected = period == selected,
                onClick = { onSelect(period) },
                shape = SegmentedButtonDefaults.itemShape(index, labels.size),
                icon = {},
            ) {
                Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun InsightsBody(summary: InsightsSummary) {
    val locale = appLocale()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                value = summary.checkIns.localized(locale),
                label = stringResource(R.string.stat_checkins),
                icon = rememberVectorPainter(Icons.Rounded.EditNote),
                iconTint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            val avg = summary.averageValence
            StatTile(
                value = avg?.let { stringResource(R.string.avg_mood_value, it.oneDecimal(locale)) } ?: "–",
                label = stringResource(R.string.stat_average),
                icon = painterResource((avg?.let { Mood.nearest(it) } ?: Mood.OKAY).icon),
                iconTint = avg?.let { MindTheme.moods.of(Mood.nearest(it)) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                value = summary.currentStreak.localized(locale),
                label = stringResource(R.string.stat_current_streak),
                icon = rememberVectorPainter(Icons.Rounded.LocalFireDepartment),
                iconTint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.weight(1f),
            )
            StatTile(
                value = summary.bestStreak.localized(locale),
                label = stringResource(R.string.stat_best_streak),
                icon = rememberVectorPainter(Icons.Rounded.EmojiEvents),
                iconTint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
            )
        }
    }

    SectionCard {
        CardTitle(stringResource(R.string.mood_mix_title), stringResource(R.string.mood_mix_subtitle))
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            MoodDonut(
                distribution = summary.distribution,
                centerValue = summary.checkIns.localized(locale),
                centerLabel = stringResource(R.string.stat_checkins),
            )
        }
        Spacer(Modifier.height(20.dp))
        MoodLegend(summary.distribution)
    }

    SectionCard {
        CardTitle(stringResource(R.string.trend_title), stringResource(R.string.trend_subtitle))
        Spacer(Modifier.height(16.dp))
        MoodTrendChart(summary.trend)
    }

    if (summary.booster != null || summary.drain != null) {
        summary.booster?.let { ImpactCard(it, positive = true) }
        summary.drain?.let { ImpactCard(it, positive = false) }
    } else {
        SectionCard(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.Top) {
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.influences_tip), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun ImpactCard(impact: TagImpact, positive: Boolean) {
    val locale = appLocale()
    val accent = if (positive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    SectionCard(color = accent.copy(alpha = 0.10f), borderColor = accent.copy(alpha = 0.3f)) {
        Text(
            stringResource(if (positive) R.string.top_booster else R.string.top_drain),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
        )
        Spacer(Modifier.height(6.dp))
        Text(influenceLabel(impact.tag), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        val delta = kotlin.math.abs(impact.delta).oneDecimal(locale)
        Text(
            stringResource(
                if (positive) R.string.booster_body else R.string.drain_body,
                delta,
                impact.count.localized(locale),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ------------------------------------------------------------------------------------------
// Previews
// ------------------------------------------------------------------------------------------

@Composable
private fun InsightsPreview(state: InsightsUiState) {
    PreviewSurface {
        InsightsContent(state, PaddingValues(0.dp), onPeriod = {}, onShare = {}, onStartCheckIn = {})
    }
}

@ScreenPreviews
@Composable
private fun InsightsMonthPreview() = InsightsPreview(
    InsightsUiState(
        loading = false,
        period = InsightPeriod.MONTH,
        summary = PreviewData.summary(InsightPeriod.MONTH),
        hasAnyEntries = true,
    ),
)

@ScreenPreviews
@Composable
private fun InsightsEmptyPreview() = InsightsPreview(
    InsightsUiState(
        loading = false,
        period = InsightPeriod.WEEK,
        summary = InsightsCalculator.summarize(emptyList(), InsightPeriod.WEEK, PreviewData.today),
        hasAnyEntries = false,
    ),
)
