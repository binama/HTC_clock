package com.htcsense.blackgold.alarms

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.htcsense.blackgold.HTCApp
import com.htcsense.blackgold.R
import com.htcsense.blackgold.data.Alarm

/**
 * Owns the alarm sound. Started by [AlarmFiredReceiver] the moment an alarm
 * fires, it begins looping the ringtone immediately — before, and independent
 * of, any UI — and keeps it playing until the user dismisses or snoozes.
 *
 * This is why the sound lives here and not in [AlarmRingingActivity]: an
 * activity only runs once it is brought to the front, and the platform can
 * suppress the full-screen intent while the app is already visible, which left
 * the alarm silent until the notification was tapped. A foreground service is
 * the component that is allowed to hold the audio and the wake lock for that
 * long.
 */
class AlarmService : Service() {

    private var ringtone: Ringtone? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                val id = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
                val alarm = HTCApp.graph(this).alarmRepository.current().firstOrNull { it.id == id }
                if (alarm != null) {
                    AlarmScheduler.scheduleAt(this, alarm, System.currentTimeMillis() + AlarmRingingActivity.SNOOZE_MS)
                }
                stopEverything()
                return START_NOT_STICKY
            }
            else -> {
                val id = intent?.getLongExtra(EXTRA_ALARM_ID, -1L) ?: -1L
                val alarm = HTCApp.graph(this).alarmRepository.current().firstOrNull { it.id == id }
                startForegroundFor(alarm)
                startRinging(alarm)
                acquireWakeLock()
                return START_STICKY
            }
        }
    }

    private fun startForegroundFor(alarm: Alarm?) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(nm)
        nm.notify(NOTIF_ID, buildNotification(alarm))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification(alarm), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, buildNotification(alarm))
        }
    }

    private fun buildNotification(alarm: Alarm?): Notification {
        val open = pending(
            Intent(this, AlarmRingingActivity::class.java)
                .setAction(AlarmRingingActivity.ACTION_RING)
                .putExtra(AlarmRingingActivity.EXTRA_ALARM_ID, alarm?.id ?: -1L)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            REQ_OPEN,
        )
        val dismiss = serviceIntent(ACTION_STOP, REQ_DISMISS, null)
        val snooze = serviceIntent(ACTION_SNOOZE, REQ_SNOOZE, alarm?.id)

        val title = alarm?.label?.takeIf { it.isNotBlank() } ?: getString(R.string.alarm_notification_title)
        val time = alarm?.let { String.format("%02d:%02d", it.hour, it.minute) } ?: ""

        return NotificationCompat.Builder(this, AlarmFiredChannel.id)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(time)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(0, getString(R.string.alarm_snooze), snooze)
            .addAction(0, getString(R.string.alarm_dismiss), dismiss)
            .build()
    }

    private fun serviceIntent(action: String, requestCode: Int, alarmId: Long?): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, AlarmService::class.java)
                .setAction(action)
                .apply { alarmId?.let { putExtra(EXTRA_ALARM_ID, it) } },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun pending(intent: Intent, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun startRinging(alarm: Alarm?) {
        if (ringtone?.isPlaying == true) return // already ringing; the activity may re-start us
        val uri = when {
            alarm?.soundUri == Alarm.SOUND_SILENT -> return
            alarm?.soundUri != null -> Uri.parse(alarm.soundUri)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } ?: return
        requestAlarmFocus()
        runCatching {
            ringtone = RingtoneManager.getRingtone(this, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                play()
            }
        }
    }

    private fun requestAlarmFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val fr = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .build()
            am.requestAudioFocus(fr)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "blackgold:alarm").apply {
            acquire(10 * 60 * 1000L)
        }
    }

    private fun stopEverything() {
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        @Suppress("DEPRECATION")
        runCatching { am.abandonAudioFocus(null) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            nm.getNotificationChannel(AlarmFiredChannel.id) == null
        ) {
            nm.createNotificationChannel(
                NotificationChannel(AlarmFiredChannel.id, "Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                    setBypassDnd(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            )
        }
    }

    override fun onDestroy() {
        // Never leave the alarm stream or the wake lock held.
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.htcsense.blackgold.alarm.START"
        const val ACTION_STOP = "com.htcsense.blackgold.alarm.STOP"
        const val ACTION_SNOOZE = "com.htcsense.blackgold.alarm.SNOOZE"
        const val EXTRA_ALARM_ID = "alarm_id"
        private const val NOTIF_ID = 4100
        private const val REQ_OPEN = 1
        private const val REQ_DISMISS = 2
        private const val REQ_SNOOZE = 3
    }
}

/** Shared channel id so the service and the ringing UI agree. */
object AlarmFiredChannel {
    const val id = "alarms"
}
