package xyz.push0515364.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import xyz.push0515364.app.MainActivity
import xyz.push0515364.app.R
import xyz.push0515364.app.data.MessageEntity

/**
 * 系统通知。
 * - "push_messages"：收到的推送消息（高优先级，带声音/震动，按设置来）。
 * - "poll_service"：前台服务常驻通知（低优先级，只说明服务在运行）。
 */
object NotificationHelper {

    const val CHANNEL_MESSAGES = "push_messages"
    const val CHANNEL_SERVICE = "poll_service"
    const val SERVICE_NOTIFICATION_ID = 1001

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val messages = NotificationChannel(
            CHANNEL_MESSAGES,
            "推送消息",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "收到的推送通知"
            enableVibration(true)
        }
        val service = NotificationChannel(
            CHANNEL_SERVICE,
            "后台服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "推送轮询服务正在运行"
            setShowBadge(false)
        }
        manager.createNotificationChannel(messages)
        manager.createNotificationChannel(service)
    }

    /** 前台服务用的常驻通知（点它回到 App）。 */
    fun serviceNotification(context: Context, keysCount: Int, intervalSeconds: Int): Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("推送服务运行中")
            .setContentText("正在轮询 $keysCount 个 Key，每 $intervalSeconds 秒一次")
            .setContentIntent(pending)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    /** 给一条新消息弹系统通知。点通知打开 App 并跳到历史消息。 */
    fun postMessage(
        context: Context,
        message: MessageEntity,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean,
        ringtoneUri: String?
    ) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(MainActivity.EXTRA_OPEN_MESSAGE_ID, message.id)
        }
        val pending = PendingIntent.getActivity(
            context, message.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(message.title.ifBlank { message.keyName })
            .setContentText(message.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setGroup(message.keyValue)
            .setWhen(message.time)
            .setShowWhen(true)
        if (!soundEnabled) {
            builder.setSilent(true)
        } else if (!ringtoneUri.isNullOrBlank()) {
            builder.setSound(Uri.parse(ringtoneUri))
        }
        if (vibrationEnabled) {
            builder.setVibrate(longArrayOf(0, 300, 200, 300))
        } else {
            builder.setVibrate(longArrayOf(0))
        }
        // 每条消息一个通知 id（按消息 id 散列，基本不会撞）。
        NotificationManagerCompat.from(context)
            .notify(message.id.hashCode(), builder.build())
    }

    /** Android 13+ 的通知权限是否已开。 */
    fun areNotificationsEnabled(context: Context): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}
