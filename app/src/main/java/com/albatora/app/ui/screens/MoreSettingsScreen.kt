package com.albatora.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.albatora.app.BuildConfig
import com.albatora.app.R
import com.albatora.app.data.AutoBackupManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BackupDiffSummary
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
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisInputDialog
import dev.irisui.popups.IrisSingleChoiceDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    onComputeBackupDiff: (AlbaToraDataState) -> BackupDiffSummary,
    onImportJson: (String) -> Result<Unit>,
    onMergeJson: (String) -> Result<Unit>,
    onUpdateAutoBackupTreeUri: (String?) -> Unit,
    onDisconnectAutoBackupFolder: () -> Unit,
    onRunAutoBackupNow: () -> Result<String>,
    onReadLatestAutoBackup: () -> Result<String>,
    onResetAllData: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val windowWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }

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
            onNotify(context.getString(R.string.settings_noti_permission_required))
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
    var pendingImportDiff by remember { mutableStateOf<BackupDiffSummary?>(null) }
    var lastImportDiff by remember { mutableStateOf<BackupDiffSummary?>(null) }
    var snapshots by remember { mutableStateOf<List<LocalSnapshotMeta>>(emptyList()) }

    if (pendingImportBackup != null) {
        lastImportBackup = pendingImportBackup
    }
    if (pendingImportDiff != null) {
        lastImportDiff = pendingImportDiff
    }

    fun openBackupPreview(raw: String) {
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                onPreviewBackupJson(raw).map { parsed -> parsed to onComputeBackupDiff(parsed) }
            }
            res.onSuccess { (parsed, diff) ->
                pendingImportBackup = raw to parsed
                pendingImportDiff = diff
            }.onFailure {
                onNotify(context.getString(R.string.settings_toast_import_invalid))
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(onExportJson().toByteArray(Charsets.UTF_8))
                        } ?: error("write failed")
                    }
                }
                res.onSuccess { onNotify(context.getString(R.string.settings_toast_export_success)) }
                    .onFailure { onNotify(context.getString(R.string.settings_toast_export_fail)) }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("read failed")
                    }
                }
                res.onSuccess(::openBackupPreview)
                    .onFailure { onNotify(context.getString(R.string.settings_toast_import_open_fail)) }
            }
        }
    }

    val backupTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AutoBackupManager.persistTreePermission(context, treeUri)
                    onUpdateAutoBackupTreeUri(treeUri.toString())
                    onRunAutoBackupNow()
                }
                res.onSuccess { onNotify(context.getString(R.string.settings_toast_saf_connected_file, it)) }
                    .onFailure { onNotify(context.getString(R.string.settings_toast_saf_connected)) }
            }
        }
    }

    val hasDndAccess = remember(context, permissionRefreshTick) {
        AutoDndController.hasPolicyAccess(context)
    }
    val hasBatteryExemption = remember(context, permissionRefreshTick) {
        BatteryOptimizationHelper.isIgnoringBatteryOptimizations(context)
    }

    val themeSection: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.settings_sec_theme),
                topPadding = if (horizontalPad) AlbaIris.spacing.sm else 0.dp,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp
            )
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                AlbaGroupedSurface(dividerStart = 68.dp) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md, vertical = AlbaIris.spacing.sm)) {
                            IrisSegmentedTabs(
                                options = listOf(
                                    stringResource(R.string.settings_theme_system),
                                    stringResource(R.string.settings_theme_light),
                                    stringResource(R.string.settings_theme_dark)
                                ),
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
                            headline = stringResource(R.string.settings_amoled_title),
                            supporting = stringResource(R.string.settings_amoled_desc),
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
                            headline = stringResource(R.string.settings_wide_layout_title),
                            supporting = stringResource(R.string.settings_wide_layout_desc),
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
                            headline = stringResource(R.string.settings_widget_studio_title),
                            supporting = stringResource(
                                R.string.settings_widget_studio_desc,
                                state.settings.widgetConfig.themeStyle.label,
                                state.settings.widgetConfig.opacity.label
                            ),
                            leading = { IrisIconTile(AlbaIcons.Widget, AlbaIris.colors.categoryCyan, size = 36.dp) },
                            showChevron = true,
                            onClick = onOpenWidgetStudio
                        )
                    }
                }
            }
        }
    }

    val notificationsSection: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.settings_sec_notifications),
                topPadding = if (horizontalPad) AlbaIris.spacing.lg else 0.dp,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp
            )
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                AlbaGroupedSurface(dividerStart = 68.dp) {
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_ongoing_noti_title),
                            supporting = stringResource(R.string.settings_ongoing_noti_desc),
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
                                headline = stringResource(R.string.settings_live_chip_title),
                                supporting = stringResource(
                                    if (canPromoted) R.string.settings_live_chip_allowed else R.string.settings_live_chip_needed
                                ),
                                leading = { IrisIconTile(IrisIcons.Bell, if (canPromoted) semantic.success else semantic.warning, size = 36.dp) },
                                showChevron = true,
                                onClick = { LiveUpdateNotificationHelper.openPromotionSettings(context) }
                            )
                        }
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_auto_dnd_title),
                            supporting = stringResource(
                                if (hasDndAccess) R.string.settings_auto_dnd_allowed else R.string.settings_permission_needed
                            ),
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
                        Column(modifier = Modifier.fillMaxWidth()) {
                            IrisListItem(
                                headline = stringResource(R.string.settings_pre_shift_title),
                                supporting = stringResource(R.string.settings_pre_shift_desc, state.settings.preShiftReminderMinutes),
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
                            if (state.settings.preShiftReminderEnabled) {
                                val minuteChoices = listOf(5, 10, 15, 30, 60)
                                IrisChipRow(
                                    contentPadding = PaddingValues(
                                        start = 68.dp,
                                        end = AlbaIris.spacing.md,
                                        bottom = AlbaIris.spacing.sm
                                    )
                                ) {
                                    items(minuteChoices.size) { idx ->
                                        val mins = minuteChoices[idx]
                                        IrisChip(
                                            text = stringResource(R.string.settings_pre_shift_minutes_format, mins),
                                            selected = state.settings.preShiftReminderMinutes == mins,
                                            onClick = { onUpdatePreShiftReminderMinutes(mins) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_post_shift_title),
                            supporting = stringResource(R.string.settings_post_shift_desc),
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
                            headline = stringResource(R.string.settings_payday_noti_title),
                            supporting = stringResource(R.string.settings_payday_noti_desc),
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
                            headline = stringResource(R.string.settings_battery_title),
                            supporting = stringResource(
                                if (hasBatteryExemption) R.string.settings_battery_allowed else R.string.settings_battery_needed
                            ),
                            leading = { IrisIconTile(AlbaIcons.AlertTriangle, if (hasBatteryExemption) semantic.success else semantic.warning, size = 36.dp) },
                            showChevron = true,
                            onClick = { BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(context) }
                        )
                    }
                }
            }
        }
    }

    val workSection: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.settings_sec_work),
                topPadding = AlbaIris.spacing.lg,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp
            )
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                AlbaGroupedSurface(dividerStart = 68.dp) {
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_min_wage_title),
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
                            headline = stringResource(R.string.settings_persona_title),
                            value = state.settings.userPersona.label,
                            leading = { IrisIconTile(AlbaIcons.Store, colors.accent, size = 36.dp) },
                            showChevron = true,
                            onClick = { showPersonaDialog = true }
                        )
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_reopen_onboarding_title),
                            supporting = stringResource(R.string.settings_reopen_onboarding_desc),
                            leading = { IrisIconTile(AlbaIcons.Play, AlbaIris.colors.categorySlate, size = 36.dp) },
                            showChevron = true,
                            onClick = onReopenOnboarding
                        )
                    }
                }
            }
        }
    }

    val dataSection: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.settings_sec_data),
                topPadding = AlbaIris.spacing.lg,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp
            )
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                AlbaGroupedSurface(dividerStart = 68.dp) {
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_snapshots_title),
                            supporting = stringResource(R.string.settings_snapshots_desc),
                            leading = { IrisIconTile(AlbaIcons.Backup, colors.accent, size = 36.dp) },
                            showChevron = true,
                            onClick = {
                                showSnapshotDialog = true
                                scope.launch {
                                    snapshots = withContext(Dispatchers.IO) { onListLocalSnapshots() }
                                }
                            }
                        )
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_export_json_title),
                            supporting = stringResource(R.string.settings_export_json_desc),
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
                            headline = stringResource(R.string.settings_import_json_title),
                            supporting = stringResource(R.string.settings_import_json_desc),
                            leading = { IrisIconTile(AlbaIcons.Paste, AlbaIris.colors.categoryCyan, size = 36.dp) },
                            showChevron = true,
                            onClick = {
                                importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            }
                        )
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_auto_backup_folder_title),
                            supporting = stringResource(
                                if (state.settings.autoBackupTreeUri != null) {
                                    R.string.settings_auto_backup_connected
                                } else {
                                    R.string.settings_auto_backup_unconnected
                                }
                            ),
                            leading = { IrisIconTile(AlbaIcons.Archive, AlbaIris.colors.categoryPurple, size = 36.dp) },
                            showChevron = true,
                            onClick = { backupTreeLauncher.launch(null) }
                        )
                    }
                    if (state.settings.autoBackupTreeUri != null) {
                        item {
                            IrisListItem(
                                headline = stringResource(R.string.settings_auto_backup_now_title),
                                supporting = stringResource(R.string.settings_auto_backup_now_desc),
                                leading = { IrisIconTile(AlbaIcons.CheckCircle, semantic.success, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) { onRunAutoBackupNow() }
                                        res.onSuccess { onNotify(context.getString(R.string.settings_toast_saf_done, it)) }
                                            .onFailure { onNotify(context.getString(R.string.settings_toast_saf_fail)) }
                                    }
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = stringResource(R.string.settings_auto_backup_restore_title),
                                supporting = stringResource(R.string.settings_auto_backup_restore_desc),
                                leading = { IrisIconTile(AlbaIcons.Backup, AlbaIris.colors.categoryIndigo, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) { onReadLatestAutoBackup() }
                                        res.onSuccess(::openBackupPreview)
                                            .onFailure { onNotify(context.getString(R.string.settings_toast_saf_restore_empty)) }
                                    }
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = stringResource(R.string.settings_auto_backup_disconnect_title),
                                supporting = stringResource(R.string.settings_auto_backup_disconnect_desc),
                                leading = { IrisIconTile(IrisIcons.Close, semantic.warning, size = 36.dp) },
                                showChevron = true,
                                onClick = {
                                    onDisconnectAutoBackupFolder()
                                    onNotify(context.getString(R.string.settings_toast_saf_disconnected))
                                }
                            )
                        }
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_reset_title),
                            supporting = stringResource(R.string.settings_reset_desc),
                            leading = { IrisIconTile(IrisIcons.Trash, semantic.danger, size = 36.dp) },
                            showChevron = true,
                            onClick = { showResetConfirm = true }
                        )
                    }
                }
            }
        }
    }

    val aboutSection: @Composable (Boolean) -> Unit = { horizontalPad ->
        Column {
            IrisSectionHeader(
                text = stringResource(R.string.settings_sec_about),
                topPadding = AlbaIris.spacing.lg,
                horizontalPadding = if (horizontalPad) 16.dp else 0.dp
            )
            Box(modifier = if (horizontalPad) Modifier.padding(horizontal = AlbaIris.spacing.md) else Modifier) {
                AlbaGroupedSurface(dividerStart = 68.dp) {
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_update_check_title),
                            supporting = updateUiState.lastStatusNote ?: stringResource(
                                R.string.settings_update_current_version,
                                BuildConfig.VERSION_NAME
                            ),
                            leading = { IrisIconTile(AlbaIcons.Download, colors.accent, size = 36.dp) },
                            showChevron = true,
                            onClick = onCheckForUpdate
                        )
                    }
                    item {
                        IrisListItem(
                            headline = stringResource(R.string.settings_licenses_title),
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

    IrisLargeTitleScaffold(
        title = stringResource(R.string.settings_title),
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) }
    ) { padding ->
        val isWideDual = windowWidthDp >= 600.dp && state.settings.wideDualLayoutEnabled

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = padding
        ) {
            item(key = "settings_large_title", contentType = "title") { LargeTitle() }

            if (isWideDual) {
                item(key = "settings_dual_grid", contentType = "dual_grid") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.md),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            themeSection(false)
                            workSection(false)
                            aboutSection(false)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            notificationsSection(false)
                            dataSection(false)
                        }
                    }
                }
            } else {
                item(key = "sec_theme", contentType = "section") { themeSection(true) }
                item(key = "sec_noti", contentType = "section") { notificationsSection(true) }
                item(key = "sec_work", contentType = "section") { workSection(true) }
                item(key = "sec_data", contentType = "section") { dataSection(true) }
                item(key = "sec_about", contentType = "section") { aboutSection(true) }
            }
        }
    }

    // Min Wage Input Dialog
    IrisInputDialog(
        visible = showMinWageDialog,
        onDismissRequest = { showMinWageDialog = false },
        title = stringResource(R.string.settings_min_wage_title),
        value = minWageInput,
        onValueChange = { minWageInput = it.filter(Char::isDigit).take(7) },
        placeholder = "10320",
        confirmText = stringResource(R.string.action_save),
        dismissText = stringResource(R.string.action_cancel),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        onConfirm = { text ->
            text.toLongOrNull()?.let(onUpdateDefaultMinWage)
            showMinWageDialog = false
            onNotify(context.getString(R.string.settings_toast_min_wage_saved))
        }
    )

    // Persona Single Choice Dialog
    val personas = UserPersona.entries
    IrisSingleChoiceDialog(
        visible = showPersonaDialog,
        onDismissRequest = { showPersonaDialog = false },
        title = stringResource(R.string.dialog_persona_title),
        options = personas.map { "${it.label} · ${it.badge}" },
        selectedIndex = personas.indexOf(state.settings.userPersona).coerceAtLeast(0),
        dismissText = stringResource(R.string.action_close),
        onSelect = { idx ->
            val picked = personas[idx]
            onUpdateUserPersona(picked)
            showPersonaDialog = false
            onNotify(context.getString(R.string.settings_toast_persona_changed, picked.label))
        }
    )

    // Local 7-slot Snapshot Dialog
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.KOREA) }
    IrisDialog(
        visible = showSnapshotDialog,
        onDismissRequest = { showSnapshotDialog = false },
        title = stringResource(R.string.dialog_snapshot_title),
        message = stringResource(R.string.dialog_snapshot_msg),
        confirmText = stringResource(R.string.dialog_snapshot_save_now),
        dismissText = stringResource(R.string.action_close),
        onConfirm = {
            scope.launch {
                withContext(Dispatchers.IO) { onCreateLocalSnapshot() }
                snapshots = withContext(Dispatchers.IO) { onListLocalSnapshots() }
            }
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
                        text = stringResource(R.string.dialog_snapshot_empty),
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
                                scope.launch {
                                    withContext(Dispatchers.IO) { onRestoreLocalSnapshot(snap.id) }
                                }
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
                                        text = stringResource(
                                            R.string.dialog_snapshot_meta,
                                            fmt.format(Date(snap.createdAtMillis)),
                                            snap.jobCount,
                                            snap.recordCount
                                        ),
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentSecondary
                                    )
                                }
                                AlbaStatusPill(stringResource(R.string.action_restore), semantic.infoSoft, colors.accentText)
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
        title = stringResource(R.string.dialog_license_title),
        message = stringResource(R.string.dialog_license_msg, BuildConfig.VERSION_NAME),
        confirmText = stringResource(R.string.action_close),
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

    // Backup Merge / Overwrite Dialog with Diff Summary
    val importPair = pendingImportBackup ?: lastImportBackup
    val importDiff = pendingImportDiff ?: lastImportDiff
    if (importPair != null) {
        val (rawJson, preview) = importPair
        IrisDialog(
            visible = pendingImportBackup != null,
            onDismissRequest = { pendingImportBackup = null },
            title = stringResource(R.string.dialog_backup_restore_title),
            message = stringResource(
                R.string.dialog_backup_restore_counts,
                preview.jobs.size,
                preview.records.size,
                preview.wishlistGoals.size
            ),
            confirmText = stringResource(R.string.action_cancel),
            dismissText = null,
            onConfirm = { pendingImportBackup = null },
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (importDiff != null) {
                        AlbaMetricTile(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                IrisText(
                                    text = stringResource(
                                        R.string.backup_diff_summary_format,
                                        importDiff.added,
                                        importDiff.updated,
                                        importDiff.unchanged
                                    ),
                                    style = IrisTheme.typography.headline.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                    color = colors.accentText
                                )
                                IrisText(
                                    text = stringResource(R.string.backup_diff_note),
                                    style = IrisTheme.typography.caption,
                                    color = colors.contentSecondary
                                )
                            }
                        }
                    }
                    IrisPrimaryButton(
                        text = stringResource(R.string.backup_btn_merge),
                        color = semantic.successButton,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingImportBackup = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) { onMergeJson(rawJson) }
                                res.onSuccess { onNotify(context.getString(R.string.settings_toast_merged)) }
                                    .onFailure { onNotify(context.getString(R.string.settings_toast_merge_fail)) }
                            }
                        }
                    )
                    IrisSecondaryButton(
                        text = stringResource(R.string.backup_btn_overwrite),
                        containerColor = semantic.dangerSoft,
                        contentColor = semantic.onDangerSoft,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            pendingImportBackup = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) { onImportJson(rawJson) }
                                res.onSuccess { onNotify(context.getString(R.string.settings_toast_overwritten)) }
                                    .onFailure { onNotify(context.getString(R.string.settings_toast_overwrite_fail)) }
                            }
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
        title = stringResource(R.string.dialog_reset_title),
        message = stringResource(R.string.dialog_reset_msg),
        confirmText = stringResource(R.string.dialog_reset_confirm),
        dismissText = stringResource(R.string.action_cancel),
        destructive = true,
        onConfirm = {
            onResetAllData()
            showResetConfirm = false
            onNotify(context.getString(R.string.settings_toast_reset_done))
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
