package com.htcsense.blackgold.lockscreen

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.content.ContextCompat

/**
 * Posts and removes the prototype notification. Nothing else happens here.
 *
 * The notification carries one static RemoteViews picture of the home widget
 * (23:25, ПН, 5 ОКТ., БИШКЕК, 10°, one weather icon), marked ongoing so it
 * behaves the way a permanent lock screen clock would. There is no foreground
 * service, no scheduler, no network and no location: whether HyperOS renders
 * the composition nicely is a property of the picture, not of the plumbing,
 * so the plumbing is deliberately the smallest thing that can post the card.
 *
 * `setCustomBigContentView` carries the same layout as the compact view on
 * purpose: the compact row is short, and the question is how the full card
 * reads on the lock screen, in both collapsed and expanded states.
 */
class PrototypeActivity : android.app.Activity() {

    private companion object {
        // One channel for all three variants: the user's manual check already
        // proved DEFAULT importance reaches the lock screen on HyperOS, and
        // this comparison is purely about the shell around the RemoteViews.
        const val CHANNEL_ID = "lockscreen_proto_v2"
        const val PERMISSION_REQUEST = 7

        const val ID_V1 = 101
        const val ID_V2 = 102
        const val ID_V3 = 103
        val ALL_IDS = intArrayOf(ID_V1, ID_V2, ID_V3)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_prototype)

        findViewById<Button>(R.id.remove_all).setOnClickListener { removeAll() }

        // All three variants post themselves, so comparing them needs no taps:
        // open the app once, lock the screen, look.
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), PERMISSION_REQUEST)
        } else {
            postAll()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                postAll()
            } else {
                Toast.makeText(this, R.string.permission_denied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * The three shells under test, all carrying the same clock RemoteViews:
     *
     *  V1 - plain custom content views, no style. The baseline the user saw:
     *       HyperOS wraps it in its own light card.
     *  V2 - DecoratedCustomViewStyle: the system template with its own header
     *       around the custom view. Officially the "system-decorated" path.
     *  V3 - MediaStyle with setColorized: the one official API that asks for a
     *       dark, colour-tinted shell. The platform documents that colorization
     *       is honoured for media notifications, so this is the strongest
     *       legitimate attempt at a black shell.
     */
    private fun postAll() {
        val views1 = RemoteViews(packageName, R.layout.notification_clock).apply {
            setTextViewText(R.id.version_label, getString(R.string.v1_title))
        }
        val views2 = RemoteViews(packageName, R.layout.notification_clock).apply {
            setTextViewText(R.id.version_label, getString(R.string.v2_title))
        }
        val views3 = RemoteViews(packageName, R.layout.notification_clock).apply {
            setTextViewText(R.id.version_label, getString(R.string.v3_title))
        }

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(ID_V1, buildShell(getString(R.string.v1_title), views1, decorate = false, colorize = false))
        manager.notify(ID_V2, buildShell(getString(R.string.v2_title), views2, decorate = true, colorize = false))
        manager.notify(ID_V3, buildShell(getString(R.string.v3_title), views3, decorate = false, colorize = true))
    }

    private fun buildShell(title: String, views: RemoteViews, decorate: Boolean, colorize: Boolean): Notification {
        ensureChannel()
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_proto)
            .setContentTitle(title)
            .setContentText(getString(R.string.notif_text))
            .setCustomContentView(views)
            .setCustomBigContentView(RemoteViews(packageName, R.layout.notification_clock).apply {
                setTextViewText(R.id.version_label, title)
            })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)

        if (decorate) {
            builder.setStyle(Notification.DecoratedCustomViewStyle())
        }
        if (colorize) {
            builder.setStyle(Notification.MediaStyle())
                .setColorized(true)
                .setColor(0xFFD6A84B.toInt())
        }
        return builder.build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun removeAll() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ALL_IDS.forEach { manager.cancel(it) }
        Toast.makeText(this, R.string.hidden, Toast.LENGTH_SHORT).show()
    }
}
