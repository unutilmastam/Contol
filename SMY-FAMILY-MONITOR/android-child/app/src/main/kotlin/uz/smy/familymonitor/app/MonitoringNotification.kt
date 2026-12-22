package uz.smy.familymonitor.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import uz.smy.familymonitor.R

/** Bola kuzatuv yoqilganini doim ko'rib turishi uchun. Yashirin rejim yo'q. */
object MonitoringNotification {
    private const val CHANNEL = "monitoring"
    private const val ID = 1

    fun show(context: Context, parentName: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val text = context.getString(R.string.notification_text, parentName)
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            ID,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.notification_title))
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setOngoing(true)
                .setShowWhen(false)
                .build(),
        )
    }

    fun hide(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(ID)
}
