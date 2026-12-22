package com.albatora.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraAvatarBadge
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.time.LocalDate

private data class TimelineEntry(
    val leftLabel: String,
    val title: String,
    val subtitle: String,
    val amountText: String?,
    val dotColor: Color
)

@Composable
fun WorkDetailScreen(
    item: ResolvedRecordItem,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onTogglePaid: () -> Unit,
    onConfirmVirtual: () -> Unit,
    onShowQrDialog: (title: String, payload: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    val context = LocalContext.current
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
        expectedPayday != null &&
        !today.isBefore(expectedPayday)

    val stages = listOf("예정", "근무", "확정", "정산 대기", "입금 완료")
    val activeStageIndex = when {
        item.isVirtualSchedule && rec.date > todayIso -> 0
        item.isVirtualSchedule -> 1
        rec.paymentStatus == PaymentStatus.UNPAID && isOverdue -> 3
        rec.paymentStatus == PaymentStatus.UNPAID -> 2
        else -> 4
    }
    var inspectedStage by remember { mutableIntStateOf(activeStageIndex) }
    var showStageTooltip by remember { mutableStateOf(false) }

    val stageDescriptions = listOf(
        "근무 예정: ${rec.date} ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
        "근무 시간: 총 ${PayrollCalculator.formatDurationKorean(br.rawDurationMinutes)} 중 인정 ${PayrollCalculator.formatDurationKorean(br.paidWorkMinutes)}",
        if (item.isVirtualSchedule) "자동 스케줄 상태로 아직 확정되지 않았습니다." else "근무 기록 확정 완료 · ${rec.status.label}",
        expectedPayday?.let { "예상 지급일: ${PayrollCalculator.formatDate(it)} (공휴일 보정 반영)" } ?: "단기/직접 등록 건으로 입금 확인이 필요합니다.",
        if (rec.paymentStatus == PaymentStatus.PAID) "입금 완료${rec.paidAtDate?.let { " ($it)" }.orEmpty()}" else "입금 완료 처리 전입니다."
    )

    val missingLegalBreak = br.rawDurationMinutes >= 240 && rec.breakMinutes == 0 && rec.status != ShiftStatus.ABSENT

    val timeline = remember(item, expectedPayday) {
        buildList {
            add(
                TimelineEntry(
                    leftLabel = PayrollCalculator.formatMinutes(rec.startMinute),
                    title = "출근 및 기본 급여 산정",
                    subtitle = "${rec.payType.label} ${PayrollCalculator.formatWon(rec.unitAmount)} 기준",
                    amountText = PayrollCalculator.formatWon(br.basePay),
                    dotColor = colors.brand
                )
            )
            if (rec.breakMinutes > 0) {
                add(
                    TimelineEntry(
                        leftLabel = "휴게",
                        title = "${rec.breakPayType.label} ${rec.breakMinutes}분",
                        subtitle = if (rec.breakPayType.name == "UNPAID") "급여 산정 시간에서 차감" else "유급 휴게로 포함",
                        amountText = null,
                        dotColor = colors.textTertiary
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
                        dotColor = colors.info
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
                        dotColor = colors.success
                    )
                )
            }
            add(
                TimelineEntry(
                    leftLabel = PayrollCalculator.formatMinutes(rec.endMinute),
                    title = "퇴근 및 세전 합계",
                    subtitle = "총 ${PayrollCalculator.formatDurationKorean(br.paidWorkMinutes)} 인정",
                    amountText = PayrollCalculator.formatWon(br.grossPay),
                    dotColor = colors.textPrimary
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
                        dotColor = colors.danger
                    )
                )
            }
            add(
                TimelineEntry(
                    leftLabel = expectedPayday?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: "정산",
                    title = if (rec.paymentStatus == PaymentStatus.PAID) "입금 완료" else "입금 대기",
                    subtitle = "최종 실수령 예정액",
                    amountText = PayrollCalculator.formatWon(br.netPay),
                    dotColor = if (rec.paymentStatus == PaymentStatus.PAID) colors.success else colors.warning
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "근무 상세",
            collapseFraction = 1f,
            navigationIcon = {
                ToraIconButton(ToraIcons.Back, "뒤로", onBack, size = 44.dp)
            },
            actions = {
                ToraIconButton(ToraIcons.Edit, "수정", onEdit, size = 44.dp)
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .elasticOverscroll(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Boarding-Pass Hero Card
            item {
                ToraCard(cornerRadius = 20.dp, contentPadding = PaddingValues(0.dp)) {
                    // Top accent band
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(rec.colorHex).copy(alpha = 0.08f))
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ToraAvatarBadge(rec.emoji, Color(rec.colorHex), size = 46.dp, cornerRadius = 14.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                BasicText(
                                    text = rec.title,
                                    style = ToraTheme.typography.title2.copy(color = colors.textPrimary)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    BasicText(
                                        text = "${rec.date} · ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
                                        style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable {
                                                clipboard.setText(AnnotatedString(ExportManager.buildWorkSharePayload(item)))
                                                onNotify("근무 명세를 복사했습니다")
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        ToraDuotoneIcon(ToraIcons.Copy, colors.textTertiary, size = 14.dp)
                                    }
                                }
                            }
                            ToraBadge(
                                text = if (item.isVirtualSchedule) "예정" else rec.paymentStatus.label,
                                backgroundColor = when {
                                    item.isVirtualSchedule -> colors.infoSoft
                                    rec.paymentStatus == PaymentStatus.PAID -> colors.successSoft
                                    else -> colors.warningSoft
                                },
                                contentColor = when {
                                    item.isVirtualSchedule -> colors.onInfoSoft
                                    rec.paymentStatus == PaymentStatus.PAID -> colors.onSuccessSoft
                                    else -> colors.onWarningSoft
                                }
                            )
                        }
                    }

                    // Perforation divider with ticket notches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(colors.canvas)
                        )
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .padding(horizontal = 4.dp)
                        ) {
                            drawLine(
                                color = colors.border,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 2f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(colors.canvas)
                        )
                    }

                    // Net pay & unit rate summary
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BasicText(
                            text = "실수령액",
                            style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                        )
                        OdometerText(
                            text = PayrollCalculator.formatWon(br.netPay),
                            style = ToraTheme.typography.display,
                            color = colors.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToraBadge(
                                text = "${rec.payType.label} ${PayrollCalculator.formatWon(rec.unitAmount)}",
                                backgroundColor = colors.surfaceSecondary,
                                contentColor = colors.textSecondary
                            )
                            ToraBadge(
                                text = PayrollCalculator.formatDurationKorean(br.paidWorkMinutes),
                                backgroundColor = colors.surfaceSecondary,
                                contentColor = colors.textSecondary
                            )
                            if (rec.tags.isNotEmpty()) {
                                ToraBadge(
                                    text = "#${rec.tags.first()}",
                                    backgroundColor = colors.brandSoft,
                                    contentColor = colors.onBrandSoft
                                )
                            }
                        }
                    }
                }
            }

            // 2. Interactive 5-stage progress track with tooltip card
            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BasicText(
                            text = "진행 단계 (노드를 탭해 상세 보기)",
                            style = ToraTheme.typography.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            stages.forEachIndexed { idx, label ->
                                val reached = idx <= activeStageIndex
                                val selected = idx == inspectedStage && showStageTooltip
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (inspectedStage == idx && showStageTooltip) {
                                                showStageTooltip = false
                                            } else {
                                                inspectedStage = idx
                                                showStageTooltip = true
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 20.dp else 16.dp)
                                            .clip(CircleShape)
                                            .background(if (reached) colors.brand else colors.surfaceSecondary)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) colors.onBrandSoft else if (reached) colors.brand else colors.border,
                                                shape = CircleShape
                                            )
                                    )
                                    BasicText(
                                        text = label,
                                        style = ToraTheme.typography.label.copy(
                                            color = if (reached) colors.textPrimary else colors.textTertiary,
                                            fontWeight = if (idx == activeStageIndex) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = showStageTooltip,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.brandSoft)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                BasicText(
                                    text = "[${stages[inspectedStage]}] ${stageDescriptions[inspectedStage]}",
                                    style = ToraTheme.typography.bodySmall.copy(color = colors.onBrandSoft).tnum()
                                )
                            }
                        }
                    }
                }
            }

            // 3. Anomaly / Warning One-Tap Resolution Banner
            if (isOverdue || (item.isVirtualSchedule && rec.date <= todayIso) || missingLegalBreak) {
                item {
                    val (bannerTitle, bannerSub, actionLabel, onAction) = when {
                        item.isVirtualSchedule && rec.date <= todayIso -> Quadruple(
                            "미확정 자동 스케줄",
                            "실제 근무 여부를 확인하고 기록으로 확정하세요.",
                            "정상 확정",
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
                    ToraCard(
                        backgroundColor = colors.warningSoft,
                        borderColor = colors.warning.copy(alpha = 0.30f),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToraDuotoneIcon(ToraIcons.AlertTriangle, colors.onWarningSoft, size = 20.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BasicText(bannerTitle, style = ToraTheme.typography.headline.copy(color = colors.onWarningSoft))
                                BasicText(bannerSub, style = ToraTheme.typography.caption.copy(color = colors.onWarningSoft.copy(alpha = 0.85f)))
                            }
                            ToraButton(
                                text = actionLabel,
                                height = 34.dp,
                                onClick = onAction
                            )
                        }
                    }
                }
            }

            // 4. 2-Column Scan Timeline
            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BasicText(
                            text = "정산 스캔 타임라인",
                            style = ToraTheme.typography.caption.copy(color = colors.textSecondary, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        timeline.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                // Left time column
                                BasicText(
                                    text = entry.leftLabel,
                                    style = ToraTheme.typography.caption.copy(
                                        color = colors.textSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    ).tnum(),
                                    modifier = Modifier.width(52.dp).padding(top = 2.dp)
                                )
                                // Vertical rail & dot
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(24.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 5.dp)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(entry.dotColor)
                                    )
                                    if (idx < timeline.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(42.dp)
                                                .background(colors.divider)
                                        )
                                    }
                                }
                                // Right description & amount
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(bottom = if (idx < timeline.lastIndex) 14.dp else 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        BasicText(
                                            text = entry.title,
                                            style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary)
                                        )
                                        BasicText(
                                            text = entry.subtitle,
                                            style = ToraTheme.typography.caption.copy(color = colors.textTertiary).tnum()
                                        )
                                    }
                                    if (entry.amountText != null) {
                                        BasicText(
                                            text = entry.amountText,
                                            style = ToraTheme.typography.bodyMedium.copy(
                                                color = if (entry.amountText.startsWith("-")) colors.danger else colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            ).tnum(),
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom share action strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .navigationBarsPadding()
        ) {
            ToraDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToraButton(
                    text = "PNG",
                    leadingIcon = ToraIcons.Share,
                    style = ToraButtonStyle.SECONDARY,
                    modifier = Modifier.weight(0.9f),
                    onClick = {
                        ExportManager.renderWorkDetailCardPngUri(context, item)
                            .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "근무 카드 공유") }
                            .onFailure { onNotify("이미지 카드 생성 실패") }
                    }
                )
                ToraButton(
                    text = "QR",
                    leadingIcon = ToraIcons.QrCode,
                    style = ToraButtonStyle.SECONDARY,
                    modifier = Modifier.weight(0.9f),
                    onClick = {
                        onShowQrDialog(rec.title, ExportManager.buildWorkSharePayload(item))
                    }
                )
                ToraButton(
                    text = if (item.isVirtualSchedule) "근무 확정" else if (rec.paymentStatus == PaymentStatus.UNPAID) "입금 완료" else "대기 전환",
                    style = ToraButtonStyle.PRIMARY,
                    modifier = Modifier.weight(1.2f),
                    onClick = {
                        if (item.isVirtualSchedule) onConfirmVirtual() else onTogglePaid()
                    }
                )
            }
        }
    }
}

@Composable
fun ToraQrShareDialog(
    show: Boolean,
    title: String,
    payload: String,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    if (!show) return
    val colors = ToraTheme.colors
    val context = LocalContext.current
    val qrBitmap = remember(payload) {
        runCatching { ExportManager.generateQrBitmap(payload, 560) }.getOrNull()
    }
    ToraDialog(
        show = true,
        title = "$title · QR 명세",
        summary = "스캔하여 근무 및 정산 요약 정보를 확인할 수 있습니다.",
        onDismiss = onDismiss
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, colors.border, RoundedCornerShape(16.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            if (qrBitmap != null) {
                Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "QR 코드",
                    modifier = Modifier.size(210.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToraButton("닫기", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
            ToraButton(
                text = "QR 이미지 공유",
                leadingIcon = ToraIcons.Share,
                modifier = Modifier.weight(1.2f),
                onClick = {
                    ExportManager.renderQrPngUri(context, title, payload)
                        .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "QR 명세 카드 공유") }
                        .onFailure { onNotify("QR 이미지 생성 실패") }
                }
            )
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
