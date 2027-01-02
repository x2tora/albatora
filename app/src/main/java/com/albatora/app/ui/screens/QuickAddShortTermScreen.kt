package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ShiftConflictDetector
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.FeeType
import com.albatora.app.model.FourMajorInsuranceSelection
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TaxMode
import com.albatora.app.model.UserPersona
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.theme.AlbaColorPickerDialog
import com.albatora.app.ui.theme.AlbaDatePickerDialog
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.JobAccentPalette
import com.albatora.app.ui.theme.AlbaTimePickerDialog
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import java.time.LocalDate
import java.util.UUID

@Composable
fun QuickAddShortTermScreen(
    existingRecord: WorkRecord?,
    initialDateIso: String?,
    templates: List<ShortTermTemplate>,
    defaultMinWage: Long,
    userPersona: UserPersona = UserPersona.MULTI_JOB,
    allState: AlbaToraDataState = AlbaToraDataState(),
    onBack: () -> Unit,
    onSave: (WorkRecord, ShortTermTemplate?) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onNotify: (String) -> Unit = {}
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val isEditing = existingRecord != null
    val listState = rememberLazyListState()

    var title by remember { mutableStateOf(existingRecord?.title ?: "") }
    var iconKey by remember { mutableStateOf(existingRecord?.emoji?.ifBlank { "store" } ?: "store") }
    var colorHex by remember { mutableLongStateOf(existingRecord?.colorHex ?: 0xFF34C759L) }
    var dateIso by remember { mutableStateOf(existingRecord?.date ?: initialDateIso ?: PayrollCalculator.formatDate(LocalDate.now())) }
    var startMin by remember { mutableIntStateOf(existingRecord?.startMinute ?: 9 * 60) }
    var endMin by remember { mutableIntStateOf(existingRecord?.endMinute ?: 18 * 60) }
    var payType by remember {
        mutableStateOf(
            existingRecord?.payType ?: if (userPersona == UserPersona.REGULAR_FOCUSED) PayType.HOURLY else PayType.DAILY
        )
    }
    var unitAmountText by remember {
        mutableStateOf(
            existingRecord?.unitAmount?.toString()
                ?: if (payType == PayType.HOURLY) defaultMinWage.toString() else "130000"
        )
    }
    var breakMinText by remember {
        val rawDur = PayrollCalculator.rawDurationMinutes(startMin, endMin)
        mutableStateOf((existingRecord?.breakMinutes ?: PayrollCalculator.recommendedBreakMinutes(rawDur)).toString())
    }
    var breakPayType by remember { mutableStateOf(existingRecord?.breakPayType ?: BreakPayType.UNPAID) }
    var status by remember { mutableStateOf(existingRecord?.status ?: ShiftStatus.NORMAL) }
    var paymentStatus by remember { mutableStateOf(existingRecord?.paymentStatus ?: PaymentStatus.UNPAID) }
    var isPinned by remember { mutableStateOf(existingRecord?.isPinned ?: false) }
    var tagsText by remember { mutableStateOf(existingRecord?.tags?.joinToString(" ") { "#$it" } ?: "") }
    var memo by remember { mutableStateOf(existingRecord?.memo ?: "") }
    var transportText by remember { mutableStateOf(existingRecord?.transportExpense?.takeIf { it > 0 }?.toString() ?: "") }
    var mealText by remember { mutableStateOf(existingRecord?.mealExpense?.takeIf { it > 0 }?.toString() ?: "") }
    var nonTaxableText by remember { mutableStateOf(existingRecord?.employerNonTaxableAllowance?.takeIf { it > 0 }?.toString() ?: "") }
    var siteBonusText by remember { mutableStateOf(existingRecord?.siteBonus?.takeIf { it > 0 }?.toString() ?: "") }
    var extraDeductionText by remember { mutableStateOf(existingRecord?.extraDeduction?.takeIf { it > 0 }?.toString() ?: "") }
    var overtimeMinText by remember { mutableStateOf(existingRecord?.overtimeMinutes?.takeIf { it > 0 }?.toString() ?: "") }
    var lateMinText by remember { mutableStateOf(existingRecord?.lateMinutes?.takeIf { it > 0 }?.toString() ?: "") }
    var agencyFeeText by remember { mutableStateOf(existingRecord?.agencyFeeValue?.takeIf { it > 0.0 }?.toString() ?: "") }
    var agencyFeeType by remember { mutableStateOf(existingRecord?.agencyFeeType ?: FeeType.PERCENT) }
    var taxMode by remember { mutableStateOf(existingRecord?.taxMode ?: TaxMode.DAILY_WORKER) }
    var customTaxRateText by remember { mutableStateOf(existingRecord?.customTaxRatePercent?.takeIf { it > 0.0 }?.toString() ?: "") }
    var dailyWorkerLocalTax by remember { mutableStateOf(existingRecord?.dailyWorkerIncludeLocalTax ?: true) }
    var insuranceComponents by remember { mutableStateOf(existingRecord?.insuranceComponents ?: FourMajorInsuranceSelection()) }
    var nightEnabled by remember { mutableStateOf(existingRecord?.allowance?.nightAllowanceEnabled ?: false) }
    var overtimeEnabled by remember { mutableStateOf(existingRecord?.allowance?.overtimeAllowanceEnabled ?: false) }
    var holidayEnabled by remember { mutableStateOf(existingRecord?.allowance?.holidayAllowanceEnabled ?: false) }
    var saveAsTemplate by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var pickTimeMode by remember { mutableStateOf<String?>(null) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val draftRecord = (existingRecord ?: WorkRecord(
        id = "rec_${UUID.randomUUID()}",
        title = "단기 근무",
        kind = JobKind.SHORT_TERM,
        date = dateIso,
        startMinute = startMin,
        endMinute = endMin,
        isScheduledOverride = true
    )).copy(
        title = title.trim().ifBlank { "단기 근무" },
        emoji = iconKey,
        colorHex = colorHex,
        date = dateIso,
        startMinute = startMin,
        endMinute = endMin,
        overtimeMinutes = overtimeMinText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        lateMinutes = lateMinText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        status = status,
        payType = payType,
        unitAmount = unitAmountText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        breakMinutes = breakMinText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        breakPayType = breakPayType,
        transportExpense = transportText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        mealExpense = mealText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        employerNonTaxableAllowance = nonTaxableText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        siteBonus = siteBonusText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        extraDeduction = extraDeductionText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        agencyFeeValue = agencyFeeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        agencyFeeType = agencyFeeType,
        taxMode = taxMode,
        customTaxRatePercent = customTaxRateText.toDoubleOrNull()?.coerceIn(0.0, 99.0) ?: 0.0,
        dailyWorkerIncludeLocalTax = dailyWorkerLocalTax,
        insuranceComponents = insuranceComponents,
        allowance = (existingRecord?.allowance ?: AllowanceSettings()).copy(
            nightAllowanceEnabled = nightEnabled,
            overtimeAllowanceEnabled = overtimeEnabled,
            holidayAllowanceEnabled = holidayEnabled
        ),
        paymentStatus = paymentStatus,
        isPinned = isPinned,
        tags = tagsText.split(Regex("""[\s,]+""")).map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct(),
        memo = memo.trim()
    )
    val preview = PayrollCalculator.calculateShiftFinancials(draftRecord)
    val overlapConflicts = remember(allState, draftRecord.date, draftRecord.startMinute, draftRecord.endMinute, draftRecord.overtimeMinutes, draftRecord.lateMinutes, draftRecord.status) {
        if (allState.jobs.isEmpty() && allState.records.isEmpty()) emptyList()
        else ShiftConflictDetector.findConflictsForRecord(allState, draftRecord)
    }

    IrisLargeTitleScaffold(
        title = if (isEditing) "근무 기록 수정" else "단기 근무 등록",
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) },
        imeAwareBottomBar = true,
        actions = {
            if (isEditing && onDelete != null) {
                IrisIconButton(
                    icon = IrisIcons.Trash,
                    onClick = { showDeleteConfirm = true },
                    contentDescription = "삭제",
                    tint = colors.destructive
                )
            }
        },
        bottomBar = {
            IrisPrimaryButton(
                text = if (isEditing) "수정 저장" else "단기 근무 저장",
                color = if (isEditing) colors.accent else semantic.successButton,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val tpl = if (saveAsTemplate && !isEditing) {
                        ShortTermTemplate(
                            id = "tpl_${UUID.randomUUID()}",
                            name = draftRecord.title,
                            emoji = iconKey,
                            colorHex = colorHex,
                            startMinute = startMin,
                            endMinute = endMin,
                            payType = payType,
                            unitAmount = draftRecord.unitAmount,
                            breakMinutes = draftRecord.breakMinutes,
                            breakPayType = breakPayType,
                            transportExpense = draftRecord.transportExpense,
                            mealExpense = draftRecord.mealExpense,
                            employerNonTaxableAllowance = draftRecord.employerNonTaxableAllowance,
                            siteBonus = draftRecord.siteBonus,
                            extraDeduction = draftRecord.extraDeduction,
                            agencyFeeValue = draftRecord.agencyFeeValue,
                            agencyFeeType = draftRecord.agencyFeeType,
                            taxMode = taxMode,
                            customTaxRatePercent = draftRecord.customTaxRatePercent,
                            dailyWorkerIncludeLocalTax = draftRecord.dailyWorkerIncludeLocalTax,
                            insuranceComponents = draftRecord.insuranceComponents,
                            allowance = draftRecord.allowance,
                            memo = draftRecord.memo
                        )
                    } else null
                    onSave(draftRecord, tpl)
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "st_large_title") { LargeTitle() }

            // Live net pay preview (Tier 1 Hero)
            item(key = "st_preview") {
                AlbaHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    accentColor = colors.accent,
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            IrisText("예상 실수령액", style = IrisTheme.typography.caption, color = colors.contentSecondary)
                            OdometerText(PayrollCalculator.formatWon(preview.netPay), IrisTheme.typography.title, colors.accentText)
                        }
                        IrisText(
                            PayrollCalculator.formatDurationKorean(preview.paidWorkMinutes),
                            style = IrisTheme.typography.headline.tnum(),
                            color = colors.accentText
                        )
                    }
                }
            }

            // Preset chips
            if (!isEditing && templates.isNotEmpty()) {
                item(key = "st_presets") {
                    IrisChipRow(contentPadding = PaddingValues(horizontal = 16.dp)) {
                        items(templates, key = { it.id }) { tpl ->
                            IrisChip(
                                text = tpl.name,
                                selected = title == tpl.name,
                                onClick = {
                                    title = tpl.name
                                    iconKey = tpl.emoji.ifBlank { "store" }
                                    colorHex = tpl.colorHex
                                    startMin = tpl.startMinute
                                    endMin = tpl.endMinute
                                    payType = tpl.payType
                                    unitAmountText = tpl.unitAmount.toString()
                                    breakMinText = tpl.breakMinutes.toString()
                                    breakPayType = tpl.breakPayType
                                    transportText = tpl.transportExpense.takeIf { it > 0 }?.toString() ?: ""
                                    mealText = tpl.mealExpense.takeIf { it > 0 }?.toString() ?: ""
                                    nonTaxableText = tpl.employerNonTaxableAllowance.takeIf { it > 0 }?.toString() ?: ""
                                    siteBonusText = tpl.siteBonus.takeIf { it > 0 }?.toString() ?: ""
                                    extraDeductionText = tpl.extraDeduction.takeIf { it > 0 }?.toString() ?: ""
                                    agencyFeeText = tpl.agencyFeeValue.takeIf { it > 0.0 }?.toString() ?: ""
                                    agencyFeeType = tpl.agencyFeeType
                                    taxMode = tpl.taxMode
                                    customTaxRateText = tpl.customTaxRatePercent.takeIf { it > 0.0 }?.toString() ?: ""
                                    dailyWorkerLocalTax = tpl.dailyWorkerIncludeLocalTax
                                    insuranceComponents = tpl.insuranceComponents
                                    nightEnabled = tpl.allowance.nightAllowanceEnabled
                                    overtimeEnabled = tpl.allowance.overtimeAllowanceEnabled
                                    holidayEnabled = tpl.allowance.holidayAllowanceEnabled
                                    if (tpl.memo.isNotBlank()) memo = tpl.memo
                                }
                            )
                        }
                    }
                }
            }

            item(key = "st_basic") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisTextField(title, { title = it }, placeholder = "근무지 / 현장 이름", label = "근무지")
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(AlbaIcons.WorkplaceCatalog, key = { it.id }, contentType = { "workplace_icon" }) { spec ->
                                val sel = iconKey == spec.id
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.95f,
                                            haptic = IrisHaptic.Selection,
                                            onClick = { iconKey = spec.id }
                                        )
                                        .background(if (sel) Color(colorHex) else colors.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val selectedTint = if (Color(colorHex).luminance() > 0.36f) Color(0xFF141222) else Color.White
                                    IrisIcon(
                                        spec.icon,
                                        spec.label,
                                        tint = if (sel) selectedTint else colors.contentSecondary,
                                        size = 20.dp
                                    )
                                }
                            }
                            item {
                                val selectedColorName = JobAccentPalette.firstOrNull { it.second == colorHex }?.first ?: "사용자 지정"
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics { contentDescription = "근무지 색상 선택 ($selectedColorName)" }
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.95f,
                                            haptic = IrisHaptic.Selection,
                                            onClick = { showColorPicker = true }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(Color(colorHex), AlbaIris.shapes.xs)
                                    )
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisSecondaryButton(
                                text = dateIso,
                                onClick = { showDatePicker = true },
                                compact = true,
                                modifier = Modifier.weight(1.25f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            )
                            IrisSecondaryButton(
                                text = PayrollCalculator.formatMinutes(startMin),
                                onClick = { pickTimeMode = "start" },
                                compact = true,
                                modifier = Modifier.weight(0.8f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            )
                            IrisSecondaryButton(
                                text = PayrollCalculator.formatMinutes(endMin),
                                onClick = { pickTimeMode = "end" },
                                compact = true,
                                modifier = Modifier.weight(0.8f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisTextField(overtimeMinText, { overtimeMinText = it.filter(Char::isDigit).take(3) }, placeholder = "0", label = "연장 (분)", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            IrisTextField(lateMinText, { lateMinText = it.filter(Char::isDigit).take(3) }, placeholder = "0", label = "지각 차감 (분)", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(ShiftStatus.entries, key = { it.name }) { st ->
                                IrisChip(st.label, status == st, { status = st })
                            }
                        }
                        ShiftOverlapWarningBanner(conflicts = overlapConflicts)
                    }
                }
            }

            item(key = "st_pay") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisSegmentedTabs(
                            options = listOf("시급", "일당", "건당"),
                            selectedIndex = payType.ordinal,
                            onSelectedChange = { payType = PayType.entries[it] }
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisTextField(
                                value = unitAmountText,
                                onValueChange = { unitAmountText = it.filter(Char::isDigit).take(7) },
                                placeholder = "금액",
                                label = "${payType.label} (원)",
                                textStyle = IrisTheme.typography.body.tnum(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            IrisTextField(
                                value = breakMinText,
                                onValueChange = { breakMinText = it.filter(Char::isDigit).take(3) },
                                placeholder = "0",
                                label = "휴게 (분)",
                                textStyle = IrisTheme.typography.body.tnum(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        IrisSegmentedTabs(
                            options = listOf("무급 휴게", "유급 휴게"),
                            selectedIndex = if (breakPayType == BreakPayType.UNPAID) 0 else 1,
                            onSelectedChange = { breakPayType = if (it == 0) BreakPayType.UNPAID else BreakPayType.PAID }
                        )
                        IrisSegmentedTabs(
                            options = listOf("입금 대기", "입금 완료"),
                            selectedIndex = if (paymentStatus == PaymentStatus.UNPAID) 0 else 1,
                            onSelectedChange = { paymentStatus = if (it == 0) PaymentStatus.UNPAID else PaymentStatus.PAID }
                        )
                    }
                }
            }

            item(key = "st_extras") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisText("수당 · 경비 · 추가 공제", style = IrisTheme.typography.headline, color = colors.content)
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            item { IrisChip("야간 1.5x", nightEnabled, { nightEnabled = !nightEnabled }) }
                            item { IrisChip("연장 1.5x", overtimeEnabled, { overtimeEnabled = !overtimeEnabled }) }
                            item { IrisChip("휴일 1.5x", holidayEnabled, { holidayEnabled = !holidayEnabled }) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisTextField(transportText, { transportText = it.filter(Char::isDigit).take(7) }, placeholder = "0", label = "교통비", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            IrisTextField(mealText, { mealText = it.filter(Char::isDigit).take(7) }, placeholder = "0", label = "식비", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisTextField(siteBonusText, { siteBonusText = it.filter(Char::isDigit).take(7) }, placeholder = "0", label = "지원금/보너스", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            IrisTextField(extraDeductionText, { extraDeductionText = it.filter(Char::isDigit).take(7) }, placeholder = "0", label = "추가 공제/가불", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        IrisTextField(
                            value = nonTaxableText,
                            onValueChange = { nonTaxableText = it.filter(Char::isDigit).take(7) },
                            placeholder = "0",
                            label = "비과세 식대·교통비 (지급, 과세 제외)",
                            textStyle = IrisTheme.typography.body.tnum(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisTextField(
                                value = agencyFeeText,
                                onValueChange = { agencyFeeText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                                placeholder = "0",
                                label = "소개수수료 (${agencyFeeType.label})",
                                textStyle = IrisTheme.typography.body.tnum(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            IrisSegmentedTabs(
                                options = listOf("%", "원"),
                                selectedIndex = if (agencyFeeType == FeeType.PERCENT) 0 else 1,
                                onSelectedChange = { agencyFeeType = if (it == 0) FeeType.PERCENT else FeeType.FIXED },
                                modifier = Modifier.weight(0.65f)
                            )
                        }
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(TaxMode.entries, key = { it.name }) { mode ->
                                IrisChip(mode.shortLabel, taxMode == mode, { taxMode = mode })
                            }
                        }
                        TaxParityDetailsSection(
                            taxMode = taxMode,
                            customTaxRateText = customTaxRateText,
                            onCustomTaxRateChange = { customTaxRateText = it },
                            dailyWorkerIncludeLocalTax = dailyWorkerLocalTax,
                            onDailyWorkerLocalTaxChange = { dailyWorkerLocalTax = it },
                            insuranceComponents = insuranceComponents,
                            onInsuranceComponentsChange = { insuranceComponents = it }
                        )
                    }
                }
            }

            item(key = "st_memo") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisTextField(tagsText, { tagsText = it }, placeholder = "#대타 #주말 #급행", label = "태그")
                        IrisTextField(memo, { memo = it }, placeholder = "메모 입력", label = "메모", singleLine = false, maxLines = 3)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = AlbaIris.spacing.xxs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText("기록 목록 상단에 고정", style = IrisTheme.typography.body, color = colors.content)
                            IrisSwitch(isPinned, { isPinned = it })
                        }
                        if (!isEditing) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                IrisText("단기 템플릿으로 저장", style = IrisTheme.typography.body, color = colors.content)
                                IrisSwitch(saveAsTemplate, { saveAsTemplate = it })
                            }
                        }
                    }
                }
            }
        }
    }

    AlbaDatePickerDialog(
        visible = showDatePicker,
        title = "근무 날짜 선택",
        initialDate = PayrollCalculator.parseDate(dateIso),
        onDismiss = { showDatePicker = false },
        onConfirm = {
            dateIso = PayrollCalculator.formatDate(it)
            showDatePicker = false
        }
    )

    AlbaTimePickerDialog(
        visible = pickTimeMode != null,
        title = if (pickTimeMode == "start") "출근 시각" else "퇴근 시각",
        initialMinuteOfDay = if (pickTimeMode == "start") startMin else endMin,
        onDismiss = { pickTimeMode = null },
        onConfirm = {
            if (pickTimeMode == "start") startMin = it else endMin = it
            pickTimeMode = null
        }
    )

    AlbaColorPickerDialog(
        visible = showColorPicker,
        title = "근무지 색상 선택",
        initialColorHex = colorHex,
        onDismiss = { showColorPicker = false },
        onSelect = { colorHex = it }
    )

    IrisDialog(
        visible = showDeleteConfirm,
        onDismissRequest = { showDeleteConfirm = false },
        title = "근무 기록 삭제",
        message = "${draftRecord.title} 기록을 삭제할까요?",
        confirmText = "삭제",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            existingRecord?.let { onDelete?.invoke(it.id) }
        }
    )
}
