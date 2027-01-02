package com.albatora.app.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.albatora.app.MainActivity
import com.albatora.app.R
import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.widget.AlbaToraWidgetUpdater
import java.time.LocalDate

class AlbaQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val holder = AlbaToraStateHolder.getInstance(this)
        val state = holder.loadStateSync()
        val live = PayrollCalculator.evaluateLiveDashboard(state, System.currentTimeMillis())

        if (live.activeShifts.isNotEmpty()) {
            holder.toggleBreakForShift(live.activeShifts.first().runtimeKey)
            holder.syncForegroundService()
            AlbaToraWidgetUpdater.updateAll(this)
            refreshTile()
            return
        }

        val defaultJobId = state.settings.widgetConfig.defaultQuickJobId
        val targetJob = state.jobs.find { it.id == defaultJobId && !it.isArchived }
            ?: state.jobs.firstOrNull { !it.isArchived }
            ?: state.jobs.firstOrNull()

        if (targetJob != null) {
            val today = LocalDate.now()
            val wage = PayrollCalculator.effectiveJobWage(targetJob, today)
            val defaults = AlbaToraStateHolder.resolveJobStopwatchDefaults(targetJob, today)
            val nonTaxable = (targetJob.employerNonTaxableMealPerShift + targetJob.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
            holder.startManualStopwatch(
                title = targetJob.name,
                emoji = targetJob.emoji,
                kind = targetJob.kind,
                payType = targetJob.payType,
                unitAmount = wage,
                jobId = targetJob.id,
                colorHex = targetJob.colorHex,
                plannedDurationMinutes = defaults.plannedDurationMinutes,
                unpaidBreakMinutes = defaults.unpaidBreakMinutes,
                breakPayType = defaults.breakPayType,
                fixedBreakStartMinute = defaults.fixedBreakStartMinute,
                fixedBreakEndMinute = defaults.fixedBreakEndMinute,
                allowance = targetJob.allowance,
                taxMode = targetJob.taxMode,
                customTaxRatePercent = targetJob.customTaxRatePercent,
                dailyWorkerIncludeLocalTax = targetJob.dailyWorkerIncludeLocalTax,
                insuranceComponents = targetJob.insuranceComponents,
                employerNonTaxableAllowance = nonTaxable
            )
            holder.syncForegroundService()
            AlbaToraWidgetUpdater.updateAll(this)
            refreshTile()
        } else {
            openAppToStopwatch()
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val state = AlbaToraStateHolder.getInstance(this).loadStateSync()
        val live = PayrollCalculator.evaluateLiveDashboard(state, System.currentTimeMillis())

        if (live.activeShifts.isNotEmpty()) {
            val active = live.activeShifts.first()
            tile.state = if (active.isPaused) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            tile.label = active.title.ifBlank { getString(R.string.tile_quick_shift_label) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (active.isPaused) {
                    getString(R.string.tile_status_paused)
                } else {
                    getString(R.string.tile_status_working)
                }
            }
        } else {
            val defaultJobId = state.settings.widgetConfig.defaultQuickJobId
            val targetJob = state.jobs.find { it.id == defaultJobId && !it.isArchived }
                ?: state.jobs.firstOrNull { !it.isArchived }
                ?: state.jobs.firstOrNull()

            tile.state = Tile.STATE_INACTIVE
            if (targetJob != null) {
                tile.label = targetJob.name
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.tile_status_clock_in)
                }
            } else {
                tile.label = getString(R.string.tile_quick_shift_label)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.tile_status_no_job)
                }
            }
        }
        tile.updateTile()
    }

    private fun openAppToStopwatch() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = MainActivity.ACTION_SHORTCUT_CLOCK_IN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                401,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
