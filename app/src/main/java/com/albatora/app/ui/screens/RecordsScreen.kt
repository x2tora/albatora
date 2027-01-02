package com.albatora.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.albatora.app.R
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.domain.SettlementSummary
import com.albatora.app.model.ActualSettlementRecord
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.JobKind
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.theme.AlbaEmptyState
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaAnimatedState
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaStaggeredEnter
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisCheckbox
import dev.irisui.inputs.IrisSearchBar
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun RecordsScreen(
    state: AlbaToraDataState,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
    header: (LazyListScope.() -> Unit)? = null,
    today: LocalDate = LocalDate.now(),
    externalUnpaidFilterNonce: Int = 0,
    globalUnpaidSummaryOverride: Pair<Long, List<ResolvedRecordItem>>? = null,
    currentMonthSummaryOverride: SettlementSummary? = null,
    allUnpaidSummaryOverride: SettlementSummary? = null,
    selectionMode: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    onEnterSelectionMode: (String) -> Unit = {},
    onToggleSelect: (String) -> Unit = {},
    onOpenAnalytics: () -> Unit,
    onOpenDetail: (ResolvedRecordItem) -> Unit,
    onEditRecord: (ResolvedRecordItem) -> Unit = onOpenDetail,
    onShowQrDialog: (String, String) -> Unit = { _, _ -> },
    onConfirmVirtual: (WorkRecord) -> Unit,
    onTogglePaymentStatus: (String) -> Unit,
    onQuickAdjustRecord: ((WorkRecord, Int, Int) -> Unit)? = null,
    onUpsertActualSettlement: (ActualSettlementRecord) -> Unit = {},
    onDeleteActualSettlement: (String) -> Unit = {},
    onNotify: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val windowWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic

    var modeTab by remember { mutableIntStateOf(0) } // 0 = 정산 기간 명세서, 1 = 미수금 모아보기
    var anchorMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var showDiscrepancySheet by remember { mutableStateOf(false) }
    var filterJobId by remember { mutableStateOf<String?>(null) }
    var showArchivedJobs by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var kindFilter by remember { mutableIntStateOf(0) } // 0=전체, 1=정규, 2=단기, 3=미수금, 4=예정
    var selectedDetailId by remember { mutableStateOf<String?>(null) }
    val activeJobs = remember(state.jobs) { state.jobs.filter { !it.isArchived } }
    val archivedJobs = remember(state.jobs) { state.jobs.filter { it.isArchived } }

    val labelAll = stringResource(R.string.records_filter_all)
    val labelRegular = stringResource(R.string.records_filter_regular)
    val labelShort = stringResource(R.string.records_filter_short)
    val labelPending = stringResource(R.string.records_filter_unpaid)
    val labelScheduled = stringResource(R.string.records_filter_scheduled)
    val msgPaymentToggled = stringResource(R.string.toast_payment_toggled)

    LaunchedEffect(externalUnpaidFilterNonce) {
        if (externalUnpaidFilterNonce > 0) {
            modeTab = 1
        }
    }

    val fallbackUnpaidPair = remember(state, today, globalUnpaidSummaryOverride) {
        globalUnpaidSummaryOverride ?: PayrollCalculator.calculateGlobalUnpaidSummary(state, today)
    }
    val globalUnpaidPair = globalUnpaidSummaryOverride ?: fallbackUnpaidPair

    val periodPair = remember(state, filterJobId, anchorMonth) {
        val job = filterJobId?.let { id -> state.jobs.find { it.id == id } }
        if (job != null) {
            PayrollCalculator.getSettlementPeriod(job, anchorMonth)
        } else {
            anchorMonth.atDay(1) to anchorMonth.atEndOfMonth()
        }
    }

    val overrideSummary = when {
        modeTab == 0 && filterJobId == null && anchorMonth == YearMonth.from(today) -> currentMonthSummaryOverride
        modeTab == 1 && filterJobId == null -> allUnpaidSummaryOverride
        else -> null
    }

    val computedSummary = remember(state, modeTab, periodPair, filterJobId, today, overrideSummary) {
        if (overrideSummary != null) {
            null
        } else if (modeTab == 0) {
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
                toDate = today.plusYears(1),
                filterJobId = filterJobId,
                onlyUnpaid = true
            )
        }
    }
    val summary = overrideSummary ?: computedSummary ?: PayrollCalculator.calculateSettlementSummary(
        state = state,
        fromDate = periodPair.first,
        toDate = periodPair.second,
        filterJobId = filterJobId,
        onlyUnpaid = modeTab != 0
    )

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
        }.sortedWith(
            compareByDescending<ResolvedRecordItem> { it.record.isPinned }
                .thenByDescending { it.record.date }
                .thenByDescending { it.record.startMinute }
        )
    }

    val exportTitle = remember(modeTab, filterJobId, state.jobs, anchorMonth) {
        val jobName = filterJobId?.let { id -> state.jobs.find { it.id == id }?.name } ?: "전체 근무지"
        if (modeTab == 0) "$jobName (${anchorMonth.year}년 ${anchorMonth.monthValue}월)" else "$jobName (미수금 전체)"
    }

    val isWideDual = windowWidthDp >= 600.dp && state.settings.wideDualLayoutEnabled
    val selectedItem = if (isWideDual) {
        filteredItems.find { it.record.id == selectedDetailId } ?: filteredItems.firstOrNull()
    } else {
        null
    }

    run {

        val listPane: @Composable (Modifier) -> Unit = { mod ->
            LazyColumn(
                state = listState,
                modifier = mod,
                flingBehavior = rememberIrisFlingBehavior(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                header?.invoke(this)

                // Mode Switcher
                item(key = "records_mode_tabs") {
                    IrisSegmentedTabs(
                        options = listOf(
                            stringResource(R.string.records_tab_statement),
                            stringResource(R.string.records_tab_unpaid, globalUnpaidPair.second.size)
                        ),
                        selectedIndex = modeTab,
                        onSelectedChange = { modeTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                // Analytics Entry Card
                item(key = "records_analytics_entry") {
                    AlbaSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        IrisListItem(
                            headline = stringResource(R.string.records_analytics_title),
                            supporting = stringResource(R.string.records_analytics_desc),
                            leading = { IrisIconTile(AlbaIcons.Report, colors.accent, size = 36.dp) },
                            showChevron = true,
                            onClick = onOpenAnalytics
                        )
                    }
                }

                // Period Navigator
                if (modeTab == 0) {
                    item(key = "records_period_nav") {
                        AlbaSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AlbaIris.spacing.md),
                            contentPadding = PaddingValues(AlbaIris.spacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IrisIconButton(
                                    icon = AlbaIcons.ChevronLeft,
                                    onClick = { anchorMonth = anchorMonth.minusMonths(1) },
                                    contentDescription = stringResource(R.string.records_prev_month),
                                    style = IconButtonStyle.Plain,
                                    size = 38.dp
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IrisText(
                                        text = stringResource(R.string.records_month_label, anchorMonth.year, anchorMonth.monthValue),
                                        style = IrisTheme.typography.headline.tnum(),
                                        color = colors.content
                                    )
                                    IrisText(
                                        text = "${periodPair.first} ~ ${periodPair.second}",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentTertiary
                                    )
                                }
                                IrisIconButton(
                                    icon = IrisIcons.ChevronRight,
                                    onClick = { anchorMonth = anchorMonth.plusMonths(1) },
                                    contentDescription = stringResource(R.string.records_next_month),
                                    style = IconButtonStyle.Plain,
                                    size = 38.dp
                                )
                            }
                        }
                    }
                }

                // Workplace Filter Chips
                if (state.jobs.isNotEmpty()) {
                    item(key = "records_job_chips") {
                        val shownJobs = if (showArchivedJobs) {
                            activeJobs + archivedJobs
                        } else {
                            activeJobs + archivedJobs.filter { it.id == filterJobId }
                        }
                        IrisChipRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                            item {
                                IrisChip(labelAll, selected = filterJobId == null, onClick = { filterJobId = null })
                            }
                            items(shownJobs, key = { it.id }) { job ->
                                IrisChip(
                                    text = job.name,
                                    selected = filterJobId == job.id,
                                    onClick = { filterJobId = if (filterJobId == job.id) null else job.id }
                                )
                            }
                            if (archivedJobs.isNotEmpty()) {
                                item(key = "records_archived_toggle") {
                                    IrisChip(
                                        text = stringResource(R.string.records_archived_jobs_toggle, archivedJobs.size),
                                        selected = showArchivedJobs,
                                        onClick = { showArchivedJobs = !showArchivedJobs }
                                    )
                                }
                            }
                        }
                    }
                }

                // Statement Summary Card (Tier 1 Hero)
                item(key = "records_statement") {
                    AlbaAnimatedState(targetState = modeTab, label = "records_summary_mode") { activeMode ->
                        val isUnpaidMode = activeMode == 1
                        val heroAccent = if (isUnpaidMode && summary.unpaidAmount > 0L) semantic.warning else colors.accent
                        AlbaHeroCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AlbaIris.spacing.md),
                            accentColor = heroAccent,
                            contentPadding = PaddingValues(AlbaIris.spacing.lg)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IrisText(
                                        text = stringResource(
                                            if (!isUnpaidMode) R.string.records_summary_net else R.string.records_summary_unpaid
                                        ),
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentSecondary
                                    )
                                    IrisText(
                                        text = "${summary.shiftCount}건 · ${PayrollCalculator.formatDurationKorean(summary.totalWorkMinutes)}",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentTertiary
                                    )
                                }
                                OdometerText(
                                    text = PayrollCalculator.formatWon(if (!isUnpaidMode) summary.totalNetPay else summary.unpaidAmount),
                                    style = IrisTheme.typography.largeTitle,
                                    color = if (isUnpaidMode && summary.unpaidAmount > 0L) semantic.warning else colors.accentText
                                )
                                AlbaMetricTile(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(AlbaIris.spacing.sm)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                                        StatementRow(stringResource(R.string.records_row_base), PayrollCalculator.formatWon(summary.totalBasePay))
                                        if (summary.totalWeeklyHolidayPay > 0L) {
                                            StatementRow(stringResource(R.string.records_row_weekly_holiday), "+${PayrollCalculator.formatWon(summary.totalWeeklyHolidayPay)}", semantic.success)
                                        }
                                        if (summary.totalAllowancePay > 0L) {
                                            StatementRow(stringResource(R.string.records_row_allowance), "+${PayrollCalculator.formatWon(summary.totalAllowancePay)}", semantic.success)
                                        }
                                        if (summary.totalSiteBonus > 0L) {
                                            StatementRow(stringResource(R.string.records_row_bonus), "+${PayrollCalculator.formatWon(summary.totalSiteBonus)}", semantic.success)
                                        }
                                        if (summary.totalNonTaxableAllowance > 0L) {
                                            StatementRow("비과세 식대 · 교통비", "+${PayrollCalculator.formatWon(summary.totalNonTaxableAllowance)}", semantic.success)
                                        }
                                        val totalDeductions = summary.totalTaxAmount + summary.totalAgencyFee
                                        if (totalDeductions > 0L) {
                                            StatementRow(stringResource(R.string.records_row_tax_fee), "-${PayrollCalculator.formatWon(totalDeductions)}", semantic.danger)
                                        }
                                        if (summary.totalExpenses > 0L) {
                                            StatementRow(stringResource(R.string.records_row_expenses), "-${PayrollCalculator.formatWon(summary.totalExpenses)}", colors.contentSecondary)
                                        }
                                        if (summary.totalExtraDeduction > 0L) {
                                            StatementRow(stringResource(R.string.records_row_extra_deduction), "-${PayrollCalculator.formatWon(summary.totalExtraDeduction)}", semantic.danger)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                                ) {
                                    AlbaStatusPill(
                                        text = stringResource(R.string.records_btn_copy_payslip),
                                        backgroundColor = semantic.infoSoft,
                                        contentColor = colors.accentText,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            val text = PayrollCalculator.buildPayslipText(exportTitle, summary)
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("급여 명세서", text))
                                            onNotify("급여 명세서를 복사했습니다")
                                        }
                                    )
                                    AlbaStatusPill(
                                        text = "입금 대조",
                                        backgroundColor = semantic.successSoft,
                                        contentColor = semantic.onSuccessSoft,
                                        modifier = Modifier.weight(0.9f),
                                        onClick = { showDiscrepancySheet = true }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                                ) {
                                    AlbaStatusPill(
                                        text = "PNG",
                                        backgroundColor = colors.surfaceVariant,
                                        contentColor = colors.content,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) {
                                                    ExportManager.renderPayslipPngUri(context, exportTitle, summary)
                                                }
                                                res.onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "급여 명세서 이미지 공유") }
                                                    .onFailure { onNotify("PNG 생성 실패") }
                                            }
                                        }
                                    )
                                    AlbaStatusPill(
                                        text = "PDF",
                                        backgroundColor = colors.surfaceVariant,
                                        contentColor = colors.content,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) {
                                                    ExportManager.renderPayslipPdfUri(context, exportTitle, summary)
                                                }
                                                res.onSuccess { uri -> ExportManager.shareUri(context, uri, "application/pdf", "급여 명세서 PDF 공유") }
                                                    .onFailure { onNotify("PDF 생성 실패") }
                                            }
                                        }
                                    )
                                    AlbaStatusPill(
                                        text = "CSV",
                                        backgroundColor = colors.surfaceVariant,
                                        contentColor = colors.content,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        ExportManager.cleanupOldExports(context)
                                                        val csv = ExportManager.buildCsvContent(
                                                            items = filteredItems,
                                                            includeBom = true,
                                                            weeklyHolidaySummary = if (modeTab == 0) summary.weeklyHolidayBreakdown else emptyList(),
                                                            jobs = state.jobs
                                                        )
                                                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                                                        val file = File(dir, "albatora_${System.currentTimeMillis()}.csv")
                                                        file.writeText(csv, Charsets.UTF_8)
                                                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                                    }
                                                }
                                                res.onSuccess { uri ->
                                                    ExportManager.shareUri(context, uri, "text/csv", "CSV 내보내기")
                                                }.onFailure { onNotify("CSV 생성 실패") }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Search & Filter Row
                item(key = "records_search") {
                    IrisSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = stringResource(R.string.records_search_hint),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item(key = "records_kind_chips") {
                    val filterLabels = listOf(labelAll, labelRegular, labelShort, labelPending, labelScheduled)
                    IrisChipRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                        items(filterLabels.size) { idx ->
                            IrisChip(
                                text = filterLabels[idx],
                                selected = kindFilter == idx,
                                onClick = { kindFilter = idx }
                            )
                        }
                    }
                }

                item(key = "records_list_header") {
                    IrisSectionHeader(
                        text = stringResource(R.string.records_list_header, filteredItems.size),
                        topPadding = 6.dp,
                        trailing = if (!selectionMode && filteredItems.isNotEmpty()) {
                            {
                                IrisText(
                                    text = stringResource(R.string.records_long_press_hint),
                                    style = IrisTheme.typography.caption,
                                    color = colors.contentTertiary
                                )
                            }
                        } else null
                    )
                }

                if (filteredItems.isEmpty()) {
                    item(key = "records_empty") {
                        AlbaEmptyState(
                            icon = AlbaIcons.Wallet,
                            title = stringResource(R.string.records_empty_title),
                            subtitle = stringResource(
                                if (modeTab == 1) R.string.records_empty_unpaid else R.string.records_empty_filtered
                            ),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = filteredItems,
                        key = { _, item -> item.record.id },
                        contentType = { _, _ -> "record_card" }
                    ) { idx, item ->
                        val isSelected = item.record.id in selectedIds
                        val isHighlighted = isSelected || (isWideDual && !selectionMode && selectedItem?.record?.id == item.record.id)
                        val isOverdue = !item.isVirtualSchedule &&
                            PayrollCalculator.isUnpaidRecordDue(state, item.record, today)
                        RecordDetailCard(
                            item = item,
                            selectionMode = selectionMode,
                            isSelected = isHighlighted,
                            isOverdue = isOverdue,
                            modifier = Modifier
                                .padding(horizontal = AlbaIris.spacing.md)
                                .albaStaggeredEnter(idx),
                            onClick = {
                                if (selectionMode && !item.isVirtualSchedule) {
                                    onToggleSelect(item.record.id)
                                } else if (isWideDual) {
                                    selectedDetailId = item.record.id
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
                                onNotify(msgPaymentToggled)
                            }
                        )
                    }
                }
            }
        }

        if (isWideDual) {
            Row(modifier = Modifier.fillMaxSize()) {
                listPane(Modifier.weight(0.42f).fillMaxHeight())
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colors.divider)
                )
                Box(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                ) {
                    if (selectedItem != null) {
                        key(selectedItem.record.id) {
                            WorkDetailScreen(
                                item = selectedItem,
                                onBack = { selectedDetailId = null },
                                onEdit = { onEditRecord(selectedItem) },
                                onTogglePaid = {
                                    onTogglePaymentStatus(selectedItem.record.id)
                                    onNotify(msgPaymentToggled)
                                },
                                onConfirmVirtual = { onConfirmVirtual(selectedItem.record) },
                                onShowQrDialog = onShowQrDialog,
                                onNotify = onNotify,
                                onQuickAdjust = onQuickAdjustRecord?.let { fn ->
                                    { addOt, addLate -> fn(selectedItem.record, addOt, addLate) }
                                },
                                onOpenDiscrepancy = { showDiscrepancySheet = true },
                                embedded = true,
                                embeddedContentPadding = contentPadding
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(AlbaIris.spacing.xl),
                            contentAlignment = Alignment.Center
                        ) {
                            AlbaEmptyState(
                                icon = AlbaIcons.Wallet,
                                title = stringResource(R.string.records_detail_placeholder),
                                subtitle = stringResource(R.string.records_empty_filtered)
                            )
                        }
                    }
                }
            }
        } else {
            listPane(Modifier.fillMaxSize())
        }
    }

    DepositDiscrepancySheet(
        visible = showDiscrepancySheet,
        title = exportTitle,
        jobIdKey = filterJobId ?: "ALL",
        expectedSummary = summary,
        job = filterJobId?.let { id -> state.jobs.find { it.id == id } },
        savedRecords = state.actualSettlements,
        onDismiss = { showDiscrepancySheet = false },
        onSave = onUpsertActualSettlement,
        onDelete = onDeleteActualSettlement,
        onNotify = onNotify
    )
}

@Composable
private fun StatementRow(
    label: String,
    value: String,
    valueColor: Color = IrisTheme.colors.content
) {
    val colors = IrisTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IrisText(label, style = IrisTheme.typography.bodySmall, color = colors.contentSecondary)
        IrisText(value, style = IrisTheme.typography.headline.tnum(), color = valueColor)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordDetailCard(
    item: ResolvedRecordItem,
    selectionMode: Boolean,
    isSelected: Boolean,
    isOverdue: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onConfirmVirtual: () -> Unit,
    onTogglePaid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val rec = item.record
    val accent = Color(rec.colorHex)
    val isPaid = rec.paymentStatus == PaymentStatus.PAID

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) semantic.infoSoft else AlbaIris.colors.surfaceBase,
        animationSpec = AlbaIris.motion.snappyColor(),
        label = "rec_bg"
    )

    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = containerColor,
        contentPadding = PaddingValues(AlbaIris.spacing.md),
        onClick = onClick,
        onLongClick = onLongClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode && !item.isVirtualSchedule) {
                IrisCheckbox(
                    checked = isSelected,
                    onCheckedChange = { onClick() }
                )
            } else {
                AlbaIconTile(iconKey = rec.emoji, accentColor = accent, size = 40.dp)
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisText(
                        text = rec.title,
                        style = IrisTheme.typography.headline,
                        color = colors.content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (rec.isPinned) {
                        IrisIcon(AlbaIcons.Pin, null, tint = colors.accentText, size = 14.dp)
                    }
                }
                IrisText(
                    text = "${rec.date} · ${PayrollCalculator.formatMinutes(rec.startMinute)}-${PayrollCalculator.formatMinutes(rec.endMinute)}",
                    style = IrisTheme.typography.caption.tnum(),
                    color = colors.contentSecondary
                )
                if (rec.tags.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rec.tags.forEach { tag ->
                            AlbaStatusPill(
                                text = "#$tag",
                                backgroundColor = semantic.infoSoft,
                                contentColor = colors.accentText
                            )
                        }
                    }
                }
                if (rec.memo.isNotBlank()) {
                    IrisText(
                        text = rec.memo,
                        style = IrisTheme.typography.caption,
                        color = colors.contentTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IrisText(
                    text = PayrollCalculator.formatWon(item.breakdown.netPay),
                    style = IrisTheme.typography.headline.tnum(),
                    color = colors.content
                )
                if (item.isVirtualSchedule) {
                    AlbaStatusPill(
                        stringResource(R.string.records_badge_confirm),
                        semantic.infoSoft,
                        colors.accentText,
                        onClick = onConfirmVirtual
                    )
                } else {
                    AlbaStatusPill(
                        text = stringResource(
                            when {
                                isPaid -> R.string.records_badge_paid
                                isOverdue -> R.string.records_badge_overdue
                                else -> R.string.records_badge_pending
                            }
                        ),
                        backgroundColor = when {
                            isPaid -> semantic.successSoft
                            isOverdue -> semantic.dangerSoft
                            else -> semantic.warningSoft
                        },
                        contentColor = when {
                            isPaid -> semantic.onSuccessSoft
                            isOverdue -> semantic.onDangerSoft
                            else -> semantic.onWarningSoft
                        },
                        onClick = onTogglePaid
                    )
                }
            }
        }
    }
}
