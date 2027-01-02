package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.albatora.app.R
import com.albatora.app.domain.LiveShiftSnapshot
import com.albatora.app.domain.PaydayCountdownInfo
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.RecoverableShiftCandidate
import com.albatora.app.domain.SettlementSummary
import com.albatora.app.domain.ShiftConflictDetector
import com.albatora.app.domain.WeeklyHoursTier
import com.albatora.app.model.Job
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.UserPersona
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.buttons.IrisTextButton
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import java.time.YearMonth
import java.util.Locale

@Composable
internal fun ActiveFocusTimerCard(
    allShifts: List<LiveShiftSnapshot>,
    selectedShift: LiveShiftSnapshot,
    selectedTangible: TangibleItem?,
    onSelectShift: (String) -> Unit,
    onOpenTangibleManager: () -> Unit,
    onToggleBreak: () -> Unit,
    onClockOut: () -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val accent = Color(selectedShift.colorHex)

    AlbaHeroCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = accent,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            if (allShifts.size > 1) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(allShifts, key = { it.runtimeKey }) { s ->
                        IrisChip(
                            text = s.title,
                            selected = s.runtimeKey == selectedShift.runtimeKey,
                            onClick = { onSelectShift(s.runtimeKey) }
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbaIconTile(iconKey = selectedShift.emoji, accentColor = accent, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    IrisText(
                        text = selectedShift.title,
                        style = IrisTheme.typography.headline,
                        color = colors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IrisText(
                        text = if (selectedShift.isPaused) {
                            stringResource(
                                R.string.home_active_paused,
                                selectedShift.pauseReason ?: stringResource(R.string.home_active_default_pause)
                            )
                        } else {
                            stringResource(
                                R.string.home_active_working,
                                PayrollCalculator.formatWon(selectedShift.unitAmount)
                            )
                        },
                        style = IrisTheme.typography.caption.tnum(),
                        color = if (selectedShift.isPaused) semantic.warning else colors.contentSecondary
                    )
                }
                if (selectedShift.isBoostActive) {
                    AlbaStatusPill(
                        text = String.format(Locale.US, "%.1fx", selectedShift.boostMultiplier),
                        backgroundColor = semantic.warningSoft,
                        contentColor = semantic.onWarningSoft
                    )
                }
            }

            OdometerText(
                text = PayrollCalculator.formatWon(selectedShift.liveEarnedWon.toLong()),
                style = IrisTheme.typography.largeTitle,
                color = if (selectedShift.isPaused) colors.contentSecondary else colors.accentText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val plannedEnd = selectedShift.plannedEndEpochMillis
                val plannedTotalMs = if (plannedEnd != null) (plannedEnd - selectedShift.startEpochMillis).coerceAtLeast(0L) else null
                val overtimeMs = if (plannedTotalMs != null) (selectedShift.elapsedWorkMillis - plannedTotalMs).coerceAtLeast(0L) else 0L
                val regularMs = (selectedShift.elapsedWorkMillis - overtimeMs).coerceAtLeast(0L)
                val elapsedLabel = if (overtimeMs >= 60_000L) {
                    "정규 ${PayrollCalculator.formatDurationKorean((regularMs / 60_000L).toInt())} · 연장 +${PayrollCalculator.formatDurationKorean((overtimeMs / 60_000L).toInt())}"
                } else {
                    stringResource(
                        R.string.home_active_elapsed,
                        PayrollCalculator.formatDurationKorean((selectedShift.elapsedWorkMillis / 60_000L).toInt())
                    )
                }
                IrisText(
                    text = elapsedLabel,
                    style = IrisTheme.typography.caption.tnum(),
                    color = if (overtimeMs >= 60_000L) semantic.warning else colors.contentSecondary
                )
                IrisText(
                    text = stringResource(
                        R.string.home_active_rate_per_min,
                        String.format(Locale.US, "%,.0f", selectedShift.perMinuteRateWon)
                    ),
                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                    color = colors.accentText
                )
            }

            selectedShift.progressFraction?.let { frac ->
                IrisProgressBar(
                    progress = frac.coerceIn(0f, 1f),
                    color = accent,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedTangible != null && selectedTangible.unitPrice > 0L) {
                val qty = selectedShift.liveEarnedWon / selectedTangible.unitPrice.toDouble()
                Row(
                    modifier = Modifier
                        .albaPressable(
                            shape = AlbaIris.shapes.pill,
                            pressedScale = 0.96f,
                            onClick = onOpenTangibleManager
                        )
                        .background(AlbaIris.colors.surfaceElevated)
                        .padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisIcon(AlbaIcons.resolveWorkplace(selectedTangible.emoji), null, tint = colors.accentText, size = 14.dp)
                    IrisText(
                        text = "${selectedTangible.name} 약 ${String.format(Locale.US, "%.2f", qty)}개",
                        style = IrisTheme.typography.caption.tnum(),
                        color = colors.contentSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisSecondaryButton(
                    text = stringResource(if (selectedShift.isPaused) R.string.home_active_btn_resume else R.string.home_active_btn_pause),
                    leadingIcon = if (selectedShift.isPaused) AlbaIcons.Play else AlbaIcons.Pause,
                    containerColor = if (selectedShift.isPaused) semantic.successSoft else colors.surfaceVariant,
                    contentColor = if (selectedShift.isPaused) semantic.onSuccessSoft else colors.content,
                    onClick = onToggleBreak,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                IrisPrimaryButton(
                    text = stringResource(R.string.home_active_btn_clock_out),
                    leadingIcon = AlbaIcons.Stop,
                    color = semantic.dangerButton,
                    onClick = onClockOut,
                    compact = true,
                    modifier = Modifier.weight(1.25f)
                )
                IrisIconButton(
                    icon = IrisIcons.Plus,
                    onClick = onOpenStopwatch,
                    contentDescription = stringResource(R.string.home_active_add_stopwatch),
                    style = IconButtonStyle.Glass,
                    size = 44.dp
                )
            }
        }
    }
}

@Composable
internal fun EmptyOnboardingFocusCard(
    defaultMinWage: Long,
    userPersona: UserPersona,
    onAddRegularJob: () -> Unit,
    onQuickAddShortTerm: () -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    AlbaHeroCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = colors.accent,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            AlbaStatusPill(
                text = userPersona.label,
                backgroundColor = semantic.infoSoft,
                contentColor = colors.accentText
            )
            IrisText(
                text = stringResource(R.string.home_empty_hero_title),
                style = IrisTheme.typography.title,
                color = colors.content
            )
            IrisText(
                text = stringResource(R.string.home_empty_hero_desc, PayrollCalculator.formatWon(defaultMinWage)),
                style = IrisTheme.typography.caption.tnum(),
                color = colors.contentSecondary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IrisPrimaryButton(
                    text = stringResource(R.string.home_empty_cta_regular),
                    onClick = onAddRegularJob,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                IrisSecondaryButton(
                    text = stringResource(R.string.home_empty_cta_short),
                    containerColor = semantic.successSoft,
                    contentColor = semantic.onSuccessSoft,
                    onClick = onQuickAddShortTerm,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                IrisTextButton(
                    text = stringResource(R.string.home_empty_cta_stopwatch),
                    onClick = onOpenStopwatch,
                    color = colors.accentText
                )
            }
        }
    }
}

@Composable
internal fun StandbyFocusCard(
    jobs: List<Job>,
    templates: List<ShortTermTemplate>,
    onStartJob: (Job) -> Unit,
    onStartTemplate: (ShortTermTemplate) -> Unit,
    onOpenStopwatch: () -> Unit
) {
    val colors = IrisTheme.colors
    AlbaHeroCard(
        modifier = Modifier.fillMaxWidth(),
        accentColor = colors.accent,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    IrisText(
                        text = stringResource(R.string.home_standby_title),
                        style = IrisTheme.typography.title,
                        color = colors.content
                    )
                    IrisText(
                        text = stringResource(R.string.home_standby_desc),
                        style = IrisTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                }
                IrisIcon(AlbaIcons.Clock, null, tint = colors.accentText, size = 26.dp)
            }
            if (jobs.isNotEmpty() || templates.isNotEmpty()) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(jobs, key = { "qs_job_${it.id}" }) { job ->
                        IrisChip(
                            text = job.name,
                            selected = false,
                            onClick = { onStartJob(job) }
                        )
                    }
                    items(templates, key = { "qs_tpl_${it.id}" }) { tpl ->
                        IrisChip(
                            text = tpl.name,
                            selected = false,
                            onClick = { onStartTemplate(tpl) }
                        )
                    }
                }
            }
            IrisPrimaryButton(
                text = stringResource(R.string.home_standby_cta),
                leadingIcon = AlbaIcons.Play,
                color = AlbaTheme.semantic.successButton,
                onClick = onOpenStopwatch,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun MonthlyOverviewHeroCard(
    currentMonth: YearMonth,
    monthSummary: SettlementSummary,
    livePlusMonth: Long,
    selectedTangible: TangibleItem?,
    onOpenAnalytics: () -> Unit,
    onOpenTangibleManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    AlbaHeroCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = colors.accent,
        onClick = onOpenAnalytics,
        contentPadding = PaddingValues(AlbaIris.spacing.lg)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = stringResource(R.string.home_monthly_title, currentMonth.monthValue),
                    style = IrisTheme.typography.caption,
                    color = colors.contentSecondary
                )
                AlbaStatusPill(
                    text = stringResource(R.string.home_monthly_analytics_pill),
                    backgroundColor = semantic.infoSoft,
                    contentColor = colors.accentText
                )
            }
            OdometerText(
                text = PayrollCalculator.formatWon(livePlusMonth),
                style = IrisTheme.typography.largeTitle,
                color = colors.content
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = stringResource(R.string.home_monthly_shift_count, monthSummary.shiftCount),
                    style = IrisTheme.typography.caption.tnum(),
                    color = colors.contentSecondary
                )
                IrisText(
                    text = stringResource(R.string.home_monthly_duration, PayrollCalculator.formatDurationKorean(monthSummary.totalWorkMinutes)),
                    style = IrisTheme.typography.caption.tnum(),
                    color = colors.contentSecondary
                )
            }
            if (selectedTangible != null && selectedTangible.unitPrice > 0L && livePlusMonth > 0L) {
                val count = livePlusMonth.toDouble() / selectedTangible.unitPrice.toDouble()
                Row(
                    modifier = Modifier
                        .albaPressable(
                            shape = AlbaIris.shapes.pill,
                            pressedScale = 0.96f,
                            onClick = onOpenTangibleManager
                        )
                        .background(AlbaIris.colors.surfaceElevated)
                        .padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisIcon(
                        imageVector = AlbaIcons.resolveWorkplace(selectedTangible.emoji),
                        contentDescription = null,
                        tint = colors.accentText,
                        size = 14.dp
                    )
                    IrisText(
                        text = "이번 달 ${selectedTangible.name} 약 ${String.format(Locale.US, "%.1f", count)}개 상당",
                        style = IrisTheme.typography.caption.tnum(),
                        color = colors.contentSecondary
                    )
                }
            } else if (selectedTangible == null) {
                AlbaStatusPill(
                    text = stringResource(R.string.home_monthly_tangible_add),
                    backgroundColor = colors.surfaceVariant,
                    contentColor = colors.contentSecondary,
                    onClick = onOpenTangibleManager
                )
            }
        }
    }
}

@Composable
internal fun RecoverableShiftBannerCard(
    candidates: List<RecoverableShiftCandidate>,
    onRestore: (RecoverableShiftCandidate) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = semantic.warningSoft,
        contentPadding = PaddingValues(AlbaIris.spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisIcon(AlbaIcons.AlertTriangle, null, tint = semantic.onWarningSoft, size = 18.dp)
                IrisText(
                    text = stringResource(R.string.home_recoverable_title),
                    style = IrisTheme.typography.headline,
                    color = semantic.onWarningSoft
                )
            }
            candidates.forEach { candidate ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = AlbaIris.spacing.sm)) {
                        IrisText(
                            text = candidate.title,
                            style = IrisTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IrisText(
                            text = candidate.dateIso,
                            style = IrisTheme.typography.caption.tnum(),
                            color = colors.contentSecondary
                        )
                    }
                    AlbaStatusPill(
                        text = stringResource(R.string.home_recoverable_action),
                        backgroundColor = semantic.warningButton,
                        contentColor = colors.onAccent,
                        onClick = { onRestore(candidate) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun WeeklyHolidayAndPaydayCard(
    weekWorkedMinutes: Int,
    weeklyHolidayExcluded: Boolean = false,
    weeklyHolidayJobName: String? = null,
    nearestPayday: PaydayCountdownInfo?,
    unpaidAmount: Long,
    unpaidCount: Int,
    scheduledPendingAmount: Long,
    scheduledPendingCount: Int,
    onClickPayday: () -> Unit,
    onClickUnpaid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val targetMinutes = 15 * 60
    val progress = (weekWorkedMinutes.toFloat() / targetMinutes.toFloat()).coerceIn(0f, 1f)
    val eligible = !weeklyHolidayExcluded && weekWorkedMinutes >= targetMinutes
    val weeklyTier = ShiftConflictDetector.classifyWeeklyHours(weekWorkedMinutes)

    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(AlbaIris.spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = if (weeklyHolidayJobName != null) {
                        stringResource(R.string.home_wh_title_job, weeklyHolidayJobName)
                    } else {
                        stringResource(R.string.home_wh_title)
                    },
                    style = IrisTheme.typography.sectionHeader,
                    color = colors.contentSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                AlbaStatusPill(
                    text = when {
                        weeklyHolidayExcluded -> stringResource(R.string.home_wh_excluded)
                        eligible -> stringResource(R.string.home_wh_eligible)
                        else -> stringResource(
                            R.string.home_wh_remaining,
                            PayrollCalculator.formatDurationKorean((targetMinutes - weekWorkedMinutes).coerceAtLeast(0))
                        )
                    },
                    backgroundColor = when {
                        weeklyHolidayExcluded -> semantic.warningSoft
                        eligible -> semantic.successSoft
                        else -> semantic.infoSoft
                    },
                    contentColor = when {
                        weeklyHolidayExcluded -> semantic.onWarningSoft
                        eligible -> semantic.onSuccessSoft
                        else -> colors.accentText
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = "${String.format(Locale.US, "%.1f", weekWorkedMinutes / 60.0)}시간 / 15.0시간",
                    style = IrisTheme.typography.headline.tnum(),
                    color = colors.content
                )
                IrisText(
                    text = "${(progress * 100).toInt()}%",
                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Bold).tnum(),
                    color = if (eligible) semantic.success else colors.accentText
                )
            }
            IrisProgressBar(
                progress = progress,
                color = if (eligible) semantic.success else colors.accent,
                modifier = Modifier.fillMaxWidth()
            )
            if (weeklyTier == WeeklyHoursTier.OVERTIME_40_52 || weeklyTier == WeeklyHoursTier.OVER_52) {
                AlbaStatusPill(
                    text = when (weeklyTier) {
                        WeeklyHoursTier.OVER_52 -> "주 52시간 법정 한도 초과 경고"
                        else -> "주 40시간 초과 · 연장근로 주의"
                    },
                    backgroundColor = if (weeklyTier == WeeklyHoursTier.OVER_52) semantic.dangerSoft else semantic.warningSoft,
                    contentColor = if (weeklyTier == WeeklyHoursTier.OVER_52) semantic.onDangerSoft else semantic.onWarningSoft
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
            ) {
                AlbaMetricTile(
                    modifier = Modifier.weight(1f),
                    onClick = if (nearestPayday != null) onClickPayday else null
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)) {
                        IrisText(stringResource(R.string.home_nearest_payday), style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        if (nearestPayday != null) {
                            IrisText(
                                text = "${nearestPayday.jobName} · ${if (nearestPayday.dDay <= 0) "D-Day" else "D-${nearestPayday.dDay}"}",
                                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                color = colors.content,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            IrisText(stringResource(R.string.home_no_regular_job), style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        }
                    }
                }
                AlbaMetricTile(
                    modifier = Modifier.weight(1f),
                    containerColor = if (unpaidCount > 0) semantic.warningSoft else AlbaIris.colors.surfaceElevated,
                    onClick = onClickUnpaid
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)) {
                        IrisText(
                            text = if (unpaidCount > 0) {
                                stringResource(R.string.home_unpaid_count, unpaidCount)
                            } else {
                                stringResource(R.string.home_scheduled_pending_count, scheduledPendingCount)
                            },
                            style = IrisTheme.typography.caption.tnum(),
                            color = if (unpaidCount > 0) semantic.onWarningSoft else colors.contentTertiary
                        )
                        IrisText(
                            text = PayrollCalculator.formatWon(if (unpaidCount > 0) unpaidAmount else scheduledPendingAmount),
                            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Bold).tnum(),
                            color = if (unpaidCount > 0) semantic.onWarningSoft else colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
