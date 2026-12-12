package xyz.push0515364.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import xyz.push0515364.app.PushApplication
import xyz.push0515364.app.data.AppPreferences

/**
 * 前台服务：后台轮询收件箱。
 *
 * 机制：每隔 pollInterval 秒，对每个已注册的 Key 调一次
 * GET /android/inbox?key=..&deviceId=..&after=<游标>，
 * 有新消息就存进数据库并弹一条系统通知。
 * 不依赖谷歌 FCM，国内没有 Google Play 服务的安卓机也能用。
 *
 * 保活：前台服务 + 常驻通知（被划掉也不会停）；
 * START_STICKY（被系统杀掉后会自动重启）；
 * 开机后由 BootReceiver 按设置自动恢复。
 */
class PollService : Service() {

    companion object {
        const val ACTION_START = "xyz.push0515364.app.action.START"
        const val ACTION_STOP = "xyz.push0515364.app.action.STOP"

        fun start(context: Context) {
            val intent = Intent(context, PollService::class.java).apply { action = ACTION_START }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PollService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var polling = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPolling()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                // 必须在 onStartCommand 里同步调 startForeground（系统只给几秒钟），
                // 不能等父程慢慢跑起来再调，否则服务会被系统杀掉。
                startForeground(
                    NotificationHelper.SERVICE_NOTIFICATION_ID,
                    NotificationHelper.serviceNotification(this, 0, 30)
                )
                startPolling()
                return START_STICKY
            }
        }
    }

    private fun startPolling() {
        if (polling) return
        polling = true
        val app = applicationContext as PushApplication
        val repo = app.repository
        scope.launch {
            repo.prefs.setServiceRunning(true)
            while (isActive && polling) {
                try {
                    val interval = repo.prefs.pollIntervalFlow.first()
                    val keys = repo.keys()
                    // 常驻通知上显示当前状态。
                    startForeground(
                        NotificationHelper.SERVICE_NOTIFICATION_ID,
                        NotificationHelper.serviceNotification(
                            this@PollService,
                            keys.size,
                            interval
                        )
                    )
                    if (keys.isNotEmpty()) {
                        val newMessages = repo.pollOnce()
                        if (newMessages.isNotEmpty()) {
                            val sound = repo.prefs.soundEnabledFlow.first()
                            val vibration = repo.prefs.vibrationEnabledFlow.first()
                            val ringtone = repo.prefs.ringtoneUriFlow.first()
                            for (message in newMessages) {
                                NotificationHelper.postMessage(
                                    this@PollService,
                                    message,
                                    sound,
                                    vibration,
                                    ringtone
                                )
                            }
                        }
                    }
                    delay(interval * 1000L)
                } catch (e: Exception) {
                    // 网络抖动等错误：等 10 秒再试，不让服务死掉。
                    delay(10_000L)
                }
            }
        }
    }

    private fun stopPolling() {
        polling = false
        // 用独立的协程作用域写标志位（服务自己的 scope 在 onDestroy 里会被取消，
        // 写一半丢了的话，开机后会误以为服务还开着）。
        CoroutineScope(Dispatchers.IO).launch {
            (applicationContext as PushApplication).repository.prefs
                .setServiceRunning(false)
        }
    }

    override fun onDestroy() {
        polling = false
        scope.cancel()
        super.onDestroy()
    }
}
