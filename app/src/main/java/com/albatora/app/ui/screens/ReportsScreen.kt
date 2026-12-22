package com.albatora.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.AnalyticsCalculator
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.MonthlyTrendPoint
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraAvatarBadge
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraEmptyState
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraMotion
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

private enum class ArchiveStatusFilter(val label: String) {
    ALL("전체"),
    UNPAID("입금 대기"),
    PAID("입금 완료"),
    SCHEDULED("예정")
}

@Composable
fun ReportsScreen(
    state: AlbaToraDataState,
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenDetail: (ResolvedRecordItem) -> Unit,
    onAddRecordForDate: (dateIso: String) -> Unit,
    onConfirmVirtual: (WorkRecord) -> Unit,
    onUpdateMonthlyGoal: (Long) -> Unit,
    onUpdateAnnualThreshold: (Long) -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    val context = LocalContext.current

    var modeIndex by remember { mutableIntStateOf(0) } // 0 = 기록, 1 = 월별 리포트
    var anchorMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(ArchiveStatusFilter.ALL) }
    var selectedJobId by remember { mutableStateOf<String?>(null) }
    var showGoalDialog by remember { mutableStateOf(false) }

    val monthSummary = remember(state, anchorMonth, selectedJobId) {
        PayrollCalculator.calculateSettlementSummary(
            state = state,
            fromDate = anchorMonth.atDay(1),
            toDate = anchorMonth.atEndOfMonth(),
            filterJobId = selectedJobId
        )
    }

    val allArchiveItems = remember(state, anchorMonth) {
        val from = anchorMonth.minusMonths(2).atDay(1)
        val to = anchorMonth.atEndOfMonth()
        PayrollCalculator.calculateSettlementSummary(state, from, to).items
            .sortedByDescending { it.record.date }
    }

    val filteredArchive = remember(allArchiveItems, searchQuery, statusFilter, selectedJobId) {
        val q = searchQuery.trim()
        allArchiveItems.filter { item ->
            val rec = item.record
            val matchJob = selectedJobId == null || rec.jobId == selectedJobId
            val matchStatus = when (statusFilter) {
                ArchiveStatusFilter.ALL -> true
                ArchiveStatusFilter.UNPAID -> !item.isVirtualSchedule && rec.paymentStatus == PaymentStatus.UNPAID
                ArchiveStatusFilter.PAID -> !item.isVirtualSchedule && rec.paymentStatus == PaymentStatus.PAID
                ArchiveStatusFilter.SCHEDULED -> item.isVirtualSchedule
            }
            val matchQuery = q.isEmpty() ||
                rec.title.contains(q, ignoreCase = true) ||
                rec.memo.contains(q, ignoreCase = true) ||
                rec.date.contains(q, ignoreCase = true) ||
                rec.tags.any { it.contains(q, ignoreCase = true) }
            matchJob && matchStatus && matchQuery
        }
    }

    val groupedByDate = remember(filteredArchive) {
        filteredArchive.groupBy { it.record.date }.toSortedMap(compareByDescending { it })
    }

    val analytics = remember(state, anchorMonth) {
        AnalyticsCalculator.evaluate(state, anchorMonth, monthCount = 6)
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csv = ExportManager.buildCsvContent(filteredArchive)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("파일 쓰기 실패")
            }.onSuccess {
                onNotify("UTF-8 CSV 파일로 내보냈습니다")
            }.onFailure {
                onNotify("CSV 내보내기 실패")
            }
        }
    }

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
        // 2-Mode Segmented Switch: 기록 / 월별 리포트
        item(key = "mode_switch") {
            ToraSegmentedControl(
                options = listOf("기록", "월별 리포트"),
                selectedIndex = modeIndex,
                onSelect = { modeIndex = it }
            )
        }

        if (modeIndex == 0) {
            // ── Archive Mode ('기록') ──
            item(key = "archive_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToraTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "근무지, 날짜, #태그, 메모 통합 검색",
                        leadingIcon = ToraIcons.Search
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(ArchiveStatusFilter.entries) { f ->
                            ToraChip(
                                label = f.label,
                                selected = statusFilter == f,
                                onClick = { statusFilter = f }
                            )
                        }
                        items(state.jobs) { job ->
                            ToraChip(
                                label = job.name,
                                selected = selectedJobId == job.id,
                                onClick = { selectedJobId = if (selectedJobId == job.id) null else job.id }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ToraButton(
                            text = "CSV(엑셀) 내보내기",
                            leadingIcon = ToraIcons.Download,
                            style = ToraButtonStyle.SECONDARY,
                            height = 40.dp,
                            modifier = Modifier.weight(1.2f),
                            onClick = { csvLauncher.launch("albatora_${anchorMonth}.csv") }
                        )
                        ToraButton(
                            text = "명세서 PNG",
                            leadingIcon = ToraIcons.Share,
                            style = ToraButtonStyle.SECONDARY,
                            height = 40.dp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val title = state.jobs.find { it.id == selectedJobId }?.name ?: "전체 합산"
                                ExportManager.renderPayslipPngUri(context, title, monthSummary)
                                    .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "급여명세서 공유") }
                                    .onFailure { onNotify("이미지 생성 실패") }
                            }
                        )
                    }
                }
            }

            if (groupedByDate.isEmpty()) {
                item(key = "archive_empty") {
                    ToraEmptyState(
                        icon = ToraIcons.Report,
                        title = "조건에 맞는 기록이 없습니다",
                        subtitle = "검색어를 지우거나 기간을 변경해 보세요."
                    )
                }
            } else {
                groupedByDate.forEach { (dateIso, dayItems) ->
                    val parsedDate = PayrollCalculator.parseDate(dateIso)
                    val dowLabel = koreanDow(parsedDate.dayOfWeek)
                    val dayTotal = dayItems.sumOf { it.breakdown.netPay }

                    item(key = "date_hdr_$dateIso") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, start = 2.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "${parsedDate.year}년 ${parsedDate.monthValue}월 ${parsedDate.dayOfMonth}일 ($dowLabel)",
                                style = ToraTheme.typography.caption.copy(
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.Bold
                                ).tnum()
                            )
                            BasicText(
                                text = PayrollCalculator.formatWon(dayTotal),
                                style = ToraTheme.typography.caption.copy(
                                    color = colors.brand,
                                    fontWeight = FontWeight.SemiBold
                                ).tnum()
                            )
                        }
                    }

                    items(dayItems, key = { "arch_${it.record.id}" }) { item ->
                        ArchiveRecordRow(
                            item = item,
                            onClick = { onOpenDetail(item) }
                        )
                    }
                }
            }
        } else {
            // ── Monthly Report Mode ('월별 리포트') ──
            item(key = "month_nav") {
                ToraCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToraIconButton(
                            icon = ToraIcons.ChevronLeft,
                            contentDescription = "이전 달",
                            onClick = {
                                anchorMonth = anchorMonth.minusMonths(1)
                                selectedDate = anchorMonth.atDay(1)
                            }
                        )
                        BasicText(
                            text = "${anchorMonth.year}년 ${anchorMonth.monthValue}월",
                            style = ToraTheme.typography.title2.copy(color = colors.textPrimary).tnum()
                        )
                        ToraIconButton(
                            icon = ToraIcons.ChevronRight,
                            contentDescription = "다음 달",
                            onClick = {
                                anchorMonth = anchorMonth.plusMonths(1)
                                selectedDate = anchorMonth.atDay(1)
                            }
                        )
                    }
                }
            }

            // Monthly KPI summary
            item(key = "month_kpi") {
                val effHourly = if (monthSummary.totalWorkMinutes > 0) {
                    (monthSummary.totalNetPay.toDouble() / (monthSummary.totalWorkMinutes / 60.0)).roundToInt().toLong()
                } else 0L
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                BasicText(
                                    text = "이달 실수령액",
                                    style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                                )
                                OdometerText(
                                    text = PayrollCalculator.formatWon(monthSummary.totalNetPay),
                                    style = ToraTheme.typography.display,
                                    color = colors.textPrimary
                                )
                            }
                            ToraBadge(
                                text = "${monthSummary.shiftCount}건",
                                backgroundColor = colors.brandSoft,
                                contentColor = colors.onBrandSoft
                            )
                        }
                        ToraDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ReportMetric("총 근무시간", PayrollCalculator.formatDurationKorean(monthSummary.totalWorkMinutes))
                            ReportMetric("실효 시급", if (effHourly > 0) PayrollCalculator.formatWon(effHourly) else "-", colors.brand)
                            ReportMetric("주휴수당", PayrollCalculator.formatWon(monthSummary.totalWeeklyHolidayPay), colors.success)
                        }
                    }
                }
            }

            // Inline Drilldown Calendar
            item(key = "drilldown_calendar") {
                val dayMap = remember(monthSummary.items) {
                    monthSummary.items.groupBy { it.record.date }
                }
                ToraCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "날짜별 캘린더",
                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                            )
                            BasicText(
                                text = "날짜를 탭해 상세 확인",
                                style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { i, d ->
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    BasicText(
                                        text = d,
                                        style = ToraTheme.typography.label.copy(
                                            color = when (i) {
                                                0 -> colors.danger
                                                6 -> colors.brand
                                                else -> colors.textTertiary
                                            }
                                        )
                                    )
                                }
                            }
                        }

                        val first = anchorMonth.atDay(1)
                        val leading = first.dayOfWeek.value % 7
                        val cells = List(leading) { null } + (1..anchorMonth.lengthOfMonth()).map { anchorMonth.atDay(it) }
                        val rows = cells.chunked(7)
                        val today = LocalDate.now()

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            rows.forEach { week ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (i in 0 until 7) {
                                        val date = week.getOrNull(i)
                                        val iso = date?.let { PayrollCalculator.formatDate(it) }
                                        val itemsOnDay = iso?.let { dayMap[it] }.orEmpty()
                                        val isSel = date != null && date == selectedDate
                                        val isToday = date == today
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    when {
                                                        isSel -> colors.brand
                                                        isToday -> colors.brandSoft
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .clickable(enabled = date != null) {
                                                    if (date != null) selectedDate = if (selectedDate == date) null else date
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (date != null) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    BasicText(
                                                        text = date.dayOfMonth.toString(),
                                                        style = ToraTheme.typography.bodySmall.copy(
                                                            color = when {
                                                                isSel -> Color.White
                                                                isToday -> colors.onBrandSoft
                                                                i == 0 -> colors.danger
                                                                i == 6 -> colors.brand
                                                                else -> colors.textPrimary
                                                            },
                                                            fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Medium
                                                        ).tnum()
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        itemsOnDay.take(3).forEach { entry ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(if (isSel) Color.White else Color(entry.record.colorHex))
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Inline Drilldown panel for tapped date
                        val activeDate = selectedDate?.takeIf { YearMonth.from(it) == anchorMonth }
                        AnimatedVisibility(
                            visible = activeDate != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            if (activeDate != null) {
                                val iso = PayrollCalculator.formatDate(activeDate)
                                val dayItems = dayMap[iso].orEmpty()
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.surfaceSecondary)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BasicText(
                                            text = "${activeDate.monthValue}월 ${activeDate.dayOfMonth}일 (${koreanDow(activeDate.dayOfWeek)})",
                                            style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum()
                                        )
                                        ToraChip(
                                            label = "+ 기록 추가",
                                            selected = true,
                                            onClick = { onAddRecordForDate(iso) }
                                        )
                                    }
                                    if (dayItems.isEmpty()) {
                                        BasicText(
                                            text = "이 날짜에 등록된 근무가 없습니다.",
                                            style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                                        )
                                    } else {
                                        dayItems.forEach { dItem ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(colors.surface)
                                                    .clickable { onOpenDetail(dItem) }
                                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    BasicText(
                                                        text = dItem.record.title,
                                                        style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary)
                                                    )
                                                    BasicText(
                                                        text = "${PayrollCalculator.formatMinutes(dItem.record.startMinute)}-${PayrollCalculator.formatMinutes(dItem.record.endMinute)}",
                                                        style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                                    )
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    BasicText(
                                                        text = PayrollCalculator.formatWon(dItem.breakdown.netPay),
                                                        style = ToraTheme.typography.bodyMedium.copy(
                                                            color = colors.textPrimary,
                                                            fontWeight = FontWeight.SemiBold
                                                        ).tnum()
                                                    )
                                                    if (dItem.isVirtualSchedule && dItem.record.date <= PayrollCalculator.formatDate(LocalDate.now())) {
                                                        ToraBadge(
                                                            text = "확정",
                                                            backgroundColor = colors.brandSoft,
                                                            contentColor = colors.onBrandSoft,
                                                            onClick = { onConfirmVirtual(dItem.record) }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6-Month Bar Chart (tap bar -> switch active report month!)
            item(key = "six_month_chart") {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "최근 6개월 추이",
                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                            )
                            BasicText(
                                text = "막대를 탭해 월 전환",
                                style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                            )
                        }
                        SixMonthBarChart(
                            points = analytics.months,
                            activeMonth = anchorMonth,
                            onSelectMonth = { ym ->
                                anchorMonth = ym
                                selectedDate = ym.atDay(1)
                            }
                        )
                    }
                }
            }

            // Workplace insights
            item(key = "workplace_insights") {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText(
                            text = "근무지별 비중 (6개월)",
                            style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                        )
                        if (analytics.workplaceShares.isEmpty()) {
                            BasicText(
                                text = "분석할 근무 기록이 아직 없습니다.",
                                style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                            )
                        } else {
                            analytics.workplaceShares.forEach { share ->
                                val animFrac by animateFloatAsState(
                                    targetValue = share.shareFraction,
                                    animationSpec = ToraMotion.SpatialSpring,
                                    label = "ws_${share.key}"
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        BasicText(
                                            text = "${share.title} (${(share.shareFraction * 100).roundToInt()}%)",
                                            style = ToraTheme.typography.bodySmall.copy(color = colors.textPrimary, fontWeight = FontWeight.Medium)
                                        )
                                        BasicText(
                                            text = "${PayrollCalculator.formatWon(share.netPay)} · ${PayrollCalculator.formatWon(share.effectiveHourlyWon)}/h",
                                            style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.surfaceSecondary)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(animFrac.coerceAtLeast(0.03f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(share.colorHex))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Monthly Goal & Annual Threshold Card
            item(key = "goal_threshold") {
                val g = analytics.goalInsight
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "목표 & 연간 기준선",
                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                            )
                            ToraBadge(
                                text = "설정",
                                backgroundColor = colors.brandSoft,
                                contentColor = colors.onBrandSoft,
                                onClick = { showGoalDialog = true }
                            )
                        }
                        if (g.monthTargetWon > 0L) {
                            GoalBarRow(
                                title = "${anchorMonth.monthValue}월 목표",
                                value = "${PayrollCalculator.formatWon(g.monthCurrentWon)} / ${PayrollCalculator.formatWon(g.monthTargetWon)}",
                                fraction = g.monthProgressFraction,
                                color = colors.success
                            )
                        }
                        GoalBarRow(
                            title = "${anchorMonth.year}년 누적 / 기준선",
                            value = "${PayrollCalculator.formatWon(g.annualNetWon)} / ${PayrollCalculator.formatWon(g.annualThresholdWon)}",
                            fraction = g.annualThresholdFraction,
                            color = if (g.annualThresholdFraction >= 0.9f) colors.warning else colors.brand
                        )
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        var mText by remember { mutableStateOf(if (state.settings.monthlyIncomeGoalWon > 0) state.settings.monthlyIncomeGoalWon.toString() else "") }
        var aText by remember { mutableStateOf(state.settings.annualIncomeThresholdWon.toString()) }
        ToraDialog(
            show = true,
            title = "목표 및 기준선 설정",
            summary = "월 목표 수입과 연간 소득 기준선을 입력하세요.",
            onDismiss = { showGoalDialog = false }
        ) {
            ToraTextField(
                value = mText,
                onValueChange = { mText = it.filter(Char::isDigit).take(9) },
                placeholder = "예: 1500000",
                label = "월 목표 수입 (원)",
                useTnum = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            ToraTextField(
                value = aText,
                onValueChange = { aText = it.filter(Char::isDigit).take(10) },
                placeholder = "예: 12000000",
                label = "연간 소득 기준선 (원)",
                useTnum = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToraButton("취소", { showGoalDialog = false }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                ToraButton(
                    text = "저장",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onUpdateMonthlyGoal(mText.toLongOrNull() ?: 0L)
                        onUpdateAnnualThreshold(aText.toLongOrNull() ?: 12_000_000L)
                        showGoalDialog = false
                        onNotify("목표 및 기준선이 저장되었습니다")
                    }
                )
            }
        }
    }
}

@Composable
private fun ArchiveRecordRow(
    item: ResolvedRecordItem,
    onClick: () -> Unit
) {
    val colors = ToraTheme.colors
    val rec = item.record
    ToraCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            ToraAvatarBadge(rec.emoji, Color(rec.colorHex), size = 38.dp, cornerRadius = 11.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = rec.title,
                    style = ToraTheme.typography.headline.copy(color = colors.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                BasicText(
                    text = "${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)} · ${PayrollCalculator.formatDurationKorean(item.breakdown.paidWorkMinutes)}",
                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                BasicText(
                    text = PayrollCalculator.formatWon(item.breakdown.netPay),
                    style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum()
                )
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
    }
}

@Composable
private fun SixMonthBarChart(
    points: List<MonthlyTrendPoint>,
    activeMonth: YearMonth,
    onSelectMonth: (YearMonth) -> Unit
) {
    val colors = ToraTheme.colors
    val maxPay = (points.maxOfOrNull { it.netPay } ?: 0L).coerceAtLeast(1L)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .pointerInput(points.size) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty()) {
                            val slotW = size.width.toFloat() / points.size.toFloat()
                            val idx = (offset.x / slotW).toInt().coerceIn(0, points.lastIndex)
                            onSelectMonth(points[idx].month)
                        }
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val slotW = size.width / points.size.toFloat()
            val barW = (slotW * 0.56f).coerceAtMost(36.dp.toPx())
            val maxH = size.height - 6.dp.toPx()
            points.forEachIndexed { idx, pt ->
                val frac = (pt.netPay.toFloat() / maxPay.toFloat()).coerceIn(0f, 1f)
                val barH = (maxH * frac).coerceAtLeast(if (pt.netPay > 0L) 6.dp.toPx() else 3.dp.toPx())
                val left = idx * slotW + (slotW - barW) / 2f
                val isSelected = pt.month == activeMonth
                drawRoundRect(
                    color = if (isSelected) colors.brand else colors.brand.copy(alpha = 0.25f),
                    topLeft = Offset(left, size.height - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { pt ->
                val isSelected = pt.month == activeMonth
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onSelectMonth(pt.month) }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = pt.label,
                        style = ToraTheme.typography.caption.copy(
                            color = if (isSelected) colors.brand else colors.textTertiary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ).tnum()
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportMetric(
    label: String,
    value: String,
    valueColor: Color = ToraTheme.colors.textPrimary
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BasicText(label, style = ToraTheme.typography.label.copy(color = ToraTheme.colors.textTertiary))
        BasicText(value, style = ToraTheme.typography.bodyMedium.copy(color = valueColor, fontWeight = FontWeight.SemiBold).tnum())
    }
}

@Composable
private fun GoalBarRow(
    title: String,
    value: String,
    fraction: Float,
    color: Color
) {
    val colors = ToraTheme.colors
    val animFrac by animateFloatAsState(fraction, ToraMotion.SpatialSpring, label = "goal_$title")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(title, style = ToraTheme.typography.bodySmall.copy(color = colors.textPrimary, fontWeight = FontWeight.Medium))
            BasicText(value, style = ToraTheme.typography.caption.copy(color = color, fontWeight = FontWeight.SemiBold).tnum())
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.surfaceSecondary)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animFrac.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

private fun koreanDow(dow: DayOfWeek): String = when (dow) {
    DayOfWeek.MONDAY -> "월"
    DayOfWeek.TUESDAY -> "화"
    DayOfWeek.WEDNESDAY -> "수"
    DayOfWeek.THURSDAY -> "목"
    DayOfWeek.FRIDAY -> "금"
    DayOfWeek.SATURDAY -> "토"
    DayOfWeek.SUNDAY -> "일"
}
