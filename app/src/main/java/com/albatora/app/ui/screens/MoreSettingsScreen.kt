package com.albatora.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaGroupedSurface
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisSwitch
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisInputDialog
import dev.irisui.popups.IrisSingleChoiceDialog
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
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()

    var permissionRefreshTick by remember { mutableIntStateOf(0) }
    var pendingNotificationEnable by remember { mutableStateOf<(() -> Unit)?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingNotificationEnable
        pendingNotificationEnable = null
        permissionRefreshTick++
        if (granted) {
            action?.invoke()
        } else {
            onNotify("알림 권한이 허용되어야 알림을 받을 수 있습니다")
        }
    }

    fun enableWithNotificationPermission(onGranted: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingNotificationEnable = onGranted
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        onGranted()
    }

    var showMinWageDialog by remember { mutableStateOf(false) }
    var minWageInput by remember { mutableStateOf(state.settings.defaultMinWage.toString()) }
    var showPersonaDialog by remember { mutableStateOf(false) }
    var showSnapshotDialog by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var pendingImportBackup by remember { mutableStateOf<Pair<String, AlbaToraDataState>?>(null) }
    var lastImportBackup by remember { mutableStateOf<Pair<String, AlbaToraDataState>?>(null) }
    var snapshots by remember { mutableStateOf<List<LocalSnapshotMeta>>(emptyList()) }

    if (pendingImportBackup != null) {
        lastImportBackup = pendingImportBackup
    }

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
                .onSuccess { onNotify("자동 백업 폴더 연결 완료: $it") }
                .onFailure { onNotify("자동 백업 폴더 연결됨") }
        }
    }

    val hasDndAccess = remember(context, permissionRefreshTick) {
        AutoDndController.hasPolicyAccess(context)
    }
    val hasBatteryExemption = remember(context, permissionRefreshTick) {
        BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
    }

    IrisLargeTitleScaffold(
        title = "설정",
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = padding
        ) {
            item(key = "settings_large_title") { LargeTitle() }

            // Theme & Display
            item(key = "sec_theme") {
                IrisSectionHeader("화면 · 테마", topPadding = AlbaIris.spacing.sm)
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md, vertical = AlbaIris.spacing.sm)) {
                                IrisSegmentedTabs(
                                    options = listOf("시스템", "라이트", "다크"),
                                    selectedIndex = when (state.settings.themeOption) {
                                        ThemeOption.SYSTEM -> 0
                                        ThemeOption.LIGHT -> 1
                                        ThemeOption.DARK -> 2
                                    },
                                    onSelectedChange = { idx ->
                                        onUpdateTheme(
                                            when (idx) {
                                                0 -> ThemeOption.SYSTEM
                                                1 -> ThemeOption.LIGHT
                                                else -> ThemeOption.DARK
                                            }
                                        )
                                    }
                                )
                            }
                        }
                        item {
                            IrisListItem(
                                headline = "AMOLED 순수 블랙",
                                supporting = "다크 모드에서 #000000 순수 블랙 배경 사용",
                                leading = { IrisIconTile(AlbaIcons.Moon, AlbaIris.colors.categorySlate, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.amoledBlackEnabled,
                                        onCheckedChange = onUpdateAmoledBlack
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "태블릿 2열 레이아웃",
                                supporting = "600dp 이상 넓은 화면에서 2열 배치",
                                leading = { IrisIconTile(AlbaIcons.Layers, colors.accent, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.wideDualLayoutEnabled,
                                        onCheckedChange = onUpdateWideDualLayout
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "위젯 스튜디오",
                                supporting = "${state.settings.widgetConfig.themeStyle.label} · 투명도 ${state.settings.widgetConfig.opacity.label}",
                                leading = { IrisIconTile(AlbaIcons.Widget, AlbaIris.colors.categoryCyan, size = 36.dp) },
                                showChevron = true,
                                onClick = onOpenWidgetStudio
                            )
                        }
                    }
                }
            }

            // Notifications & Automation
            item(key = "sec_noti") {
                IrisSectionHeader("알림 · 자동화")
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        item {
                            IrisListItem(
                                headline = "상단바 실시간 수익 알림",
                                supporting = "근무 중 실시간 누적 금액 및 휴게/퇴근 제어",
                                leading = { IrisIconTile(AlbaIcons.Clock, colors.accent, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.ongoingNotificationEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled) enableWithNotificationPermission { onUpdateOngoingNotification(true) }
                                            else onUpdateOngoingNotification(false)
                                        }
                                    )
                                }
                            )
                        }
                        if (Build.VERSION.SDK_INT >= 36) {
                            item {
                                val canPromoted = remember(context, permissionRefreshTick) {
                                    LiveUpdateNotificationHelper.canPostPromoted(context)
                                }
                                IrisListItem(
                                    headline = "Live Updates 상태바 칩",
                                    supporting = if (canPromoted) "상태바 칩 · Now Bar 승격 허용됨" else "시스템 설정에서 승격 허용 필요",
                                    leading = { IrisIconTile(IrisIcons.Bell, if (canPromoted) semantic.success else semantic.warning, size = 36.dp) },
                                    showChevron = true,
                                    onClick = { LiveUpdateNotificationHelper.openPromotionSettings(context) }
                                )
                            }
                        }
                        item {
                            IrisListItem(
                                headline = "알바 중 자동 방해금지",
                                supporting = if (hasDndAccess) "근무 시작 시 자동 방해금지 전환" else "권한 허용 필요",
                                leading = { IrisIconTile(IrisIcons.Bell, AlbaIris.colors.categoryIndigo, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.autoDndEnabled && hasDndAccess,
                                        onCheckedChange = { enabled ->
                                            if (enabled && !hasDndAccess) {
                                                AutoDndController.openPolicyAccessSettings(context)
                                            } else {
                                                onUpdateAutoDnd(enabled)
                                            }
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "출근 전 스마트 알림",
                                supporting = "예정 근무 ${state.settings.preShiftReminderMinutes}분 전 알림",
                                leading = { IrisIconTile(AlbaIcons.Calendar, semantic.success, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.preShiftReminderEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled) enableWithNotificationPermission { onUpdatePreShiftReminder(true) }
                                            else onUpdatePreShiftReminder(false)
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "퇴근 후 기록 확정 알림",
                                supporting = "예정 퇴근 15분 뒤 원탭 정상 근무 확정",
                                leading = { IrisIconTile(AlbaIcons.CheckCircle, AlbaIris.colors.categoryCyan, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.postShiftReminderEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled) enableWithNotificationPermission { onUpdatePostShiftReminder(true) }
                                            else onUpdatePostShiftReminder(false)
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "월급날 입금 확인 알림",
                                supporting = "월급날 오전 10시 입금 확인 안내",
                                leading = { IrisIconTile(AlbaIcons.Wallet, semantic.warning, size = 36.dp) },
                                trailing = {
                                    IrisSwitch(
                                        checked = state.settings.paydayReminderEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled) enableWithNotificationPermission { onUpdatePaydayReminder(true) }
                                            else onUpdatePaydayReminder(false)
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "배터리 최적화 제외",
                                supporting = if (hasBatteryExemption) "허용됨" else "안정적인 알림과 기록을 위해 제외 권장",
                                leading = { IrisIconTile(AlbaIcons.AlertTriangle, if (hasBatteryExemption) semantic.success else semantic.warning, size = 36.dp) },
                                showChevron = true,
                                onClick = { BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context) }
                            )
                        }
                    }
                }
            }

            // Work Preferences
            item(key = "sec_work") {
                IrisSectionHeader("급여 · 근무 설정")
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        item {
                            IrisListItem(
                                headline = "기본 최저시급 설정",
                                value = PayrollCalculator.formatWon(state.settings.defaultMinWage),
                                leading = { IrisIconTile(AlbaIcons.Wallet, semantic.success, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    minWageInput = state.settings.defaultMinWage.toString()
                                    showMinWageDialog = true
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "근무 스타일",
                                value = state.settings.userPersona.label,
                                leading = { IrisIconTile(AlbaIcons.Store, colors.accent, size = 36.dp) },
                                showChevron = true,
                                onClick = { showPersonaDialog = true }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "시작 설정 다시 보기",
                                supporting = "근무 스타일 설정 마법사 열기",
                                leading = { IrisIconTile(AlbaIcons.Play, AlbaIris.colors.categorySlate, size = 36.dp) },
                                showChevron = true,
                                onClick = onReopenOnboarding
                            )
                        }
                    }
                }
            }

            // Data & Snapshots
            item(key = "sec_data") {
                IrisSectionHeader("데이터 백업 · 복원")
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        item {
                            IrisListItem(
                                headline = "자동 로컬 스냅샷 (최근 7개)",
                                supporting = "기기 내 시점 복원 · 수동 저장",
                                leading = { IrisIconTile(AlbaIcons.Backup, colors.accent, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    snapshots = onListLocalSnapshots()
                                    showSnapshotDialog = true
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "JSON 백업 내보내기",
                                supporting = "전체 데이터를 JSON 파일로 저장",
                                leading = { IrisIconTile(AlbaIcons.Download, semantic.success, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    val today = PayrollCalculator.formatDate(LocalDate.now()).replace("-", "")
                                    exportFileLauncher.launch("albatora-backup-$today.json")
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "JSON 백업 가져오기",
                                supporting = "병합 또는 덮어쓰기 복원 선택",
                                leading = { IrisIconTile(AlbaIcons.Paste, AlbaIris.colors.categoryCyan, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "자동 백업 폴더",
                                supporting = if (state.settings.autoBackupTreeUri != null) "연결됨 (최대 7개 회전 보관)" else "폴더 선택하여 안전 보관",
                                leading = { IrisIconTile(AlbaIcons.Archive, AlbaIris.colors.categoryPurple, size = 36.dp) },
                                showChevron = true,
                                onClick = { backupTreeLauncher.launch(null) }
                            )
                        }
                        if (state.settings.autoBackupTreeUri != null) {
                            item {
                                IrisListItem(
                                    headline = "지금 자동 백업 실행",
                                    supporting = "연결된 폴더에 즉시 저장",
                                    leading = { IrisIconTile(AlbaIcons.CheckCircle, semantic.success, size = 36.dp) },
                                    showChevron = true,
                                    onClick = {
                                        onRunAutoBackupNow()
                                            .onSuccess { onNotify("백업 완료: $it") }
                                            .onFailure { onNotify("백업 실패") }
                                    }
                                )
                            }
                        }
                        item {
                            IrisListItem(
                                headline = "모든 데이터 초기화",
                                supporting = "초기화 직전 자동 스냅샷이 저장됩니다",
                                leading = { IrisIconTile(IrisIcons.Trash, semantic.danger, size = 36.dp) },
                                showChevron = true,
                                onClick = { showResetConfirm = true }
                            )
                        }
                    }
                }
            }

            // App Info & Licenses
            item(key = "sec_about") {
                IrisSectionHeader("앱 정보 · 라이선스")
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    AlbaGroupedSurface(dividerStart = 68.dp) {
                        item {
                            IrisListItem(
                                headline = "앱 업데이트 확인",
                                supporting = updateUiState.lastStatusNote ?: "현재 버전 v${BuildConfig.VERSION_NAME}",
                                leading = { IrisIconTile(AlbaIcons.Download, colors.accent, size = 36.dp) },
                                showChevron = true,
                                onClick = onCheckForUpdate
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "오픈소스 라이선스",
                                supporting = "Iris UI Kit · Solar Icons · Wanted Sans · ZXing",
                                leading = { IrisIconTile(AlbaIcons.License, AlbaIris.colors.categorySlate, size = 36.dp) },
                                showChevron = true,
                                onClick = { showLicenseDialog = true }
                            )
                        }
                    }
                }
            }
        }
    }

    // Min Wage Input Dialog
    IrisInputDialog(
        visible = showMinWageDialog,
        onDismissRequest = { showMinWageDialog = false },
        title = "기본 최저시급 설정",
        value = minWageInput,
        onValueChange = { minWageInput = it.filter(Char::isDigit).take(7) },
        placeholder = "10320",
        confirmText = "저장",
        dismissText = "취소",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        onConfirm = { text ->
            text.toLongOrNull()?.let(onUpdateDefaultMinWage)
            showMinWageDialog = false
            onNotify("기본 시급이 저장되었습니다")
        }
    )

    // Persona Single Choice Dialog
    val personas = UserPersona.entries
    IrisSingleChoiceDialog(
        visible = showPersonaDialog,
        onDismissRequest = { showPersonaDialog = false },
        title = "근무 스타일 선택",
        options = personas.map { "${it.label} · ${it.badge}" },
        selectedIndex = personas.indexOf(state.settings.userPersona).coerceAtLeast(0),
        dismissText = "닫기",
        onSelect = { idx ->
            val picked = personas[idx]
            onUpdateUserPersona(picked)
            showPersonaDialog = false
            onNotify("${picked.label} 스타일로 변경됨")
        }
    )

    // Local 7-slot Snapshot Dialog
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA) }
    IrisDialog(
        visible = showSnapshotDialog,
        onDismissRequest = { showSnapshotDialog = false },
        title = "로컬 자동 스냅샷 (최대 7개)",
        message = "원하는 시점을 탭하면 현재 상태를 해당 시점으로 복원합니다.",
        confirmText = "지금 저장",
        dismissText = "닫기",
        onConfirm = {
            onCreateLocalSnapshot()
            snapshots = onListLocalSnapshots()
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (snapshots.isEmpty()) {
                    IrisText(
                        text = "저장된 스냅샷이 아직 없습니다.",
                        style = IrisTheme.typography.bodySmall,
                        color = colors.contentTertiary
                    )
                } else {
                    snapshots.forEach { snap ->
                        AlbaMetricTile(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs),
                            onClick = {
                                showSnapshotDialog = false
                                onRestoreLocalSnapshot(snap.id)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    IrisText(snap.reason, style = IrisTheme.typography.headline, color = colors.content)
                                    IrisText(
                                        text = "${fmt.format(Date(snap.createdAtMillis))} · 근무지 ${snap.jobCount} / 기록 ${snap.recordCount}",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentSecondary
                                    )
                                }
                                AlbaStatusPill("복원", semantic.infoSoft, colors.accentText)
                            }
                        }
                    }
                }
            }
        }
    )

    // Open-Source Licenses Dialog
    IrisDialog(
        visible = showLicenseDialog,
        onDismissRequest = { showLicenseDialog = false },
        title = "오픈소스 라이선스",
        message = "알바토라 v${BuildConfig.VERSION_NAME} (ColorOS 17 / Iris UI Kit)에 사용된 오픈소스입니다.",
        confirmText = "닫기",
        dismissText = null,
        onConfirm = { showLicenseDialog = false },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LicenseRow("Iris UI Kit (ColorOS 17 Compose)", "Apache License 2.0 · Copyright 2026 Markus-Q")
                LicenseRow("Solar Icons (480-Design/Solar-Icon-Set)", "CC BY 4.0 · Linear / Bold / Bold Duotone")
                LicenseRow("Wanted Sans", "SIL Open Font License 1.1 · Copyright (c) Wanted Lab")
                LicenseRow("ZXing Core", "Apache License 2.0 · QR code matrix encoder")
                LicenseRow("Jetpack Compose Foundation", "Apache License 2.0 · Android Open Source Project")
            }
        }
    )

    // Backup Merge / Replace Dialog
    val importPair = pendingImportBackup ?: lastImportBackup
    if (importPair != null) {
        val (rawJson, preview) = importPair
        IrisDialog(
            visible = pendingImportBackup != null,
            onDismissRequest = { pendingImportBackup = null },
            title = "백업 복원 방식 선택",
            message = "고정 근무 ${preview.jobs.size}개 · 기록 ${preview.records.size}건 · 단기 템플릿 ${preview.templates.size}개",
            confirmText = "취소",
            dismissText = null,
            onConfirm = { pendingImportBackup = null },
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IrisPrimaryButton(
                        text = "현재 데이터와 병합 (권장)",
                        color = semantic.successButton,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingImportBackup = null
                            onMergeJson(rawJson)
                                .onSuccess { onNotify("백업을 병합 복원했습니다") }
                                .onFailure { onNotify("병합 복원 실패") }
                        }
                    )
                    IrisSecondaryButton(
                        text = "덮어쓰고 전체 복원",
                        containerColor = semantic.dangerSoft,
                        contentColor = semantic.onDangerSoft,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingImportBackup = null
                            onImportJson(rawJson)
                                .onSuccess { onNotify("백업을 덮어쓰기 복원했습니다") }
                                .onFailure { onNotify("복원 실패") }
                        }
                    )
                }
            }
        )
    }

    // Reset Confirm Dialog
    IrisDialog(
        visible = showResetConfirm,
        onDismissRequest = { showResetConfirm = false },
        title = "전체 데이터 초기화",
        message = "모든 근무지·근무 기록·단기 템플릿·목표가 삭제됩니다. 초기화 직전 상태는 로컬 스냅샷에 자동 백업됩니다.",
        confirmText = "초기화",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            onResetAllData()
            showResetConfirm = false
            onNotify("모든 데이터가 초기화되었습니다")
        }
    )
}

@Composable
private fun LicenseRow(title: String, detail: String) {
    val colors = IrisTheme.colors
    AlbaMetricTile(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            IrisText(title, style = IrisTheme.typography.headline, color = colors.content)
            IrisText(detail, style = IrisTheme.typography.caption, color = colors.contentSecondary)
        }
    }
}
