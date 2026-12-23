package com.albatora.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.JobKind
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraAvatarBadge
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraEmptyState
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSectionHeader
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/**
 * Restored v2.1.1 Records & Settlement tab in pure ToraDS 2.0:
 * - Segmented mode: "정산 기간 명세서" vs "미수금 모아보기 (N)"
 * - Entry banner to AnalyticsScreen
 * - Settlement period navigator + workplace filter chips
 * - Full itemized Statement Card with Copy / PNG / PDF / CSV export
 * - Search + kind/status filters
 * - Record cards with tap-to-detail, long-press multi-select, 1-tap virtual confirmation, payment toggle
 */
@Composable
fun RecordsScreen(
    state: AlbaToraDataState,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 16.dp,
    externalUnpaidFilterNonce: Int = 0,
    selectionMode: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    onEnterSelectionMode: (String) -> Unit = {},
    onToggleSelect: (String) -> Unit = {},
    onOpenAnalytics: () -> Unit,
    onOpenDetail: (ResolvedRecordItem) -> Unit,
    onConfirmVirtual: (WorkRecord) -> Unit,
    onTogglePaymentStatus: (String) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = ToraTheme.colors

    var modeTab by remember { mutableIntStateOf(0) } // 0 = 정산 기간 명세서, 1 = 미수금 모아보기
    var anchorMonth by remember { mutableStateOf(YearMonth.now()) }
    var filterJobId by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var kindFilter by remember { mutableIntStateOf(0) } // 0=전체, 1=정규, 2=단기, 3=미수금, 4=예정

    LaunchedEffect(externalUnpaidFilterNonce) {
        if (externalUnpaidFilterNonce > 0) {
            modeTab = 1
        }
    }

    val globalUnpaidPair = remember(state) { PayrollCalculator.calculateGlobalUnpaidSummary(state) }

    val periodPair = remember(state, filterJobId, anchorMonth) {
        val job = filterJobId?.let { id -> state.jobs.find { it.id == id } }
        if (job != null) {
            PayrollCalculator.getSettlementPeriod(job, anchorMonth)
        } else {
            anchorMonth.atDay(1) to anchorMonth.atEndOfMonth()
        }
    }

    val summary = remember(state, modeTab, periodPair, filterJobId) {
        if (modeTab == 0) {
            PayrollCalculator.calculateSettlementSummary(
                state = state,
                fromDate = periodPair.first,
                toDate = periodPair.second,
                filterJobId = filterJobId,
                onlyUnpaid = false
            )
        } else {
            PayrollCalculator.calculateSettlementSummary(
                state = state,
                fromDate = LocalDate.of(2020, 1, 1),
                toDate = LocalDate.now().plusYears(1),
                filterJobId = filterJobId,
                onlyUnpaid = true
            )
        }
    }

    val filteredItems = remember(summary.items, searchQuery, kindFilter) {
        val q = searchQuery.trim().lowercase()
        summary.items.filter { item ->
            val matchesQuery = q.isEmpty() ||
                item.record.title.lowercase().contains(q) ||
                item.record.memo.lowercase().contains(q) ||
                item.record.tags.any { it.lowercase().contains(q) } ||
                item.record.date.contains(q)
            val matchesKind = when (kindFilter) {
                1 -> item.record.kind == JobKind.REGULAR
                2 -> item.record.kind == JobKind.SHORT_TERM
                3 -> !item.isVirtualSchedule && item.record.paymentStatus == PaymentStatus.UNPAID
                4 -> item.isVirtualSchedule
                else -> true
            }
            matchesQuery && matchesKind
        }.sortedByDescending { it.record.date }
    }

    val exportTitle = remember(modeTab, filterJobId, state.jobs, anchorMonth) {
        val jobName = filterJobId?.let { id -> state.jobs.find { it.id == id }?.name } ?: "전체 근무지"
        if (modeTab == 0) "$jobName (${anchorMonth.year}년 ${anchorMonth.monthValue}월)" else "$jobName (미수금 전체)"
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .elasticOverscroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mode Switcher
        item(key = "records_mode_tabs") {
            ToraSegmentedControl(
                options = listOf("정산 기간 명세서", "미수금 (${globalUnpaidPair.second.size})"),
                selectedIndex = modeTab,
                onSelect = { modeTab = it }
            )
        }

        // Analytics Entry Card
        item(key = "records_analytics_entry") {
            ToraCard(onClick = onOpenAnalytics, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ToraAvatarBadge(iconKey = "wallet", accentColor = colors.brand, size = 36.dp)
                        Column {
                            BasicText(
                                text = "수입 · 근무 통계 보기",
                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                            )
                            BasicText(
                                text = "월별 추이 · 근무지 비중 · 목표 달성률",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
                            )
                        }
                    }
                    ToraDuotoneIcon(ToraIcons.ChevronRight, colors.textTertiary, size = 18.dp)
                }
            }
        }

        // Period Navigator & Workplace Filter Chips
        if (modeTab == 0) {
            item(key = "records_period_nav") {
                ToraCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToraIconButton(ToraIcons.ChevronLeft, "이전 달", { anchorMonth = anchorMonth.minusMonths(1) }, size = 36.dp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(
                                text = "${anchorMonth.year}년 ${anchorMonth.monthValue}월",
                                style = ToraTheme.typography.title3.copy(color = colors.textPrimary).tnum()
                            )
                            BasicText(
                                text = "${periodPair.first} ~ ${periodPair.second}",
                                style = ToraTheme.typography.label.copy(color = colors.textTertiary).tnum()
                            )
                        }
                        ToraIconButton(ToraIcons.ChevronRight, "다음 달", { anchorMonth = anchorMonth.plusMonths(1) }, size = 36.dp)
                    }
                }
            }
        }

        if (state.jobs.isNotEmpty()) {
            item(key = "records_job_chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        ToraChip("전체", selected = filterJobId == null, onClick = { filterJobId = null })
                    }
                    items(state.jobs, key = { it.id }) { job ->
                        ToraChip(
                            label = job.name,
                            selected = filterJobId == job.id,
                            onClick = { filterJobId = if (filterJobId == job.id) null else job.id }
                        )
                    }
                }
            }
        }

        // Statement Summary Card
        item(key = "records_statement") {
            ToraCard(contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicText(
                            text = if (modeTab == 0) "예상 실수령액" else "총 미수금 합계",
                            style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
                        )
                        BasicText(
                            text = "${summary.shiftCount}건 · ${PayrollCalculator.formatDurationKorean(summary.totalWorkMinutes)}",
                            style = ToraTheme.typography.caption.copy(color = colors.textTertiary).tnum()
                        )
                    }
                    OdometerText(
                        text = PayrollCalculator.formatWon(if (modeTab == 0) summary.totalNetPay else summary.unpaidAmount),
                        style = ToraTheme.typography.display,
                        color = if (modeTab == 1 && summary.unpaidAmount > 0L) colors.warning else colors.brand
                    )
                    ToraDivider()
                    StatementRow("기본 급여", PayrollCalculator.formatWon(summary.totalBasePay))
                    if (summary.totalWeeklyHolidayPay > 0L) {
                        StatementRow("주휴수당", "+${PayrollCalculator.formatWon(summary.totalWeeklyHolidayPay)}", colors.success)
                    }
                    if (summary.totalAllowancePay > 0L) {
                        StatementRow("가산 수당", "+${PayrollCalculator.formatWon(summary.totalAllowancePay)}", colors.success)
                    }
                    if (summary.totalSiteBonus > 0L) {
                        StatementRow("현장 보너스/지원금", "+${PayrollCalculator.formatWon(summary.totalSiteBonus)}", colors.success)
                    }
                    val totalDeductions = summary.totalTaxAmount + summary.totalAgencyFee
                    if (totalDeductions > 0L) {
                        StatementRow("세금 · 수수료", "-${PayrollCalculator.formatWon(totalDeductions)}", colors.danger)
                    }
                    if (summary.totalExpenses > 0L) {
                        StatementRow("교통 · 식비", "-${PayrollCalculator.formatWon(summary.totalExpenses)}", colors.textSecondary)
                    }
                    ToraDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ToraBadge(
                            text = "명세 복사",
                            backgroundColor = colors.brandSoft,
                            contentColor = colors.onBrandSoft,
                            onClick = {
                                val text = PayrollCalculator.buildPayslipText(exportTitle, summary)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("급여 명세서", text))
                                onNotify("급여 명세서를 복사했습니다")
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToraBadge(
                            text = "PNG",
                            backgroundColor = colors.surfaceSecondary,
                            contentColor = colors.textPrimary,
                            onClick = {
                                ExportManager.renderPayslipPngUri(context, exportTitle, summary)
                                    .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "급여 명세서 이미지 공유") }
                                    .onFailure { onNotify("PNG 생성 실패") }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToraBadge(
                            text = "PDF",
                            backgroundColor = colors.surfaceSecondary,
                            contentColor = colors.textPrimary,
                            onClick = {
                                ExportManager.renderPayslipPdfUri(context, exportTitle, summary)
                                    .onSuccess { uri -> ExportManager.shareUri(context, uri, "application/pdf", "급여 명세서 PDF 공유") }
                                    .onFailure { onNotify("PDF 생성 실패") }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ToraBadge(
                            text = "CSV",
                            backgroundColor = colors.surfaceSecondary,
                            contentColor = colors.textPrimary,
                            onClick = {
                                runCatching {
                                    val csv = ExportManager.buildCsvContent(filteredItems, includeBom = true)
                                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                    val file = File(dir, "albatora_${System.currentTimeMillis()}.csv")
                                    file.writeText(csv, Charsets.UTF_8)
                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                }.onSuccess { uri ->
                                    ExportManager.shareUri(context, uri, "text/csv", "CSV 내보내기")
                                }.onFailure { onNotify("CSV 생성 실패") }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Search & Filter Row
        item(key = "records_search_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToraTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "근무지, #태그, 메모, 날짜 검색",
                    leadingIcon = ToraIcons.Search
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val filterLabels = listOf("전체", "정규", "단기", "미수금", "예정")
                    items(filterLabels.size) { idx ->
                        ToraChip(
                            label = filterLabels[idx],
                            selected = kindFilter == idx,
                            onClick = { kindFilter = idx }
                        )
                    }
                }
            }
        }

        item(key = "records_list_header") {
            ToraSectionHeader(
                title = "근무 내역 (${filteredItems.size}건)",
                trailing = {
                    if (!selectionMode && filteredItems.isNotEmpty()) {
                        BasicText(
                            text = "길게 눌러 다중 선택",
                            style = ToraTheme.typography.label.copy(color = colors.textTertiary)
                        )
                    }
                }
            )
        }

        if (filteredItems.isEmpty()) {
            item(key = "records_empty") {
                ToraEmptyState(
                    icon = ToraIcons.Wallet,
                    title = "표시할 근무 기록이 없습니다",
                    subtitle = if (modeTab == 1) "모든 미수금이 정산되었습니다." else "기간이나 검색 필터를 조정해 보세요."
                )
            }
        } else {
            items(
                items = filteredItems,
                key = { it.record.id }
            ) { item ->
                val isSelected = item.record.id in selectedIds
                RecordDetailCard(
                    item = item,
                    selectionMode = selectionMode,
                    isSelected = isSelected,
                    onClick = {
                        if (selectionMode && !item.isVirtualSchedule) {
                            onToggleSelect(item.record.id)
                        } else {
                            onOpenDetail(item)
                        }
                    },
                    onLongClick = {
                        if (!item.isVirtualSchedule) {
                            onEnterSelectionMode(item.record.id)
                        }
                    },
                    onConfirmVirtual = { onConfirmVirtual(item.record) },
                    onTogglePaid = {
                        onTogglePaymentStatus(item.record.id)
                        onNotify("입금 상태를 변경했습니다")
                    }
                )
            }
        }
    }
}

@Composable
private fun StatementRow(label: String, value: String, valueColor: Color = ToraTheme.colors.textPrimary) {
    val colors = ToraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(label, style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary))
        BasicText(value, style = ToraTheme.typography.bodyMedium.copy(color = valueColor, fontWeight = FontWeight.SemiBold).tnum())
    }
}

@Composable
private fun RecordDetailCard(
    item: ResolvedRecordItem,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onConfirmVirtual: () -> Unit,
    onTogglePaid: () -> Unit
) {
    val colors = ToraTheme.colors
    val rec = item.record
    val accent = Color(rec.colorHex)
    val isPaid = rec.paymentStatus == PaymentStatus.PAID

    ToraCard(
        backgroundColor = if (isSelected) colors.brandSoft else colors.surface,
        borderColor = if (isSelected) colors.brand else colors.border,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode && !item.isVirtualSchedule) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) colors.brand else colors.surfaceSecondary)
                        .border(1.5.dp, if (isSelected) colors.brand else colors.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        ToraDuotoneIcon(ToraIcons.CheckCircle, Color.White, size = 14.dp)
                    }
                }
            } else {
                ToraAvatarBadge(iconKey = rec.emoji, accentColor = accent, size = 40.dp)
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        text = rec.title,
                        style = ToraTheme.typography.headline.copy(color = colors.textPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (rec.isPinned) {
                        ToraDuotoneIcon(ToraIcons.Pin, colors.brand, size = 14.dp)
                    }
                }
                BasicText(
                    text = "${rec.date} · ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BasicText(
                    text = PayrollCalculator.formatWon(item.breakdown.netPay),
                    style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum()
                )
                if (item.isVirtualSchedule) {
                    ToraBadge("확정", colors.brandSoft, colors.onBrandSoft, onClick = onConfirmVirtual)
                } else {
                    ToraBadge(
                        text = if (isPaid) "입금 완료" else "미수금",
                        backgroundColor = if (isPaid) colors.successSoft else colors.warningSoft,
                        contentColor = if (isPaid) colors.onSuccessSoft else colors.onWarningSoft,
                        onClick = onTogglePaid
                    )
                }
            }
        }
    }
}
