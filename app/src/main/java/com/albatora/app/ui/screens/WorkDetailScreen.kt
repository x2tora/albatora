package com.albatora.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.albatora.app.R
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisTicketDivider
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.core.IrisTicketShape
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.titleScrollOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private data class TimelineEntry(
    val leftLabel: String,
    val title: String,
    val subtitle: String,
    val amountText: String?,
    val dotColor: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkDetailScreen(
    item: ResolvedRecordItem,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onTogglePaid: () -> Unit,
    onConfirmVirtual: () -> Unit,
    onShowQrDialog: (title: String, payload: String) -> Unit,
    onNotify: (String) -> Unit,
    onQuickAdjust: ((addOvertimeMinutes: Int, addLateMinutes: Int) -> Unit)? = null,
    onOpenDiscrepancy: (() -> Unit)? = null,
    embedded: Boolean = false,
    embeddedContentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val isDark = AlbaTheme.isDark
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val rec = item.record
    val br = item.breakdown
    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { PayrollCalculator.formatDate(today) }

    val expectedPayday = remember(item.job, rec.date) {
        val shiftDate = PayrollCalculator.parseDate(rec.date)
        item.job?.let { PayrollCalculator.expectedPaydayForRecord(it, shiftDate) }
    }
    val isOverdue = !item.isVirtualSchedule &&
        rec.paymentStatus == PaymentStatus.UNPAID &&
        (if (expectedPayday != null) today.isAfter(expectedPayday) else !PayrollCalculator.parseDate(rec.date, today).isAfter(today))

    val stages = listOf("예정", "근무", "근무 확정", "정산 대기", "입금 완료")
    val activeStageIndex = when {
        item.isVirtualSchedule && rec.date > todayIso -> 0
        item.isVirtualSchedule -> 1
        rec.paymentStatus == PaymentStatus.UNPAID && isOverdue -> 3
        rec.paymentStatus == PaymentStatus.UNPAID -> 2
        else -> 4
    }
    var inspectedStage by remember(activeStageIndex) { mutableIntStateOf(activeStageIndex) }
    var showStageTooltip by remember { mutableStateOf(false) }
    var topSectionHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    val stageDescriptions = listOf(
        "근무 예정: ${rec.date} ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
        "근무 시간: 총 ${PayrollCalculator.formatDurationKorean(br.rawDurationMinutes)} 중 인정 ${PayrollCalculator.formatDurationKorean(br.paidWorkMinutes)}",
        if (item.isVirtualSchedule) "자동 스케줄 상태로 아직 확정되지 않았습니다." else "근무 기록 확정 완료 · ${rec.status.label}",
        expectedPayday?.let { "예상 지급일: ${PayrollCalculator.formatDate(it)} (공휴일 보정 반영)" } ?: "단기/직접 등록 건으로 입금 확인이 필요합니다.",
        if (rec.paymentStatus == PaymentStatus.PAID) "입금 완료${rec.paidAtDate?.let { " ($it)" }.orEmpty()}" else "입금 확인 대기 중입니다."
    )

    val missingLegalBreak = br.rawDurationMinutes >= 240 && rec.breakMinutes == 0 && rec.status != ShiftStatus.ABSENT

    val timeline = remember(item, expectedPayday, isOverdue, colors, semantic) {
        buildList {
            add(
                TimelineEntry(
                    leftLabel = PayrollCalculator.formatMinutes(rec.startMinute),
                    title = "출근 및 기본 급여 산정",
                    subtitle = "${rec.payType.label} ${PayrollCalculator.formatWon(rec.unitAmount)} 기준",
                    amountText = PayrollCalculator.formatWon(br.basePay),
                    dotColor = colors.accent
                )
            )
            if (rec.breakMinutes > 0) {
                add(
                    TimelineEntry(
                        leftLabel = "휴게",
                        title = "${rec.breakPayType.label} ${rec.breakMinutes}분",
                        subtitle = if (rec.breakPayType.name == "UNPAID") "급여 산정 시간에서 차감" else "유급 휴게로 포함",
                        amountText = null,
                        dotColor = colors.contentTertiary
                    )
                )
            }
            if (br.allowancePay > 0L) {
                add(
                    TimelineEntry(
                        leftLabel = "가산",
                        title = "야간 · 연장 · 휴일 수당",
                        subtitle = "야간 ${br.nightMinutes}분 / 연장 ${br.overtimeMinutes}분 / 휴일 ${br.holidayMinutes}분",
                        amountText = "+${PayrollCalculator.formatWon(br.allowancePay)}",
                        dotColor = semantic.info
                    )
                )
            }
            if (rec.overtimeMinutes > 0 || rec.lateMinutes > 0 || rec.manualPauseMinutes > 0) {
                val baseScheduled = PayrollCalculator.rawDurationMinutes(rec.startMinute, rec.endMinute)
                add(
                    TimelineEntry(
                        leftLabel = "조정",
                        title = "정규 · 연장 · 지각 구분",
                        subtitle = buildList {
                            add("정규 ${PayrollCalculator.formatDurationKorean((baseScheduled - rec.lateMinutes).coerceAtLeast(0))}")
                            if (rec.overtimeMinutes > 0) add("연장 +${PayrollCalculator.formatDurationKorean(rec.overtimeMinutes)}")
                            if (rec.lateMinutes > 0) add("지각 -${PayrollCalculator.formatDurationKorean(rec.lateMinutes)}")
                            if (rec.manualPauseMinutes > 0) add("수동휴게 -${PayrollCalculator.formatDurationKorean(rec.manualPauseMinutes)}")
                        }.joinToString(" · "),
                        amountText = null,
                        dotColor = semantic.warning
                    )
                )
            }
            if (br.nonTaxableAllowance > 0L) {
                add(
                    TimelineEntry(
                        leftLabel = "비과세",
                        title = "비과세 식대 · 교통비 (지급)",
                        subtitle = "과세 대상 제외 별도 지급",
                        amountText = "+${PayrollCalculator.formatWon(br.nonTaxableAllowance)}",
                        dotColor = semantic.success
                    )
                )
            }
            if (br.siteBonus > 0L) {
                add(
                    TimelineEntry(
                        leftLabel = "지원금",
                        title = "현장 지원금 · 보너스",
                        subtitle = "추가 지급 항목",
                        amountText = "+${PayrollCalculator.formatWon(br.siteBonus)}",
                        dotColor = semantic.success
                    )
                )
            }
            add(
                TimelineEntry(
                    leftLabel = PayrollCalculator.formatMinutes(rec.endMinute),
                    title = "퇴근 및 세전 합계",
                    subtitle = "총 ${PayrollCalculator.formatDurationKorean(br.paidWorkMinutes)} 인정",
                    amountText = PayrollCalculator.formatWon(br.grossPay),
                    dotColor = colors.content
                )
            )
            val deductions = br.taxAmount + br.agencyFee + br.transportExpense + br.mealExpense + br.extraDeduction
            if (deductions > 0L) {
                add(
                    TimelineEntry(
                        leftLabel = "공제",
                        title = "세금 · 수수료 · 경비 공제",
                        subtitle = buildList {
                            if (br.taxAmount > 0L) add("세금 ${PayrollCalculator.formatWon(br.taxAmount)}")
                            if (br.agencyFee > 0L) add("수수료 ${PayrollCalculator.formatWon(br.agencyFee)}")
                            if (br.transportExpense + br.mealExpense > 0L) add("경비 ${PayrollCalculator.formatWon(br.transportExpense + br.mealExpense)}")
                            if (br.extraDeduction > 0L) add("추가공제 ${PayrollCalculator.formatWon(br.extraDeduction)}")
                        }.joinToString(" · "),
                        amountText = "-${PayrollCalculator.formatWon(deductions)}",
                        dotColor = semantic.danger
                    )
                )
            }
            add(
                TimelineEntry(
                    leftLabel = expectedPayday?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: "정산",
                    title = when {
                        rec.paymentStatus == PaymentStatus.PAID -> "입금 완료"
                        isOverdue -> "미수금"
                        else -> "입금 대기"
                    },
                    subtitle = "최종 실수령 예정액",
                    amountText = PayrollCalculator.formatWon(br.netPay),
                    dotColor = when {
                        rec.paymentStatus == PaymentStatus.PAID -> semantic.success
                        isOverdue -> semantic.danger
                        else -> semantic.warning
                    }
                )
            )
        }
    }

    val actionBar: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (embedded) {
                IrisIconButton(
                    icon = AlbaIcons.Edit,
                    onClick = onEdit,
                    contentDescription = "수정"
                )
            }
            IrisSecondaryButton(
                text = "PNG",
                leadingIcon = AlbaIcons.Share,
                compact = true,
                modifier = Modifier.weight(0.85f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                onClick = {
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            ExportManager.renderWorkDetailCardPngUri(context, item)
                        }
                        res.onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "근무 카드 공유") }
                            .onFailure { onNotify("이미지 카드 생성 실패") }
                    }
                }
            )
            IrisSecondaryButton(
                text = "QR",
                leadingIcon = AlbaIcons.QrCode,
                compact = true,
                modifier = Modifier.weight(0.8f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                onClick = {
                    onShowQrDialog(rec.title, ExportManager.buildWorkSharePayload(item))
                }
            )
            IrisPrimaryButton(
                text = if (item.isVirtualSchedule) "근무 확정" else if (rec.paymentStatus == PaymentStatus.UNPAID) "입금 완료" else "입금 대기 전환",
                color = when {
                    item.isVirtualSchedule -> colors.accent
                    rec.paymentStatus == PaymentStatus.UNPAID -> semantic.successButton
                    else -> semantic.warningButton
                },
                compact = true,
                modifier = Modifier.weight(1.45f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                onClick = {
                    if (item.isVirtualSchedule) onConfirmVirtual() else onTogglePaid()
                }
            )
        }
    }

    val detailBody: LazyListScope.() -> Unit = {
            // 1. Boarding-Pass Hero Card (Tier 1)
            item(key = "wd_hero") {
                val notchY = if (topSectionHeightPx > 0) {
                    topSectionHeightPx + with(density) { 10.dp.toPx() }
                } else {
                    -1f
                }
                val ticketShape = remember(notchY) {
                    IrisTicketShape(
                        cornerRadius = 24.dp,
                        notchRadius = 10.dp,
                        notchCenterYPx = notchY
                    )
                }
                AlbaHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    accentColor = Color(rec.colorHex),
                    shape = ticketShape,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { topSectionHeightPx = it.height }
                            .padding(AlbaIris.spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
                        ) {
                            AlbaIconTile(rec.emoji, Color(rec.colorHex), size = 46.dp)
                            IrisText(
                                text = rec.title,
                                style = IrisTheme.typography.title,
                                color = colors.content,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            AlbaStatusPill(
                                text = when {
                                    item.isVirtualSchedule -> "예정"
                                    rec.paymentStatus == PaymentStatus.PAID -> "입금 완료"
                                    isOverdue -> "미수금"
                                    else -> "입금 대기"
                                },
                                backgroundColor = when {
                                    item.isVirtualSchedule -> semantic.infoSoft
                                    rec.paymentStatus == PaymentStatus.PAID -> semantic.successSoft
                                    isOverdue -> semantic.dangerSoft
                                    else -> semantic.warningSoft
                                },
                                contentColor = when {
                                    item.isVirtualSchedule -> colors.accentText
                                    rec.paymentStatus == PaymentStatus.PAID -> semantic.onSuccessSoft
                                    isOverdue -> semantic.onDangerSoft
                                    else -> semantic.onWarningSoft
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IrisText(
                                text = "${rec.date} · ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
                                style = IrisTheme.typography.caption.tnum(),
                                color = colors.contentSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = AlbaIris.spacing.xs)
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .albaPressable(
                                        shape = AlbaIris.shapes.xs,
                                        pressedScale = 0.92f,
                                        haptic = IrisHaptic.Tap,
                                        onClick = {
                                            clipboard.setText(AnnotatedString(ExportManager.buildWorkSharePayload(item)))
                                            onNotify("근무 명세를 복사했습니다")
                                        }
                                    )
                                    .background(colors.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                IrisIcon(AlbaIcons.Copy, "복사", tint = colors.contentSecondary, size = 15.dp)
                            }
                        }
                    }

                    // Perforation divider aligned with the card's semicircular edge cutouts
                    IrisTicketDivider(color = colors.content.copy(alpha = if (isDark) 0.18f else 0.14f))

                    Column(
                        modifier = Modifier.padding(AlbaIris.spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                    ) {
                        IrisText("실수령액", style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        OdometerText(
                            text = PayrollCalculator.formatWon(br.netPay),
                            style = IrisTheme.typography.largeTitle,
                            color = colors.content
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AlbaStatusPill(
                                text = "${rec.payType.label} ${PayrollCalculator.formatWon(rec.unitAmount)}",
                                backgroundColor = colors.surfaceVariant,
                                contentColor = colors.contentSecondary
                            )
                            AlbaStatusPill(
                                text = PayrollCalculator.formatDurationKorean(br.paidWorkMinutes),
                                backgroundColor = colors.surfaceVariant,
                                contentColor = colors.contentSecondary
                            )
                            rec.tags.forEach { tag ->
                                AlbaStatusPill(
                                    text = "#$tag",
                                    backgroundColor = semantic.infoSoft,
                                    contentColor = colors.accentText
                                )
                            }
                        }
                    }
                }
            }

            // 2. Quick Shift Adjustments (+30m / +1h / late -15m) & Deposit Check
            if (rec.status != ShiftStatus.ABSENT && (onQuickAdjust != null || onOpenDiscrepancy != null)) {
                item(key = "wd_quick_adjust", contentType = "quick_adjust") {
                    AlbaSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        contentPadding = PaddingValues(AlbaIris.spacing.md)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                            IrisText(
                                text = "빠른 근무 조정 · 입금 대조",
                                style = IrisTheme.typography.sectionHeader,
                                color = colors.contentSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                            ) {
                                if (onQuickAdjust != null) {
                                    AlbaStatusPill(
                                        text = "+30분 연장",
                                        backgroundColor = semantic.successSoft,
                                        contentColor = semantic.onSuccessSoft,
                                        onClick = {
                                            onQuickAdjust(30, 0)
                                            onNotify("+30분 연장을 반영했습니다")
                                        }
                                    )
                                    AlbaStatusPill(
                                        text = "+1시간 연장",
                                        backgroundColor = semantic.successSoft,
                                        contentColor = semantic.onSuccessSoft,
                                        onClick = {
                                            onQuickAdjust(60, 0)
                                            onNotify("+1시간 연장을 반영했습니다")
                                        }
                                    )
                                    AlbaStatusPill(
                                        text = "지각 -15분",
                                        backgroundColor = semantic.warningSoft,
                                        contentColor = semantic.onWarningSoft,
                                        onClick = {
                                            onQuickAdjust(0, 15)
                                            onNotify("지각 15분 차감을 반영했습니다")
                                        }
                                    )
                                }
                                if (onOpenDiscrepancy != null) {
                                    AlbaStatusPill(
                                        text = "입금 대조",
                                        backgroundColor = semantic.infoSoft,
                                        contentColor = colors.accentText,
                                        onClick = onOpenDiscrepancy
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Interactive 5-stage progress track
            item(key = "wd_stages") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisText(
                            text = "정산 진행 단계",
                            style = IrisTheme.typography.sectionHeader,
                            color = colors.contentSecondary
                        )
                        val stageTrackColor = colors.content.copy(alpha = if (isDark) 0.20f else 0.14f)
                        val stageActiveLineColor = if (activeStageIndex == 4) semantic.success else colors.accent
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = AlbaIris.spacing.xxs)
                                    .height(20.dp)
                            ) {
                                val step = size.width / stages.size.toFloat()
                                val centerY = size.height / 2f
                                val startX = step * 0.5f
                                val endX = size.width - step * 0.5f
                                val strokePx = 2.dp.toPx()
                                drawLine(
                                    color = stageTrackColor,
                                    start = Offset(startX, centerY),
                                    end = Offset(endX, centerY),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round
                                )
                                if (activeStageIndex > 0) {
                                    val activeEndX = step * (activeStageIndex + 0.5f)
                                    drawLine(
                                        color = stageActiveLineColor,
                                        start = Offset(startX, centerY),
                                        end = Offset(activeEndX, centerY),
                                        strokeWidth = strokePx,
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                stages.forEachIndexed { idx, label ->
                                    val reached = idx <= activeStageIndex
                                    val selected = idx == inspectedStage && showStageTooltip
                                    val stageAccent = when {
                                        idx == 4 && activeStageIndex == 4 -> semantic.success
                                        idx == 3 && isOverdue -> semantic.warning
                                        else -> colors.accent
                                    }
                                    val dotSize by animateDpAsState(
                                        targetValue = if (selected) 20.dp else 14.dp,
                                        animationSpec = AlbaIris.motion.snappyDp(),
                                        label = "stage_dot_$idx"
                                    )
                                    val dotFill by animateColorAsState(
                                        targetValue = if (reached) stageAccent else colors.surfaceVariant,
                                        animationSpec = AlbaIris.motion.snappyColor(),
                                        label = "stage_fill_$idx"
                                    )
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .albaPressable(
                                                shape = AlbaIris.shapes.xs,
                                                pressedScale = 0.96f,
                                                haptic = IrisHaptic.Selection,
                                                onClick = {
                                                    if (inspectedStage == idx && showStageTooltip) {
                                                        showStageTooltip = false
                                                    } else {
                                                        inspectedStage = idx
                                                        showStageTooltip = true
                                                    }
                                                }
                                            )
                                            .padding(vertical = AlbaIris.spacing.xxs),
                                        verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)
                                    ) {
                                        Box(
                                            modifier = Modifier.size(20.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(dotSize)
                                                    .clip(AlbaIris.shapes.pill)
                                                    .background(dotFill)
                                            )
                                        }
                                        IrisText(
                                            text = label,
                                            style = IrisTheme.typography.caption.copy(
                                                fontWeight = if (idx == activeStageIndex) FontWeight.Bold else FontWeight.Medium
                                            ).tnum(),
                                            color = if (reached) colors.content else colors.contentTertiary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showStageTooltip,
                            enter = expandVertically(AlbaIris.motion.smoothIntSize()) + fadeIn(AlbaIris.motion.smoothSpring),
                            exit = shrinkVertically(AlbaIris.motion.smoothIntSize()) + fadeOut(AlbaIris.motion.snappySpring)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AlbaIris.shapes.sm)
                                    .background(semantic.infoSoft)
                                    .padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                            ) {
                                IrisText(
                                    text = "[${stages[inspectedStage]}] ${stageDescriptions[inspectedStage]}",
                                    style = IrisTheme.typography.bodySmall.tnum(),
                                    color = colors.accentText
                                )
                            }
                        }
                    }
                }
            }

            // 3. Anomaly / Warning One-Tap Resolution Banner
            if (isOverdue || (item.isVirtualSchedule && rec.date <= todayIso) || missingLegalBreak) {
                item(key = "wd_anomaly") {
                    val (bannerTitle, bannerSub, actionLabel, onAction) = when {
                        item.isVirtualSchedule && rec.date <= todayIso -> Quadruple(
                            "미확정 자동 스케줄",
                            "실제 근무 여부를 확인하고 기록으로 확정하세요.",
                            "근무 확정",
                            onConfirmVirtual
                        )
                        isOverdue -> Quadruple(
                            "정산일이 지난 미수금",
                            "입금이 완료되었다면 원탭으로 상태를 정리하세요.",
                            "입금 완료",
                            onTogglePaid
                        )
                        else -> Quadruple(
                            "법정 휴게시간 확인 필요",
                            "4시간 이상 근무 시 무급 휴게(30분 이상) 설정을 권장합니다.",
                            "수정하기",
                            onEdit
                        )
                    }
                    AlbaSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        containerColor = semantic.warningSoft,
                        contentPadding = PaddingValues(AlbaIris.spacing.md)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisIcon(AlbaIcons.AlertTriangle, null, tint = semantic.onWarningSoft, size = 20.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                IrisText(bannerTitle, style = IrisTheme.typography.headline, color = semantic.onWarningSoft)
                                IrisText(bannerSub, style = IrisTheme.typography.caption, color = semantic.onWarningSoft)
                            }
                            AlbaStatusPill(
                                text = actionLabel,
                                backgroundColor = semantic.warningButton,
                                contentColor = colors.onAccent,
                                onClick = onAction
                            )
                        }
                    }
                }
            }

            // 4. 2-Column Scan Timeline
            item(key = "wd_timeline") {
                val railColor = colors.content.copy(alpha = if (isDark) 0.24f else 0.16f)
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column {
                        IrisText(
                            text = "급여 정산 타임라인",
                            style = IrisTheme.typography.sectionHeader,
                            color = colors.contentSecondary,
                            modifier = Modifier.padding(bottom = AlbaIris.spacing.sm)
                        )
                        timeline.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.Top
                            ) {
                                IrisText(
                                    text = entry.leftLabel,
                                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                    color = colors.contentSecondary,
                                    modifier = Modifier
                                        .width(52.dp)
                                        .padding(top = 2.dp)
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(24.dp)
                                        .fillMaxHeight()
                                ) {
                                    if (idx > 0) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(4.dp)
                                                .background(railColor)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(AlbaIris.shapes.pill)
                                            .background(entry.dotColor)
                                    )
                                    if (idx < timeline.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .weight(1f)
                                                .background(railColor)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = if (idx < timeline.lastIndex) 14.dp else 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IrisText(entry.title, style = IrisTheme.typography.headline, color = colors.content)
                                        IrisText(entry.subtitle, style = IrisTheme.typography.caption.tnum(), color = colors.contentTertiary)
                                    }
                                    if (entry.amountText != null) {
                                        IrisText(
                                            text = entry.amountText,
                                            style = IrisTheme.typography.headline.tnum(),
                                            color = if (entry.amountText.startsWith("-")) semantic.danger else colors.content,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Full Memo Card (never truncated)
            if (rec.memo.isNotBlank()) {
                item(key = "wd_memo") {
                    AlbaSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        contentPadding = PaddingValues(AlbaIris.spacing.md)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                            IrisText(
                                text = stringResource(R.string.work_detail_memo_title),
                                style = IrisTheme.typography.sectionHeader,
                                color = colors.contentSecondary
                            )
                            IrisText(
                                text = rec.memo,
                                style = IrisTheme.typography.body,
                                color = colors.content
                            )
                        }
                    }
                }
            }
    }

    if (embedded) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                flingBehavior = rememberIrisFlingBehavior(),
                contentPadding = PaddingValues(
                    top = embeddedContentPadding.calculateTopPadding() + 8.dp,
                    bottom = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                detailBody()
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = AlbaIris.spacing.md,
                        end = AlbaIris.spacing.md,
                        top = 4.dp,
                        bottom = embeddedContentPadding.calculateBottomPadding() + 12.dp
                    )
            ) {
                actionBar()
            }
        }
    } else {
        IrisLargeTitleScaffold(
            title = "근무 상세",
            subtitle = rec.date,
            scrollOffset = listState.titleScrollOffset(),
            navigationIcon = { IrisBackButton(onBack) },
            dockedBottomBar = true,
            actions = {
                IrisIconButton(
                    icon = AlbaIcons.Edit,
                    onClick = onEdit,
                    contentDescription = "수정"
                )
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.35f to colors.background.copy(alpha = 0.88f),
                                1f to colors.background
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = AlbaIris.spacing.md)
                        .padding(top = 18.dp, bottom = AlbaIris.spacing.md)
                ) {
                    actionBar()
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                flingBehavior = rememberIrisFlingBehavior(),
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "wd_large_title") { LargeTitle() }
                detailBody()
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
