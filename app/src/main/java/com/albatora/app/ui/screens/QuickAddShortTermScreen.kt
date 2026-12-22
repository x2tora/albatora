package com.albatora.app.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.FeeType
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TaxMode
import com.albatora.app.model.UserPersona
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraColorPickerDialog
import com.albatora.app.ui.ds.ToraConfirmDialog
import com.albatora.app.ui.ds.ToraDatePickerDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraSwitch
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.ToraTimePickerDialog
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.time.LocalDate
import java.util.UUID

@Composable
fun QuickAddShortTermScreen(
    existingRecord: WorkRecord?,
    initialDateIso: String?,
    templates: List<ShortTermTemplate>,
    defaultMinWage: Long,
    userPersona: UserPersona = UserPersona.MULTI_JOB,
    onBack: () -> Unit,
    onSave: (WorkRecord, ShortTermTemplate?) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onNotify: (String) -> Unit = {}
) {
    val colors = ToraTheme.colors
    val isEditing = existingRecord != null

    var title by remember { mutableStateOf(existingRecord?.title ?: "") }
    var iconKey by remember { mutableStateOf(existingRecord?.emoji?.ifBlank { "store" } ?: "store") }
    var colorHex by remember { mutableLongStateOf(existingRecord?.colorHex ?: 0xFF059669L) }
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
    var siteBonusText by remember { mutableStateOf(existingRecord?.siteBonus?.takeIf { it > 0 }?.toString() ?: "") }
    var extraDeductionText by remember { mutableStateOf(existingRecord?.extraDeduction?.takeIf { it > 0 }?.toString() ?: "") }
    var taxMode by remember { mutableStateOf(existingRecord?.taxMode ?: TaxMode.DAILY_WORKER) }
    var nightEnabled by remember { mutableStateOf(existingRecord?.allowance?.nightAllowanceEnabled ?: false) }
    var overtimeEnabled by remember { mutableStateOf(existingRecord?.allowance?.overtimeAllowanceEnabled ?: false) }
    var holidayEnabled by remember { mutableStateOf(existingRecord?.allowance?.holidayAllowanceEnabled ?: false) }
    var saveAsTemplate by remember { mutableStateOf(false) }

    var showDatePicker by remember { mutableStateOf(false) }
    var pickTimeMode by remember { mutableStateOf<String?>(null) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val draftRecord = WorkRecord(
        id = existingRecord?.id ?: "rec_${UUID.randomUUID()}",
        jobId = existingRecord?.jobId,
        title = title.trim().ifBlank { "단기 근무" },
        emoji = iconKey,
        kind = existingRecord?.kind ?: JobKind.SHORT_TERM,
        colorHex = colorHex,
        date = dateIso,
        startMinute = startMin,
        endMinute = endMin,
        status = status,
        payType = payType,
        unitAmount = unitAmountText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        breakMinutes = breakMinText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
        breakPayType = breakPayType,
        transportExpense = transportText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        mealExpense = mealText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        siteBonus = siteBonusText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        extraDeduction = extraDeductionText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        agencyFeeValue = existingRecord?.agencyFeeValue ?: 0.0,
        agencyFeeType = existingRecord?.agencyFeeType ?: FeeType.PERCENT,
        taxMode = taxMode,
        allowance = AllowanceSettings(nightEnabled, overtimeEnabled, holidayEnabled),
        paymentStatus = paymentStatus,
        isScheduledOverride = existingRecord?.isScheduledOverride ?: true,
        isPinned = isPinned,
        tags = tagsText.split(Regex("""[\s,]+""")).map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct(),
        memo = memo.trim()
    )
    val preview = PayrollCalculator.calculateShiftFinancials(draftRecord)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = if (isEditing) "근무 기록 수정" else "단기 근무 등록",
            collapseFraction = 1f,
            navigationIcon = {
                ToraIconButton(ToraIcons.Back, "뒤로", onBack, size = 44.dp)
            },
            actions = {
                if (isEditing && onDelete != null) {
                    ToraIconButton(ToraIcons.Trash, "삭제", { showDeleteConfirm = true }, tint = colors.danger, size = 44.dp)
                }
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
            // Live net pay preview
            item {
                ToraCard(
                    backgroundColor = colors.brandSoft,
                    borderColor = colors.brand.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            BasicText("예상 실수령액", style = ToraTheme.typography.caption.copy(color = colors.onBrandSoft))
                            OdometerText(PayrollCalculator.formatWon(preview.netPay), ToraTheme.typography.title1, colors.onBrandSoft)
                        }
                        BasicText(
                            PayrollCalculator.formatDurationKorean(preview.paidWorkMinutes),
                            style = ToraTheme.typography.headline.copy(color = colors.onBrandSoft).tnum()
                        )
                    }
                }
            }

            // Preset chips
            if (!isEditing && templates.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(templates) { tpl ->
                            ToraChip(
                                label = tpl.name,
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
                                    siteBonusText = tpl.siteBonus.takeIf { it > 0 }?.toString() ?: ""
                                    taxMode = tpl.taxMode
                                }
                            )
                        }
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToraTextField(title, { title = it }, "근무지 / 현장 이름", label = "근무지")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ToraIcons.WorkplaceCatalog) { spec ->
                                val sel = iconKey == spec.id
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (sel) Color(colorHex).copy(alpha = 0.16f) else colors.surfaceSecondary)
                                        .border(1.dp, if (sel) Color(colorHex) else colors.border, RoundedCornerShape(11.dp))
                                        .clickable { iconKey = spec.id },
                                    contentAlignment = Alignment.Center
                                ) {
                                    ToraDuotoneIcon(spec, if (sel) Color(colorHex) else colors.textSecondary, size = 20.dp)
                                }
                            }
                            item {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(colorHex))
                                        .clickable { showColorPicker = true }
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToraButton(dateIso, { showDatePicker = true }, style = ToraButtonStyle.SECONDARY, height = 42.dp, modifier = Modifier.weight(1.1f))
                            ToraButton(PayrollCalculator.formatMinutes(startMin), { pickTimeMode = "start" }, style = ToraButtonStyle.SECONDARY, height = 42.dp, modifier = Modifier.weight(0.8f))
                            ToraButton(PayrollCalculator.formatMinutes(endMin), { pickTimeMode = "end" }, style = ToraButtonStyle.SECONDARY, height = 42.dp, modifier = Modifier.weight(0.8f))
                        }
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToraSegmentedControl(
                            options = listOf("시급", "일급", "건당"),
                            selectedIndex = payType.ordinal,
                            onSelect = { payType = PayType.entries[it] }
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToraTextField(
                                value = unitAmountText,
                                onValueChange = { unitAmountText = it.filter(Char::isDigit).take(7) },
                                placeholder = "금액",
                                label = "${payType.label} (원)",
                                useTnum = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            ToraTextField(
                                value = breakMinText,
                                onValueChange = { breakMinText = it.filter(Char::isDigit).take(3) },
                                placeholder = "0",
                                label = "휴게 (분)",
                                useTnum = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        ToraSegmentedControl(
                            options = listOf("무급 휴게", "유급 휴게"),
                            selectedIndex = if (breakPayType == BreakPayType.UNPAID) 0 else 1,
                            onSelect = { breakPayType = if (it == 0) BreakPayType.UNPAID else BreakPayType.PAID }
                        )
                        ToraSegmentedControl(
                            options = listOf("입금 대기", "입금 완료"),
                            selectedIndex = if (paymentStatus == PaymentStatus.UNPAID) 0 else 1,
                            onSelect = { paymentStatus = if (it == 0) PaymentStatus.UNPAID else PaymentStatus.PAID }
                        )
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText("수당 · 경비 · 추가 공제", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { ToraChip("야간 1.5x", nightEnabled, { nightEnabled = !nightEnabled }) }
                            item { ToraChip("연장 1.5x", overtimeEnabled, { overtimeEnabled = !overtimeEnabled }) }
                            item { ToraChip("휴일 1.5x", holidayEnabled, { holidayEnabled = !holidayEnabled }) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToraTextField(transportText, { transportText = it.filter(Char::isDigit).take(7) }, "0", label = "교통비", useTnum = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            ToraTextField(mealText, { mealText = it.filter(Char::isDigit).take(7) }, "0", label = "식비", useTnum = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToraTextField(siteBonusText, { siteBonusText = it.filter(Char::isDigit).take(7) }, "0", label = "지원금/보너스", useTnum = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            ToraTextField(extraDeductionText, { extraDeductionText = it.filter(Char::isDigit).take(7) }, "0", label = "추가 공제/가불", useTnum = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(TaxMode.NONE, TaxMode.FREELANCE_3_3, TaxMode.DAILY_WORKER, TaxMode.INSURANCE_4)) { mode ->
                                ToraChip(mode.shortLabel, taxMode == mode, { taxMode = mode })
                            }
                        }
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToraTextField(tagsText, { tagsText = it }, "#대타 #주말 #급행", label = "태그")
                        ToraTextField(memo, { memo = it }, "메모 입력", label = "메모", singleLine = false, maxLines = 3)
                        ToraDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            BasicText("홈 상단에 고정", style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary))
                            ToraSwitch(isPinned, { isPinned = it })
                        }
                        if (!isEditing) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                BasicText("프리셋 템플릿으로도 저장", style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary))
                                ToraSwitch(saveAsTemplate, { saveAsTemplate = it })
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .navigationBarsPadding()
        ) {
            ToraDivider()
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                ToraButton(
                    text = if (isEditing) "수정 저장" else "근무 저장",
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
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
                                siteBonus = draftRecord.siteBonus,
                                taxMode = taxMode
                            )
                        } else null
                        onSave(draftRecord, tpl)
                    }
                )
            }
        }
    }

    ToraDatePickerDialog(
        show = showDatePicker,
        title = "근무 날짜 선택",
        initialDate = PayrollCalculator.parseDate(dateIso),
        onDismiss = { showDatePicker = false },
        onConfirm = {
            dateIso = PayrollCalculator.formatDate(it)
            showDatePicker = false
        }
    )

    ToraTimePickerDialog(
        show = pickTimeMode != null,
        title = if (pickTimeMode == "start") "출근 시각" else "퇴근 시각",
        initialMinuteOfDay = if (pickTimeMode == "start") startMin else endMin,
        onDismiss = { pickTimeMode = null },
        onConfirm = {
            if (pickTimeMode == "start") startMin = it else endMin = it
            pickTimeMode = null
        }
    )

    ToraColorPickerDialog(
        show = showColorPicker,
        title = "근무지 색상 선택",
        initialColorHex = colorHex,
        onDismiss = { showColorPicker = false },
        onSelect = { colorHex = it }
    )

    ToraConfirmDialog(
        show = showDeleteConfirm,
        title = "근무 기록 삭제",
        summary = "${draftRecord.title} 기록을 삭제할까요?",
        confirmText = "삭제",
        isDestructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            showDeleteConfirm = false
            existingRecord?.let { onDelete?.invoke(it.id) }
        }
    )
}
