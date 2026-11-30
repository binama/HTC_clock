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
import android.util.Log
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
 *
 * Everything the service shows or schedules comes from the [AlarmFirePayload]
 * that arrived with the intent. It never reads the alarm list, because a
 * one-shot has usually been consumed by the time this runs, and a snoozed
 * one-shot has to be re-armed from a record that no longer exists at all.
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
                AlarmFirePayload.read(intent)?.let { payload ->
                    HTCApp.graph(this).alarmRepository.addSnooze(
                        payload.asAlarm(),
                        System.currentTimeMillis() + payload.snoozeMs,
                        previousAt = payload.scheduledAt,
                    )
                }
                stopEverything()
                return START_NOT_STICKY
            }

            else -> {
                val payload = AlarmFirePayload.read(intent) ?: run {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundFor(payload)
                startRinging(payload)
                acquireWakeLock()
                AlarmRinging.started(payload)
                return START_STICKY
            }
        }
    }

    private fun startForegroundFor(payload: AlarmFirePayload) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(nm)
        val notification = buildNotification(payload)
        nm.notify(NOTIF_ID, notification)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    /**
     * The alarm as the user sees it outside the app: a heads-up notification
     * that carries the label, the scheduled time and both answers.
     *
     * The full-screen intent is offered only when the platform says this app may
     * use it. On Android 14+ that is a permission the user can withhold
     * (`USE_FULL_SCREEN_INTENT` is granted by default only to alarm and calling
     * apps, and HyperOS can revoke it), and asking without checking just fails
     * silently — which is exactly the case the in-app surface covers when the
     * app is already open.
     */
    private fun buildNotification(payload: AlarmFirePayload): Notification {
        val open = PendingIntent.getActivity(
            this,
            REQ_OPEN,
            payload.writeInto(
                Intent(this, AlarmRingingActivity::class.java)
                    .setAction(AlarmRingingActivity.ACTION_RING)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = payload.label.takeIf { it.isNotBlank() } ?: getString(R.string.alarm_notification_title)
        val time = String.format("%02d:%02d", payload.hour, payload.minute)
        // A snoozed signal keeps its own time in the first line — that is the
        // alarm the user set — and adds when it came back. Without the second
        // line a notification reading "18:36" at 18:46 looks like a stale
        // record of something that already happened.
        val line = payload.snoozedFrom?.let {
            getString(R.string.alarm_snoozed_until, clockOf(payload.scheduledAt))
        }

        val builder = NotificationCompat.Builder(this, AlarmFiredChannel.id)
            .setSmallIcon(R.drawable.ic_notification_alarm)
            .setContentTitle(title)
            .setContentText(time)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(open)
            .addAction(0, getString(R.string.alarm_snooze), serviceIntent(ACTION_SNOOZE, REQ_SNOOZE, payload))
            .addAction(0, getString(R.string.alarm_dismiss), serviceIntent(ACTION_STOP, REQ_DISMISS, payload))

        if (line != null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText("$time\n$line"))
            builder.setContentText("$time · $line")
        }

        if (canUseFullScreenIntent()) builder.setFullScreenIntent(open, true)
        return builder.build()
    }

    /** "07:30" for an epoch, in the zone the phone displays. */
    private fun clockOf(epochMs: Long): String {
        val t = java.time.Instant.ofEpochMilli(epochMs)
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalTime()
        return String.format("%02d:%02d", t.hour, t.minute)
    }

    private fun canUseFullScreenIntent(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return runCatching { nm.canUseFullScreenIntent() }.getOrDefault(true)
    }

    private fun serviceIntent(action: String, requestCode: Int, payload: AlarmFirePayload?): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            payload?.writeInto(Intent(this, AlarmService::class.java).setAction(action))
                ?: Intent(this, AlarmService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun startRinging(payload: AlarmFirePayload) {
        if (ringtone?.isPlaying == true) return // already ringing; the activity may re-start us
        Log.i(TAG, "ringing signal ${payload.alarmId} at ${payload.timeLabel(true)}")
        val uri = when {
            payload.soundUri == Alarm.SOUND_SILENT -> return
            payload.soundUri != null -> Uri.parse(payload.soundUri)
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
        }.onFailure { Log.w(TAG, "the alarm sound would not start", it) }
        if (ringtone == null) Log.w(TAG, "no ringtone resolved for $uri")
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
        // The in-app surface is watching this; clearing it is what makes it go away.
        AlarmRinging.ended()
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
        AlarmRinging.ended()
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
        wakeLock = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.htcsense.blackgold.alarm.START"
        const val ACTION_STOP = "com.htcsense.blackgold.alarm.STOP"
        const val ACTION_SNOOZE = "com.htcsense.blackgold.alarm.SNOOZE"
        private const val TAG = "AlarmFire"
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
