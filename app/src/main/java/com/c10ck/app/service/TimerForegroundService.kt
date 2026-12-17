package com.c10ck.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.c10ck.app.MainActivity
import com.c10ck.app.R
import com.c10ck.app.model.TubeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TimerForegroundService : Service() {

    companion object {
        const val ACTION_START = "com.c10ck.app.action.TIMER_START"
        const val ACTION_PAUSE = "com.c10ck.app.action.TIMER_PAUSE"
        const val ACTION_RESET = "com.c10ck.app.action.TIMER_RESET"
        const val ACTION_ADD_MINUTE = "com.c10ck.app.action.TIMER_ADD_MINUTE"
        const val ACTION_STOP_ALARM = "com.c10ck.app.action.TIMER_STOP_ALARM"

        private const val CHANNEL_RUNNING = "timer_running"
        private const val CHANNEL_ALARM = "timer_alarm"
        private const val NOTIFICATION_ID_RUNNING = 1048
        private const val NOTIFICATION_ID_ALARM = 1049

        fun dispatchAction(context: Context, action: String) {
            val intent = Intent(context, TimerForegroundService::class.java).apply {
                this.action = action
            }
            if (action == ACTION_START) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var activeRingtone: Ringtone? = null
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart()
            ACTION_PAUSE -> handlePause()
            ACTION_RESET -> handleReset()
            ACTION_ADD_MINUTE -> handleAddMinute()
            ACTION_STOP_ALARM -> handleStopAlarm()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        tickerJob?.cancel()
        stopAlarmFeedback()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleStart() {
        stopAlarmFeedback()
        val started = TimerRuntimeStore.engine.start()
        if (!started) {
            TimerRuntimeStore.publish(isAlarmRinging = false)
            stopSelf()
            return
        }
        TimerRuntimeStore.publish(isAlarmRinging = false)
        startForegroundCompat(NOTIFICATION_ID_RUNNING, buildRunningNotification(TimerRuntimeStore.engine.remainingMillis()))
        startTicker()
    }

    private fun handlePause() {
        tickerJob?.cancel()
        TimerRuntimeStore.engine.pause()
        TimerRuntimeStore.publish(isAlarmRinging = false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun handleReset() {
        tickerJob?.cancel()
        stopAlarmFeedback()
        TimerRuntimeStore.engine.reset()
        TimerRuntimeStore.publish(isAlarmRinging = false)
        notificationManager.cancel(NOTIFICATION_ID_ALARM)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun handleAddMinute() {
        TimerRuntimeStore.engine.addMillis(60_000L)
        TimerRuntimeStore.publish(isAlarmRinging = false)
        if (TimerRuntimeStore.engine.isRunning) {
            notificationManager.notify(
                NOTIFICATION_ID_RUNNING,
                buildRunningNotification(TimerRuntimeStore.engine.remainingMillis())
            )
        }
    }

    private fun handleStopAlarm() {
        tickerJob?.cancel()
        stopAlarmFeedback()
        TimerRuntimeStore.engine.dismissAlarm()
        TimerRuntimeStore.publish(isAlarmRinging = false)
        notificationManager.cancel(NOTIFICATION_ID_ALARM)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && TimerRuntimeStore.engine.isRunning) {
                if (TimerRuntimeStore.engine.checkFinished()) {
                    onTimerFinished()
                    break
                }
                val remaining = TimerRuntimeStore.engine.remainingMillis()
                TimerRuntimeStore.publish(isAlarmRinging = false)
                notificationManager.notify(NOTIFICATION_ID_RUNNING, buildRunningNotification(remaining))
                delay(500L)
            }
        }
    }

    private fun onTimerFinished() {
        TimerRuntimeStore.publish(isAlarmRinging = true)
        startForegroundCompat(NOTIFICATION_ID_ALARM, buildAlarmNotification())
        startAlarmFeedback()
    }

    private fun startForegroundCompat(notificationId: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(notificationId, notification)
        }
    }

    private fun buildRunningNotification(remainingMillis: Long): Notification {
        val formatted = TubeFormatter.formatTimerReadable(remainingMillis)
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TimerForegroundService::class.java).apply { action = ACTION_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, TimerForegroundService::class.java).apply { action = ACTION_RESET },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("C10ck Timer")
            .setContentText("Remaining: $formatted")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Pause", pauseIntent)
            .addAction(0, "Reset", resetIntent)
            .build()
    }

    private fun buildAlarmNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopAlarmIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, TimerForegroundService::class.java).apply { action = ACTION_STOP_ALARM },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("C10ck Timer Complete")
            .setContentText("00.00.00 — Tap Stop Alarm to silence")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openAppIntent)
            .addAction(0, "STOP ALARM", stopAlarmIntent)
            .build()
    }

    private fun startAlarmFeedback() {
        stopAlarmFeedback()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        runCatching {
            val ringtone = RingtoneManager.getRingtone(this, alarmUri)
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone?.isLooping = true
            }
            ringtone?.play()
            activeRingtone = ringtone
        }

        val vibrator = getVibratorCompat()
        if (vibrator.hasVibrator()) {
            val pattern = longArrayOf(0L, 450L, 250L, 450L, 650L)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }

    private fun stopAlarmFeedback() {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        runCatching { getVibratorCompat().cancel() }
    }

    private fun getVibratorCompat(): Vibrator {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = getSystemService(VibratorManager::class.java)
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun createNotificationChannels() {
        val runningChannel = NotificationChannel(
            CHANNEL_RUNNING,
            "Active Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Displays the active countdown timer"
            setSound(null, null)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Timer Alarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when countdown reaches 00.00.00"
            enableVibration(true)
        }

        notificationManager.createNotificationChannel(runningChannel)
        notificationManager.createNotificationChannel(alarmChannel)
    }
}
