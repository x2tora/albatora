package com.albatora.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.LiveDashboardSnapshot
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraAnchoredMenu
import com.albatora.app.ui.ds.ToraAvatarBadge
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraEmptyState
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraMenuItem
import com.albatora.app.ui.ds.ToraPullToRefresh
import com.albatora.app.ui.ds.ToraSkeletonShimmer
import com.albatora.app.ui.ds.ToraSwipeableRow
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

private enum class HomeSortMode(val label: String) {
    LATEST("최신순"),
    AMOUNT_DESC("금액 높은순"),
    TITLE_ASC("근무지순")
}

private enum class InboxGroup(val label: String) {
    UNPAID("입금 대기"),
    SCHEDULED("예정 근무"),
    PAID("입금 완료")
}

@Composable
fun HomeScreen(
    state: AlbaToraDataState,
    liveDashboard: LiveDashboardSnapshot,
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    externalSearchVisible: Boolean,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    onEnterSelectionMode: (String) -> Unit,
    onToggleSelect: (String) -> Unit,
    onOpenDetail: (ResolvedRecordItem) -> Unit,
    onTogglePaymentStatus: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onConfirmVirtual: (WorkRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onToggleBreak: (String) -> Unit,
    onClockOut: (String) -> Unit,
    onStartQuickShift: (title: String, iconKey: String, kind: JobKind, payType: PayType, unitAmount: Long, jobId: String?, colorHex: Long) -> Unit,
    onOpenQuickRegister: () -> Unit,
    onRefresh: suspend () -> Unit,
    onShowQrDialog: (title: String, payload: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val today = remember { LocalDate.now() }
    val todayIso = remember(today) { PayrollCalculator.formatDate(today) }
    val currentMonth = remember(today) { YearMonth.from(today) }
    val monthSummary = remember(state, currentMonth) {
        PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = currentMonth.atDay(1),
            toDate = currentMonth.atEndOfMonth()
        )
    }
    val globalUnpaid = remember(state.records, state.jobs) {
        PayrollCalculator.calculateGlobalUnpaidSummary(state, today)
    }
    val scheduledPending = remember(state.records, state.jobs) {
        PayrollCalculator.calculateScheduledPendingUnpaidSummary(state, today)
    }
    val weekMinutes = remember(state, today) {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        PayrollCalculator.calculateSettlementSummary(state, monday, sunday).totalWorkMinutes
    }

    val allTags = remember(state.records) {
        state.records.flatMap { it.tags }.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }

    var sortMode by remember { mutableStateOf(HomeSortMode.LATEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var sortAnchorBounds by remember { mutableStateOf<IntRect?>(null) }

    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyUnpaid by remember { mutableStateOf(false) }
    var onlyPinned by remember { mutableStateOf(false) }
    var selectedTag by remember { mutableStateOf<String?>(null) }
    var groupByStatus by remember { mutableStateOf(false) }
    var expandedGroups by remember { mutableStateOf(setOf(InboxGroup.UNPAID, InboxGroup.SCHEDULED, InboxGroup.PAID)) }

    var isSkeletonLoading by remember { mutableStateOf(false) }

    LaunchedEffect(externalSearchVisible) {
        if (externalSearchVisible) searchVisible = true
    }

    // Build inbox items from current & previous month
    val rawInboxItems = remember(state, currentMonth) {
        val prevSummary = PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = currentMonth.minusMonths(1).atDay(1),
            toDate = currentMonth.minusMonths(1).atEndOfMonth()
        )
        (monthSummary.items + prevSummary.items).distinctBy { it.record.id }
    }

    val filteredItems = remember(rawInboxItems, searchQuery, onlyUnpaid, onlyPinned, selectedTag, sortMode) {
        val q = searchQuery.trim()
        val filtered = rawInboxItems.filter { item ->
            val rec = item.record
            val matchUnpaid = !onlyUnpaid || (!item.isVirtualSchedule && rec.paymentStatus == PaymentStatus.UNPAID)
            val matchPinned = !onlyPinned || rec.isPinned
            val matchTag = selectedTag == null || rec.tags.any { it.equals(selectedTag, ignoreCase = true) }
            val matchQuery = q.isEmpty() ||
                rec.title.contains(q, ignoreCase = true) ||
                rec.memo.contains(q, ignoreCase = true) ||
                rec.date.contains(q, ignoreCase = true) ||
                rec.tags.any { it.contains(q, ignoreCase = true) }
            matchUnpaid && matchPinned && matchTag && matchQuery
        }
        when (sortMode) {
            HomeSortMode.LATEST -> filtered.sortedWith(
                compareByDescending<ResolvedRecordItem> { it.record.isPinned }
                    .thenByDescending { it.record.date }
                    .thenByDescending { it.record.createdAtMillis }
            )
            HomeSortMode.AMOUNT_DESC -> filtered.sortedWith(
                compareByDescending<ResolvedRecordItem> { it.record.isPinned }
                    .thenByDescending { it.breakdown.netPay }
            )
            HomeSortMode.TITLE_ASC -> filtered.sortedWith(
                compareByDescending<ResolvedRecordItem> { it.record.isPinned }
                    .thenBy { it.record.title }
                    .thenByDescending { it.record.date }
            )
        }
    }

    val todayScheduledJob = remember(state.jobs, today) {
        val dow = today.dayOfWeek.value
        state.jobs.firstOrNull { job ->
            !job.isArchived && job.schedules.any { it.dayOfWeek == dow }
        }
    }

    val livePlusMonthNet = monthSummary.totalNetPay + liveDashboard.totalEarnedWon.toLong()
    val totalUnpaidCount = globalUnpaid.second.size + scheduledPending.second.size
    val totalUnpaidWon = globalUnpaid.first + scheduledPending.first

    ToraPullToRefresh(
        onRefresh = {
            isSkeletonLoading = true
            onRefresh()
            delay(180L)
            isSkeletonLoading = false
        },
        topPadding = topPadding
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .elasticOverscroll(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding + 8.dp,
                bottom = bottomPadding + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 3-cell Status KPI Strip
            item(key = "kpi_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KpiCellCard(
                        label = "${currentMonth.monthValue}월 실수령",
                        valueText = PayrollCalculator.formatWon(livePlusMonthNet),
                        subText = "${monthSummary.shiftCount}건 근무",
                        accentColor = colors.brand,
                        useOdometer = true,
                        modifier = Modifier.weight(1.15f),
                        onClick = {
                            onlyUnpaid = false
                            onlyPinned = false
                            selectedTag = null
                        }
                    )
                    KpiCellCard(
                        label = "이번 주 주휴",
                        valueText = String.format(Locale.US, "%.1fh", weekMinutes / 60.0),
                        subText = if (weekMinutes >= 900) "15h 달성" else "15h까지 ${((900 - weekMinutes) / 60.0).let { String.format(Locale.US, "%.1fh", it) }}",
                        accentColor = if (weekMinutes >= 900) colors.success else colors.textSecondary,
                        modifier = Modifier.weight(0.95f)
                    )
                    KpiCellCard(
                        label = "미수금 대기",
                        valueText = "${totalUnpaidCount}건",
                        subText = PayrollCalculator.formatWon(totalUnpaidWon),
                        accentColor = if (globalUnpaid.first > 0L) colors.warning else colors.textSecondary,
                        highlighted = onlyUnpaid,
                        modifier = Modifier.weight(0.95f),
                        onClick = { onlyUnpaid = !onlyUnpaid }
                    )
                }
            }

            // 2. Today / Urgent Briefing Card
            item(key = "briefing_card") {
                if (liveDashboard.activeShifts.isNotEmpty()) {
                    val active = liveDashboard.activeShifts.first()
                    val allPaused = liveDashboard.activeShifts.all { it.isPaused }
                    ToraCard(
                        backgroundColor = if (allPaused) colors.warningSoft else colors.brandSoft,
                        borderColor = (if (allPaused) colors.warning else colors.brand).copy(alpha = 0.25f),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ToraDuotoneIcon(
                                        icon = if (allPaused) ToraIcons.Pause else ToraIcons.Clock,
                                        tint = if (allPaused) colors.onWarningSoft else colors.onBrandSoft,
                                        size = 20.dp
                                    )
                                    BasicText(
                                        text = if (liveDashboard.activeShifts.size > 1) {
                                            "${liveDashboard.activeShifts.size}개 동시 근무 중"
                                        } else if (allPaused) {
                                            "휴게 중 · ${active.title}"
                                        } else {
                                            "근무 진행 중 · ${active.title}"
                                        },
                                        style = ToraTheme.typography.headline.copy(
                                            color = if (allPaused) colors.onWarningSoft else colors.onBrandSoft
                                        )
                                    )
                                }
                                ToraBadge(
                                    text = if (liveDashboard.anyBoostActive) "${liveDashboard.maxBoostMultiplier}배 가산" else String.format(Locale.US, "+%.1f원/초", liveDashboard.totalPerSecondRateWon),
                                    backgroundColor = colors.surface.copy(alpha = 0.85f),
                                    contentColor = if (allPaused) colors.onWarningSoft else colors.onBrandSoft
                                )
                            }
                            OdometerText(
                                text = PayrollCalculator.formatWon(liveDashboard.totalEarnedWon.toLong()),
                                style = ToraTheme.typography.display,
                                color = if (allPaused) colors.onWarningSoft else colors.onBrandSoft
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ToraButton(
                                    text = if (allPaused) "휴게 종료" else "휴게 전환",
                                    leadingIcon = if (allPaused) ToraIcons.Play else ToraIcons.Pause,
                                    style = ToraButtonStyle.SECONDARY,
                                    height = 40.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onToggleBreak(active.runtimeKey) }
                                )
                                ToraButton(
                                    text = "퇴근 기록",
                                    leadingIcon = ToraIcons.Stop,
                                    style = ToraButtonStyle.PRIMARY,
                                    height = 40.dp,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onClockOut(active.runtimeKey) }
                                )
                            }
                        }
                    }
                } else if (globalUnpaid.first > 0L) {
                    ToraCard(
                        backgroundColor = colors.warningSoft,
                        borderColor = colors.warning.copy(alpha = 0.28f),
                        contentPadding = PaddingValues(14.dp),
                        onClick = { onlyUnpaid = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToraDuotoneIcon(ToraIcons.AlertTriangle, colors.onWarningSoft, size = 22.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BasicText(
                                    text = "정산일이 지난 미수금 ${globalUnpaid.second.size}건",
                                    style = ToraTheme.typography.headline.copy(color = colors.onWarningSoft)
                                )
                                BasicText(
                                    text = "${PayrollCalculator.formatWon(globalUnpaid.first)} 입금 여부를 확인하세요",
                                    style = ToraTheme.typography.caption.copy(color = colors.onWarningSoft.copy(alpha = 0.85f)).tnum()
                                )
                            }
                            ToraBadge(
                                text = "확인",
                                backgroundColor = colors.surface.copy(alpha = 0.9f),
                                contentColor = colors.onWarningSoft
                            )
                        }
                    }
                } else if (todayScheduledJob != null) {
                    val slot = todayScheduledJob.schedules.first { it.dayOfWeek == today.dayOfWeek.value }
                    ToraCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToraAvatarBadge(todayScheduledJob.emoji, Color(todayScheduledJob.colorHex), size = 40.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                BasicText(
                                    text = "오늘 예정 · ${todayScheduledJob.name}",
                                    style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                                )
                                BasicText(
                                    text = "${PayrollCalculator.formatMinutes(slot.startMinute)}-${PayrollCalculator.formatMinutes(slot.endMinute)}",
                                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                )
                            }
                            ToraButton(
                                text = "출근",
                                leadingIcon = ToraIcons.Play,
                                height = 36.dp,
                                onClick = {
                                    onStartQuickShift(
                                        todayScheduledJob.name,
                                        todayScheduledJob.emoji,
                                        todayScheduledJob.kind,
                                        todayScheduledJob.payType,
                                        PayrollCalculator.effectiveJobWage(todayScheduledJob, today),
                                        todayScheduledJob.id,
                                        todayScheduledJob.colorHex
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 3. Filter Chip Row (Sort AnchoredMenu, Search toggle, Unpaid, Pinned, #Tags, Group-by-Status)
            item(key = "filter_row") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        item {
                            ToraChip(
                                label = sortMode.label,
                                selected = sortMode != HomeSortMode.LATEST,
                                leadingIcon = ToraIcons.Sort,
                                modifier = Modifier.onGloballyPositioned { coords ->
                                    val r = coords.boundsInWindow()
                                    sortAnchorBounds = IntRect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
                                },
                                onClick = { sortMenuExpanded = true }
                            )
                        }
                        item {
                            ToraChip(
                                label = "검색",
                                selected = searchVisible || searchQuery.isNotEmpty(),
                                leadingIcon = ToraIcons.Search,
                                onClick = {
                                    searchVisible = !searchVisible
                                    if (!searchVisible) searchQuery = ""
                                }
                            )
                        }
                        item {
                            ToraChip(
                                label = "미수금",
                                selected = onlyUnpaid,
                                leadingIcon = ToraIcons.AlertTriangle,
                                selectedBg = colors.warningSoft,
                                selectedFg = colors.onWarningSoft,
                                onClick = { onlyUnpaid = !onlyUnpaid }
                            )
                        }
                        item {
                            ToraChip(
                                label = "고정됨",
                                selected = onlyPinned,
                                leadingIcon = ToraIcons.Pin,
                                onClick = { onlyPinned = !onlyPinned }
                            )
                        }
                        item {
                            ToraChip(
                                label = "상태별 묶기",
                                selected = groupByStatus,
                                leadingIcon = ToraIcons.Layers,
                                onClick = { groupByStatus = !groupByStatus }
                            )
                        }
                        items(allTags) { tag ->
                            ToraChip(
                                label = "#$tag",
                                selected = selectedTag == tag,
                                onClick = { selectedTag = if (selectedTag == tag) null else tag }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = searchVisible,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        ToraTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = "근무지, 날짜, #태그, 메모 검색",
                            leadingIcon = ToraIcons.Search
                        )
                    }
                }
            }

            // 4. Neutral Skeleton Shimmer while refreshing
            if (isSkeletonLoading) {
                items(3, key = { "skel_$it" }) {
                    ToraCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ToraSkeletonShimmer(Modifier.size(42.dp), cornerRadius = 12.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ToraSkeletonShimmer(Modifier.fillMaxWidth(0.55f).height(14.dp))
                                ToraSkeletonShimmer(Modifier.fillMaxWidth(0.8f).height(12.dp))
                            }
                            ToraSkeletonShimmer(Modifier.width(64.dp).height(18.dp))
                        }
                    }
                }
            } else if (filteredItems.isEmpty()) {
                item(key = "empty_inbox") {
                    ToraEmptyState(
                        icon = ToraIcons.Wallet,
                        title = if (rawInboxItems.isEmpty()) "등록된 근무 내역이 없습니다" else "조건에 맞는 항목이 없습니다",
                        subtitle = if (rawInboxItems.isEmpty()) {
                            "하단 가운데 + 버튼을 눌러 10초 만에 근무를 등록하거나 스톱워치를 시작해 보세요."
                        } else {
                            "검색어나 필터 조건을 해제하면 전체 목록을 볼 수 있습니다."
                        },
                        actionLabel = if (rawInboxItems.isEmpty()) "빠른 등록 열기" else "필터 초기화",
                        onAction = {
                            if (rawInboxItems.isEmpty()) {
                                onOpenQuickRegister()
                            } else {
                                searchQuery = ""
                                onlyUnpaid = false
                                onlyPinned = false
                                selectedTag = null
                            }
                        }
                    )
                }
            } else if (groupByStatus) {
                val grouped = mapOf(
                    InboxGroup.UNPAID to filteredItems.filter { !it.isVirtualSchedule && it.record.paymentStatus == PaymentStatus.UNPAID },
                    InboxGroup.SCHEDULED to filteredItems.filter { it.isVirtualSchedule },
                    InboxGroup.PAID to filteredItems.filter { !it.isVirtualSchedule && it.record.paymentStatus == PaymentStatus.PAID }
                )
                InboxGroup.entries.forEach { group ->
                    val list = grouped[group].orEmpty()
                    if (list.isNotEmpty()) {
                        item(key = "hdr_${group.name}") {
                            val expanded = group in expandedGroups
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        expandedGroups = if (expanded) expandedGroups - group else expandedGroups + group
                                    }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicText(
                                    text = "${group.label} · ${list.size}건",
                                    style = ToraTheme.typography.caption.copy(
                                        color = colors.textSecondary,
                                        fontWeight = FontWeight.Bold
                                    ).tnum()
                                )
                                ToraDuotoneIcon(
                                    icon = if (expanded) ToraIcons.ChevronLeft else ToraIcons.ChevronRight,
                                    tint = colors.textTertiary,
                                    size = 16.dp
                                )
                            }
                        }
                        if (group in expandedGroups) {
                            items(list, key = { "grp_${group.name}_${it.record.id}" }) { item ->
                                HomeWorkCard(
                                    item = item,
                                    todayIso = todayIso,
                                    selectionMode = selectionMode,
                                    isSelected = item.record.id in selectedIds,
                                    onCardTap = {
                                        if (selectionMode && !item.isVirtualSchedule) onToggleSelect(item.record.id)
                                        else onOpenDetail(item)
                                    },
                                    onCardLongPress = {
                                        if (!item.isVirtualSchedule) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onEnterSelectionMode(item.record.id)
                                        }
                                    },
                                    onCopySummary = {
                                        clipboard.setText(AnnotatedString(ExportManager.buildWorkSharePayload(item)))
                                        onNotify("근무 정보를 복사했습니다")
                                    },
                                    onTogglePin = {
                                        if (!item.isVirtualSchedule) onTogglePin(item.record.id)
                                    },
                                    onTogglePaid = {
                                        if (item.isVirtualSchedule) onConfirmVirtual(item.record)
                                        else onTogglePaymentStatus(item.record.id)
                                    },
                                    onSharePng = {
                                        ExportManager.renderWorkDetailCardPngUri(context, item)
                                            .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "근무 카드 공유") }
                                            .onFailure { onNotify("이미지 생성 실패") }
                                    },
                                    onShareQr = {
                                        onShowQrDialog(item.record.title, ExportManager.buildWorkSharePayload(item))
                                    },
                                    onDelete = {
                                        if (!item.isVirtualSchedule) onDeleteRecord(item.record.id)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.record.id }) { item ->
                    HomeWorkCard(
                        item = item,
                        todayIso = todayIso,
                        selectionMode = selectionMode,
                        isSelected = item.record.id in selectedIds,
                        onCardTap = {
                            if (selectionMode && !item.isVirtualSchedule) onToggleSelect(item.record.id)
                            else onOpenDetail(item)
                        },
                        onCardLongPress = {
                            if (!item.isVirtualSchedule) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEnterSelectionMode(item.record.id)
                            }
                        },
                        onCopySummary = {
                            clipboard.setText(AnnotatedString(ExportManager.buildWorkSharePayload(item)))
                            onNotify("근무 정보를 복사했습니다")
                        },
                        onTogglePin = {
                            if (!item.isVirtualSchedule) onTogglePin(item.record.id)
                        },
                        onTogglePaid = {
                            if (item.isVirtualSchedule) onConfirmVirtual(item.record)
                            else onTogglePaymentStatus(item.record.id)
                        },
                        onSharePng = {
                            ExportManager.renderWorkDetailCardPngUri(context, item)
                                .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "근무 카드 공유") }
                                .onFailure { onNotify("이미지 생성 실패") }
                        },
                        onShareQr = {
                            onShowQrDialog(item.record.title, ExportManager.buildWorkSharePayload(item))
                        },
                        onDelete = {
                            if (!item.isVirtualSchedule) onDeleteRecord(item.record.id)
                        }
                    )
                }
            }
        }
    }

    ToraAnchoredMenu(
        expanded = sortMenuExpanded,
        onDismiss = { sortMenuExpanded = false },
        anchorBoundsInWindow = sortAnchorBounds,
        items = HomeSortMode.entries.map { mode ->
            ToraMenuItem(
                label = mode.label,
                icon = ToraIcons.Sort,
                isSelected = sortMode == mode,
                onClick = { sortMode = mode }
            )
        }
    )
}

@Composable
private fun KpiCellCard(
    label: String,
    valueText: String,
    subText: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    useOdometer: Boolean = false,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = ToraTheme.colors
    ToraCard(
        modifier = modifier,
        backgroundColor = if (highlighted) colors.warningSoft else colors.surface,
        borderColor = if (highlighted) colors.warning.copy(alpha = 0.45f) else colors.border,
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                text = label,
                style = ToraTheme.typography.label.copy(color = colors.textTertiary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (useOdometer) {
                OdometerText(
                    text = valueText,
                    style = ToraTheme.typography.title3,
                    color = colors.textPrimary
                )
            } else {
                BasicText(
                    text = valueText,
                    style = ToraTheme.typography.title3.copy(color = accentColor).tnum(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicText(
                text = subText,
                style = ToraTheme.typography.label.copy(color = colors.textSecondary).tnum(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun HomeWorkCard(
    item: ResolvedRecordItem,
    todayIso: String,
    selectionMode: Boolean,
    isSelected: Boolean,
    onCardTap: () -> Unit,
    onCardLongPress: () -> Unit,
    onCopySummary: () -> Unit,
    onTogglePin: () -> Unit,
    onTogglePaid: () -> Unit,
    onSharePng: () -> Unit,
    onShareQr: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = ToraTheme.colors
    val rec = item.record
    val br = item.breakdown
    var menuExpanded by remember { mutableStateOf(false) }
    var menuAnchorBounds by remember { mutableStateOf<IntRect?>(null) }

    val statusBg: Color
    val statusFg: Color
    val statusLabel: String
    when {
        item.isVirtualSchedule && rec.date <= todayIso -> {
            statusBg = colors.infoSoft; statusFg = colors.onInfoSoft; statusLabel = "확정 필요"
        }
        item.isVirtualSchedule -> {
            statusBg = colors.surfaceSecondary; statusFg = colors.textSecondary; statusLabel = "예정"
        }
        rec.paymentStatus == PaymentStatus.UNPAID -> {
            statusBg = colors.warningSoft; statusFg = colors.onWarningSoft; statusLabel = "입금 대기"
        }
        else -> {
            statusBg = colors.successSoft; statusFg = colors.onSuccessSoft; statusLabel = "입금 완료"
        }
    }

    val swipeContent: @Composable () -> Unit = {
        ToraCard(
            backgroundColor = if (isSelected) colors.brandSoft else colors.surface,
            borderColor = if (isSelected) colors.brand.copy(alpha = 0.5f) else colors.border,
            contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            onClick = onCardTap,
            onLongClick = onCardLongPress
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                if (selectionMode && !item.isVirtualSchedule) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.brand else colors.surfaceSecondary)
                            .border(1.5.dp, if (isSelected) colors.brand else colors.textTertiary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            ToraDuotoneIcon(ToraIcons.CheckCircle, Color.White, size = 16.dp, secondaryAlpha = 0f)
                        }
                    }
                } else {
                    ToraAvatarBadge(
                        iconKey = rec.emoji,
                        accentColor = Color(rec.colorHex),
                        size = 42.dp
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (rec.isPinned) {
                            ToraDuotoneIcon(ToraIcons.Pin, colors.brand, size = 13.dp)
                        }
                        BasicText(
                            text = rec.title,
                            style = ToraTheme.typography.headline.copy(color = colors.textPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Hyphen-formatted identifier + STRICTLY bounded copy icon hitbox (32dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        BasicText(
                            text = "${rec.date} · ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
                            style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onCopySummary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            ToraDuotoneIcon(
                                icon = ToraIcons.Copy,
                                tint = colors.textTertiary,
                                size = 14.dp,
                                contentDescription = "근무 정보 복사"
                            )
                        }
                    }

                    if (rec.tags.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            rec.tags.take(3).forEach { tag ->
                                BasicText(
                                    text = "#$tag",
                                    style = ToraTheme.typography.label.copy(color = colors.brand)
                                )
                            }
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BasicText(
                        text = PayrollCalculator.formatWon(br.netPay),
                        style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum(),
                        maxLines = 1
                    )
                    ToraBadge(
                        text = statusLabel,
                        backgroundColor = statusBg,
                        contentColor = statusFg
                    )
                }

                ToraIconButton(
                    icon = ToraIcons.MoreDots,
                    contentDescription = "빠른 액션 메뉴",
                    size = 36.dp,
                    iconSize = 18.dp,
                    tint = colors.textTertiary,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        val r = coords.boundsInWindow()
                        menuAnchorBounds = IntRect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
                    },
                    onClick = { menuExpanded = true }
                )
            }
        }
    }

    if (selectionMode || item.isVirtualSchedule) {
        swipeContent()
    } else {
        ToraSwipeableRow(
            onSwipeRight = onTogglePaid,
            onSwipeLeft = onDelete,
            rightIcon = ToraIcons.CheckCircle,
            rightColor = if (rec.paymentStatus == PaymentStatus.UNPAID) colors.success else colors.warning,
            leftIcon = ToraIcons.Trash,
            leftColor = colors.danger
        ) {
            swipeContent()
        }
    }

    ToraAnchoredMenu(
        expanded = menuExpanded,
        onDismiss = { menuExpanded = false },
        anchorBoundsInWindow = menuAnchorBounds,
        items = buildList {
            add(ToraMenuItem("요약 복사", ToraIcons.Copy, onClick = onCopySummary))
            if (!item.isVirtualSchedule) {
                add(
                    ToraMenuItem(
                        label = if (rec.isPinned) "고정 해제" else "상단 고정",
                        icon = ToraIcons.Pin,
                        onClick = onTogglePin
                    )
                )
                add(
                    ToraMenuItem(
                        label = if (rec.paymentStatus == PaymentStatus.UNPAID) "입금 완료 처리" else "입금 대기로 변경",
                        icon = ToraIcons.CheckCircle,
                        onClick = onTogglePaid
                    )
                )
            } else if (rec.date <= todayIso) {
                add(ToraMenuItem("정상 근무로 확정", ToraIcons.CheckCircle, onClick = onTogglePaid))
            }
            add(ToraMenuItem("PNG 카드 공유", ToraIcons.Share, onClick = onSharePng))
            add(ToraMenuItem("QR 코드 공유", ToraIcons.QrCode, onClick = onShareQr))
            if (!item.isVirtualSchedule) {
                add(ToraMenuItem("삭제", ToraIcons.Trash, isDestructive = true, onClick = onDelete))
            }
        }
    )
}
