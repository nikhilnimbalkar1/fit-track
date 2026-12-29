package app.fittrack.system

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.fittrack.MainActivity
import app.fittrack.R

object Notify {
    const val CH_TIMER = "timer"
    const val CH_ALERT = "timer_alert"
    const val CH_REMIND = "reminders"
    const val CH_GATE = "gate"

    fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val timer = NotificationChannel(CH_TIMER, "Timer running", NotificationManager.IMPORTANCE_LOW).apply {
            description = "The countdown while you rest or do the finisher"
            setShowBadge(false)
        }
        val alert = NotificationChannel(CH_ALERT, "Timer done", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Rings and vibrates when rest or the finisher is over"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 450, 200, 450, 200, 700)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
        }
        val remind = NotificationChannel(CH_REMIND, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Meals, workout, water, weigh-in and the weekly report"
        }
        val gate = NotificationChannel(CH_GATE, "App gate", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shown while the app gate is on"
            setShowBadge(false)
        }
        nm.createNotificationChannels(listOf(timer, alert, remind, gate))
    }

    fun allowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    /** Whether reminders can show: notifications as a whole can be on with this kind switched off in Android's settings. */
    fun remindersOn(context: Context): Boolean =
        allowed(context) && context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(CH_REMIND)?.importance != NotificationManager.IMPORTANCE_NONE

    fun open(context: Context, action: String, code: Int): PendingIntent =
        PendingIntent.getActivity(
            context, code,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun builder(context: Context, channel: String): NotificationCompat.Builder =
        NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_stat_dumbbell).setColor(0xFFFF6B1A.toInt())

    @Suppress("MissingPermission")
    fun post(context: Context, id: Int, n: android.app.Notification) {
        if (allowed(context)) runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)
}
