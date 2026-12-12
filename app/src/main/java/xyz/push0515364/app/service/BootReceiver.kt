package xyz.push0515364.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import xyz.push0515364.app.PushApplication

/**
 * 开机广播：手机重启后，如果之前服务是开着的，自动恢复轮询服务。
 * （Android 12+ 上，前台服务不能在后台直接启动，这里用的是 BOOT_COMPLETED，
 * 属于系统允许的启动时机。）
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as PushApplication
                val running = app.repository.prefs.serviceRunningFlow.first()
                if (running) {
                    PollService.start(context)
                }
            } catch (e: Exception) {
                // 忽略：下次打开 App 时用户可以手动再开。
            } finally {
                pending.finish()
            }
        }
    }
}
