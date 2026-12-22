package com.albatora.app.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.BuildConfig
import com.albatora.app.data.AutoBackupManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.LocalSnapshotMeta
import com.albatora.app.model.ThemeOption
import com.albatora.app.model.UserPersona
import com.albatora.app.service.AutoDndController
import com.albatora.app.service.BatteryOptimizationHelper
import com.albatora.app.service.LiveUpdateNotificationHelper
import com.albatora.app.ui.components.AppUpdateUiState
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraConfirmDialog
import com.albatora.app.ui.ds.ToraDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIconSpec
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSectionHeader
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraSwitch
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Composable
fun MoreSettingsScreen(
    state: AlbaToraDataState,
    updateUiState: AppUpdateUiState,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeOption) -> Unit,
    onUpdateAmoledBlack: (Boolean) -> Unit,
    onUpdateWideDualLayout: (Boolean) -> Unit,
    onUpdateOngoingNotification: (Boolean) -> Unit,
    onUpdateAutoDnd: (Boolean) -> Unit,
    onUpdatePreShiftReminder: (Boolean) -> Unit,
    onUpdatePreShiftReminderMinutes: (Int) -> Unit,
    onUpdatePostShiftReminder: (Boolean) -> Unit,
    onUpdatePaydayReminder: (Boolean) -> Unit,
    onUpdateDefaultMinWage: (Long) -> Unit,
    onUpdateUserPersona: (UserPersona) -> Unit,
    onReopenOnboarding: () -> Unit,
    onOpenWidgetStudio: () -> Unit,
    onListLocalSnapshots: () -> List<LocalSnapshotMeta>,
    onCreateLocalSnapshot: () -> Unit,
    onRestoreLocalSnapshot: (Long) -> Unit,
    onExportJson: () -> String,
    onPreviewBackupJson: (String) -> Result<AlbaToraDataState>,
    onImportJson: (String) -> Result<Unit>,
    onMergeJson: (String) -> Result<Unit>,
    onUpdateAutoBackupTreeUri: (String?) -> Unit,
    onRunAutoBackupNow: () -> Result<String>,
    onResetAllData: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    val context = LocalContext.current
    var showMinWageDialog by remember { mutableStateOf(false) }
    var showPersonaDialog by remember { mutableStateOf(false) }
    var showSnapshotDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var pendingImportBackup by remember { mutableStateOf<Pair<String, AlbaToraDataState>?>(null) }
    var snapshots by remember { mutableStateOf<List<LocalSnapshotMeta>>(emptyList()) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportJson().toByteArray(Charsets.UTF_8))
                } ?: error("파일 쓰기 실패")
            }.onSuccess { onNotify("JSON 백업을 저장했습니다") }
                .onFailure { onNotify("백업 저장 실패") }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("파일 읽기 실패")
            }.onSuccess { raw ->
                onPreviewBackupJson(raw)
                    .onSuccess { parsed -> pendingImportBackup = raw to parsed }
                    .onFailure { onNotify("올바른 알바토라 JSON 백업이 아닙니다") }
            }.onFailure { onNotify("백업 파일 열기 실패") }
        }
    }

    val backupTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            AutoBackupManager.persistTreePermission(context, treeUri)
            onUpdateAutoBackupTreeUri(treeUri.toString())
            onRunAutoBackupNow()
                .onSuccess { onNotify("SAF 자동 백업 폴더 연결 완료: $it") }
                .onFailure { onNotify("SAF 자동 백업 폴더 연결됨") }
        }
    }

    val hasDndAccess = AutoDndController.hasPolicyAccess(context)
    val hasBatteryExemption = BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "설정",
            collapseFraction = 1f,
            navigationIcon = {
                ToraIconButton(ToraIcons.Back, "뒤로", onBack, size = 44.dp)
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .elasticOverscroll(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Theme & Display (Light / Dark / System + AMOLED Pure Black)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraSectionHeader("화면 · 테마")
                    ToraCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ToraSegmentedControl(
                                options = listOf("시스템", "라이트", "다크"),
                                selectedIndex = when (state.settings.themeOption) {
                                    ThemeOption.SYSTEM -> 0
                                    ThemeOption.LIGHT -> 1
                                    ThemeOption.DARK -> 2
                                },
                                onSelect = { idx ->
                                    onUpdateTheme(
                                        when (idx) {
                                            0 -> ThemeOption.SYSTEM
                                            1 -> ThemeOption.LIGHT
                                            else -> ThemeOption.DARK
                                        }
                                    )
                                }
                            )
                            ToraDivider()
                            SettingsSwitchRow(
                                icon = ToraIcons.Moon,
                                tint = colors.textPrimary,
                                title = "AMOLED 순수 블랙",
                                subtitle = "다크 모드에서 #000000 순수 블랙 캔버스 사용",
                                checked = state.settings.amoledBlackEnabled,
                                onCheckedChange = onUpdateAmoledBlack
                            )
                            ToraDivider()
                            SettingsSwitchRow(
                                icon = ToraIcons.Layers,
                                tint = colors.brand,
                                title = "태블릿 2열 레이아웃",
                                subtitle = "600dp 이상 넓은 화면에서 2열 배치",
                                checked = state.settings.wideDualLayoutEnabled,
                                onCheckedChange = onUpdateWideDualLayout
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Widget,
                                tint = Color(0xFF0891B2),
                                title = "위젯 스튜디오",
                                subtitle = "${state.settings.widgetConfig.themeStyle.label} · 투명도 ${state.settings.widgetConfig.opacity.label}",
                                onClick = onOpenWidgetStudio
                            )
                        }
                    }
                }
            }

            // Notifications & Automation
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraSectionHeader("알림 · 자동화")
                    ToraCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsSwitchRow(
                                icon = ToraIcons.Clock,
                                tint = colors.brand,
                                title = "상단바 실시간 수익 알림",
                                subtitle = "근무 중 실시간 누적 금액 및 휴게/퇴근 제어",
                                checked = state.settings.ongoingNotificationEnabled,
                                onCheckedChange = onUpdateOngoingNotification
                            )
                            if (Build.VERSION.SDK_INT >= 36) {
                                val canPromoted = LiveUpdateNotificationHelper.canPostPromoted(context)
                                ToraDivider()
                                SettingsArrowRow(
                                    icon = ToraIcons.Bell,
                                    tint = if (canPromoted) colors.success else colors.warning,
                                    title = "Live Updates 상태바 칩",
                                    subtitle = if (canPromoted) "상태바 칩 · Now Bar 승격 허용됨" else "시스템 설정에서 승격 허용 필요",
                                    onClick = { LiveUpdateNotificationHelper.openPromotionSettings(context) }
                                )
                            }
                            ToraDivider()
                            SettingsSwitchRow(
                                icon = ToraIcons.Bell,
                                tint = Color(0xFF4F46E5),
                                title = "알바 중 자동 방해금지",
                                subtitle = if (hasDndAccess) "근무 시작 시 자동 방해금지 전환" else "권한 허용 필요",
                                checked = state.settings.autoDndEnabled && hasDndAccess,
                                onCheckedChange = { enabled ->
                                    if (enabled && !hasDndAccess) {
                                        AutoDndController.openPolicyAccessSettings(context)
                                    } else {
                                        onUpdateAutoDnd(enabled)
                                    }
                                }
                            )
                            ToraDivider()
                            SettingsSwitchRow(
                                icon = ToraIcons.Calendar,
                                tint = Color(0xFF059669),
                                title = "출근 전 스마트 알림",
                                subtitle = "예정 근무 ${state.settings.preShiftReminderMinutes}분 전 알림",
                                checked = state.settings.preShiftReminderEnabled,
                                onCheckedChange = onUpdatePreShiftReminder
                            )
                            ToraDivider()
                            SettingsSwitchRow(
                                icon = ToraIcons.CheckCircle,
                                tint = Color(0xFF0891B2),
                                title = "퇴근 후 기록 확정 알림",
                                subtitle = "예정 퇴근 15분 뒤 원탭 정상 근무 확정",
                                checked = state.settings.postShiftReminderEnabled,
                                onCheckedChange = onUpdatePostShiftReminder
                            )
                            ToraDivider()
                            SettingsSwitchRow(
                                icon = ToraIcons.Wallet,
                                tint = Color(0xFFD97706),
                                title = "월급날 입금 확인 알림",
                                subtitle = "월급날 오전 10시 입금 확인 안내",
                                checked = state.settings.paydayReminderEnabled,
                                onCheckedChange = onUpdatePaydayReminder
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.AlertTriangle,
                                tint = if (hasBatteryExemption) colors.success else colors.warning,
                                title = "백그라운드 실행 예외",
                                subtitle = if (hasBatteryExemption) "허용됨" else "배터리 최적화 제외 권장",
                                onClick = { BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context) }
                            )
                        }
                    }
                }
            }

            // Work Preferences
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraSectionHeader("급여 · 근무 설정")
                    ToraCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsArrowRow(
                                icon = ToraIcons.Wallet,
                                tint = colors.success,
                                title = "기본 최저시급 설정",
                                subtitle = PayrollCalculator.formatWon(state.settings.defaultMinWage),
                                onClick = { showMinWageDialog = true }
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Store,
                                tint = colors.brand,
                                title = "근무 스타일 (페르소나)",
                                subtitle = state.settings.userPersona.label,
                                onClick = { showPersonaDialog = true }
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Play,
                                tint = colors.textSecondary,
                                title = "초기 온보딩 다시 보기",
                                subtitle = "근무 스타일 설정 마법사 열기",
                                onClick = onReopenOnboarding
                            )
                        }
                    }
                }
            }

            // ACID SQLite Data & 7-Slot Local Snapshots
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraSectionHeader("데이터 · SQLite 로컬 스냅샷")
                    ToraCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsArrowRow(
                                icon = ToraIcons.Backup,
                                tint = colors.brand,
                                title = "자동 로컬 스냅샷 (최근 7개)",
                                subtitle = "SQLite 트랜잭션 기반 시점 복원 · 수동 저장",
                                onClick = {
                                    snapshots = onListLocalSnapshots()
                                    showSnapshotDialog = true
                                }
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Download,
                                tint = colors.success,
                                title = "JSON 백업 내보내기",
                                subtitle = "전체 데이터를 JSON 파일로 저장",
                                onClick = {
                                    val today = PayrollCalculator.formatDate(LocalDate.now()).replace("-", "")
                                    exportFileLauncher.launch("albatora-backup-$today.json")
                                }
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Paste,
                                tint = Color(0xFF0891B2),
                                title = "JSON 백업 가져오기",
                                subtitle = "병합 또는 덮어쓰기 복원 선택",
                                onClick = {
                                    importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Archive,
                                tint = Color(0xFF7C3AED),
                                title = "SAF 자동 백업 폴더",
                                subtitle = if (state.settings.autoBackupTreeUri != null) "연결됨 (최대 7개 회전 보관)" else "폴더 선택하여 안전 보관",
                                onClick = { backupTreeLauncher.launch(null) }
                            )
                            if (state.settings.autoBackupTreeUri != null) {
                                ToraDivider()
                                SettingsArrowRow(
                                    icon = ToraIcons.CheckCircle,
                                    tint = colors.success,
                                    title = "지금 SAF 백업 실행",
                                    subtitle = "연결된 폴더에 즉시 저장",
                                    onClick = {
                                        onRunAutoBackupNow()
                                            .onSuccess { onNotify("백업 완료: $it") }
                                            .onFailure { onNotify("백업 실패") }
                                    }
                                )
                            }
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.Trash,
                                tint = colors.danger,
                                title = "모든 데이터 초기화",
                                subtitle = "초기화 직전 자동 스냅샷이 저장됩니다",
                                onClick = { showResetConfirm = true }
                            )
                        }
                    }
                }
            }

            // App Info & Open-Source Licenses
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraSectionHeader("앱 정보 · 라이선스")
                    ToraCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingsArrowRow(
                                icon = ToraIcons.Download,
                                tint = colors.brand,
                                title = "앱 업데이트 확인",
                                subtitle = updateUiState.lastStatusNote ?: "현재 버전 v${BuildConfig.VERSION_NAME}",
                                onClick = onCheckForUpdate
                            )
                            ToraDivider()
                            SettingsArrowRow(
                                icon = ToraIcons.License,
                                tint = colors.textSecondary,
                                title = "오픈소스 라이선스",
                                subtitle = "Solar Icons · Wanted Sans · ZXing · Jetpack Compose",
                                onClick = { showLicenseDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }

    // Min Wage Dialog
    if (showMinWageDialog) {
        var wageText by remember { mutableStateOf(state.settings.defaultMinWage.toString()) }
        ToraDialog(show = true, title = "기본 최저시급 설정", onDismiss = { showMinWageDialog = false }) {
            ToraTextField(
                value = wageText,
                onValueChange = { wageText = it.filter(Char::isDigit).take(7) },
                placeholder = "10320",
                label = "시급 (원)",
                useTnum = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToraButton("취소", { showMinWageDialog = false }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                ToraButton(
                    text = "저장",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        wageText.toLongOrNull()?.let(onUpdateDefaultMinWage)
                        showMinWageDialog = false
                        onNotify("기본 시급이 저장되었습니다")
                    }
                )
            }
        }
    }

    // Persona Picker Dialog
    if (showPersonaDialog) {
        ToraDialog(show = true, title = "근무 스타일 선택", onDismiss = { showPersonaDialog = false }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                UserPersona.entries.forEach { persona ->
                    val sel = persona == state.settings.userPersona
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) colors.brandSoft else colors.surfaceSecondary)
                            .clickable {
                                onUpdateUserPersona(persona)
                                showPersonaDialog = false
                                onNotify("${persona.label} 스타일로 변경됨")
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(persona.label, style = ToraTheme.typography.headline.copy(color = if (sel) colors.onBrandSoft else colors.textPrimary))
                            BasicText(persona.subtitle, style = ToraTheme.typography.caption.copy(color = colors.textSecondary))
                        }
                        if (sel) ToraDuotoneIcon(ToraIcons.CheckCircle, colors.brand, size = 18.dp)
                    }
                }
            }
            ToraButton("닫기", { showPersonaDialog = false }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.fillMaxWidth())
        }
    }

    // Local 7-slot Snapshot Restore Dialog
    if (showSnapshotDialog) {
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA) }
        ToraDialog(
            show = true,
            title = "로컬 자동 스냅샷 (최대 7개)",
            summary = "원하는 시점을 탭하면 현재 상태를 해당 시점으로 복원합니다.",
            onDismiss = { showSnapshotDialog = false }
        ) {
            if (snapshots.isEmpty()) {
                BasicText(
                    "저장된 스냅샷이 아직 없습니다.",
                    style = ToraTheme.typography.bodySmall.copy(color = colors.textTertiary)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshots.forEach { snap ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceSecondary)
                                .clickable {
                                    showSnapshotDialog = false
                                    onRestoreLocalSnapshot(snap.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                BasicText(snap.reason, style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary))
                                BasicText(
                                    "${fmt.format(Date(snap.createdAtMillis))} · 알바 ${snap.jobCount} / 기록 ${snap.recordCount}",
                                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                )
                            }
                            ToraBadge("복원", colors.brandSoft, colors.onBrandSoft)
                        }
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToraButton(
                    text = "지금 저장",
                    style = ToraButtonStyle.PRIMARY,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onCreateLocalSnapshot()
                        snapshots = onListLocalSnapshots()
                    }
                )
                ToraButton("닫기", { showSnapshotDialog = false }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
            }
        }
    }

    // Open-Source License Dialog (Required: Solar Icons CC BY 4.0 & Wanted Sans SIL OFL 1.1)
    if (showLicenseDialog) {
        ToraDialog(
            show = true,
            title = "오픈소스 라이선스",
            summary = "알바토라 v${BuildConfig.VERSION_NAME} (ToraDS 2.0)에 사용된 오픈소스입니다.",
            onDismiss = { showLicenseDialog = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LicenseRow("Solar Icons (Bold Duotone)", "CC BY 4.0 · 2-layer duotone iconography design inspiration")
                LicenseRow("Wanted Sans", "SIL Open Font License 1.1 · Copyright (c) Wanted Lab")
                LicenseRow("ZXing Core", "Apache License 2.0 · QR code matrix encoder")
                LicenseRow("Jetpack Compose Foundation", "Apache License 2.0 · Android Open Source Project")
            }
            ToraButton("닫기", { showLicenseDialog = false }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.fillMaxWidth())
        }
    }

    // Backup Merge / Replace Dialog
    val importPair = pendingImportBackup
    if (importPair != null) {
        val (rawJson, preview) = importPair
        ToraDialog(
            show = true,
            title = "백업 복원 방식 선택",
            summary = "알바 ${preview.jobs.size}개 · 기록 ${preview.records.size}건 · 프리셋 ${preview.templates.size}개",
            onDismiss = { pendingImportBackup = null }
        ) {
            ToraButton(
                text = "현재 데이터와 병합 (권장)",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    pendingImportBackup = null
                    onMergeJson(rawJson)
                        .onSuccess { onNotify("백업을 병합 복원했습니다") }
                        .onFailure { onNotify("병합 복원 실패") }
                }
            )
            ToraButton(
                text = "덮어쓰고 전체 복원",
                style = ToraButtonStyle.DESTRUCTIVE,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    pendingImportBackup = null
                    onImportJson(rawJson)
                        .onSuccess { onNotify("백업을 덮어쓰기 복원했습니다") }
                        .onFailure { onNotify("복원 실패") }
                }
            )
            ToraButton("취소", { pendingImportBackup = null }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.fillMaxWidth())
        }
    }

    // Reset Confirm
    ToraConfirmDialog(
        show = showResetConfirm,
        title = "전체 데이터 초기화",
        summary = "모든 알바·근무 기록·프리셋·목표가 삭제됩니다. 초기화 직전 상태는 로컬 스냅샷에 자동 백업됩니다.",
        confirmText = "초기화",
        isDestructive = true,
        onDismiss = { showResetConfirm = false },
        onConfirm = {
            onResetAllData()
            showResetConfirm = false
            onNotify("모든 데이터가 초기화되었습니다")
        }
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ToraIconSpec,
    tint: Color,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ToraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            ToraDuotoneIcon(icon, tint, size = 18.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(title, style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
            if (!subtitle.isNullOrBlank()) {
                BasicText(subtitle, style = ToraTheme.typography.caption.copy(color = colors.textSecondary))
            }
        }
        ToraSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsArrowRow(
    icon: ToraIconSpec,
    tint: Color,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    val colors = ToraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            ToraDuotoneIcon(icon, tint, size = 18.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(title, style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
            if (!subtitle.isNullOrBlank()) {
                BasicText(subtitle, style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum())
            }
        }
        ToraDuotoneIcon(ToraIcons.ChevronRight, colors.textTertiary, size = 18.dp)
    }
}

@Composable
private fun LicenseRow(title: String, detail: String) {
    val colors = ToraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceSecondary)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BasicText(title, style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold))
        BasicText(detail, style = ToraTheme.typography.caption.copy(color = colors.textSecondary))
    }
}
