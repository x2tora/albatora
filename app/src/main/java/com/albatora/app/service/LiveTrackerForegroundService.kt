package com.albatora.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.albatora.app.MainActivity
import com.albatora.app.R
import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.widget.AlbaToraWidgetUpdater
import kotlinx.coroutines.*
import java.util.Locale

class LiveTrackerForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var cachedChronoKey: String? = null
    private var cachedChronoPaused: Boolean = false
    private var cachedChronoBaseMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val stateHolder = AlbaToraStateHolder.getInstance(applicationContext)
        val currentState = stateHolder.loadStateSync()
        val snapshot = PayrollCalculator.evaluateLiveDashboard(currentState, System.currentTimeMillis())
        AutoDndController.sync(applicationContext, currentState.settings, snapshot)

        if (!currentState.settings.ongoingNotificationEnabled || snapshot.activeShifts.isEmpty()) {
            // Satisfy Android 8-16 startForegroundService contract immediately before stopping.
            startForeground(NOTIFICATION_ID, buildMinimalSilentNotification())
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        startTicker()
        return START_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            var tickCount = 0
            while (isActive) {
                val stateHolder = AlbaToraStateHolder.getInstance(applicationContext)
                val st = stateHolder.loadStateSync()
                val live = PayrollCalculator.evaluateLiveDashboard(st, System.currentTimeMillis())
                AutoDndController.sync(applicationContext, st.settings, live)
                if (!st.settings.ongoingNotificationEnabled || live.activeShifts.isEmpty()) {
                    AlbaToraWidgetUpdater.updateAll(applicationContext)
                    ServiceCompat.stopForeground(this@LiveTrackerForegroundService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification())
                if (tickCount % 5 == 0) {
                    AlbaToraWidgetUpdater.updateLiveEarningsOnly(applicationContext)
                }
                tickCount++
                delay(1000L)
            }
        }
    }

    private fun buildNotification(): Notification {
        val nowMs = System.currentTimeMillis()
        val st = AlbaToraStateHolder.getInstance(applicationContext).loadStateSync()
        val snapshot = PayrollCalculator.evaluateLiveDashboard(st, nowMs)
        val firstShift = snapshot.activeShifts.firstOrNull()
        val isPaused = snapshot.activeShifts.isNotEmpty() && snapshot.activeShifts.all { it.isPaused }
        val rawBase = (((nowMs - (firstShift?.elapsedWorkMillis ?: 0L)) / 1000L) * 1000L)
        val shiftKey = firstShift?.runtimeKey
        val stableChronoBase = if (
            shiftKey != null &&
            shiftKey == cachedChronoKey &&
            isPaused == cachedChronoPaused &&
            kotlin.math.abs(rawBase - cachedChronoBaseMs) < 2_000L
        ) {
            cachedChronoBaseMs
        } else {
            cachedChronoKey = shiftKey
            cachedChronoPaused = isPaused
            cachedChronoBaseMs = rawBase
            rawBase
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val breakIntent = PendingIntent.getBroadcast(
            this,
            101,
            Intent(this, TrackerNotificationReceiver::class.java).apply {
                action = AlbaToraStateHolder.ACTION_TOGGLE_BREAK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clockOutIntent = PendingIntent.getBroadcast(
            this,
            102,
            Intent(this, TrackerNotificationReceiver::class.java).apply {
                action = AlbaToraStateHolder.ACTION_CLOCK_OUT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return LiveUpdateNotificationHelper.build(
            context = this,
            channelId = CHANNEL_ID,
            snapshot = snapshot,
            openAppIntent = openAppIntent,
            breakIntent = breakIntent,
            clockOutIntent = clockOutIntent,
            nowEpochMillis = nowMs,
            chronometerBaseOverride = stableChronoBase
        )
    }

    private fun buildMinimalSilentNotification(): Notification {
        ensureChannel()
        return NotificationCompat.Builder(this, SILENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_albatora)
            .setContentTitle("알바토라")
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(LEGACY_CHANNEL_ID) != null) {
                nm.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            }
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "실시간 수익 트래커",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "근무 중 실시간 누적 급여와 Live Updates 상태바 칩을 표시합니다."
                    setSound(null, null)
                    enableVibration(false)
                    enableLights(false)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
            if (nm.getNotificationChannel(SILENT_CHANNEL_ID) == null) {
                val silentChannel = NotificationChannel(
                    SILENT_CHANNEL_ID,
                    "알바토라 서비스 동기화",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "실시간 추적 종료 시 일시적으로 사용됩니다."
                    setSound(null, null)
                    enableVibration(false)
                    enableLights(false)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(silentChannel)
            }
        }
    }

    override fun onDestroy() {
        val stateHolder = AlbaToraStateHolder.getInstance(applicationContext)
        val st = stateHolder.loadStateSync()
        val live = PayrollCalculator.evaluateLiveDashboard(st, System.currentTimeMillis())
        AutoDndController.sync(applicationContext, st.settings, live)
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val LEGACY_CHANNEL_ID = "albatora_live_tracker"
        private const val SILENT_CHANNEL_ID = "albatora_live_tracker_silent"
        const val CHANNEL_ID = "albatora_live_tracker_v2"
        const val NOTIFICATION_ID = 20261

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, LiveTrackerForegroundService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, LiveTrackerForegroundService::class.java))
            }
        }
    }
}
