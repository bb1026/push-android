package xyz.push0515364.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 设置：设备 ID、轮询间隔、声音/震动、后台服务开关、省电优化、关于。
 */
@Composable
fun SettingsScreen(
    deviceId: String?,
    pollInterval: Int,
    soundEnabled: Boolean,
    vibrationEnabled: Boolean,
    serviceRunning: Boolean,
    ringtoneUri: String?,
    onSetPollInterval: (Int) -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onSetVibrationEnabled: (Boolean) -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("设置", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)

        // 设备 ID
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("设备 ID", fontWeight = FontWeight.Bold)
                Text(
                    "这台设备的唯一标识，注册 Key 时用它和 Key 绑定，" +
                        "一个 Key 只会把通知发到这一台设备。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    deviceId ?: "生成中…",
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    deviceId?.let { copyText(context, it) }
                }) { Text("复制设备 ID") }
            }
        }

        // 后台服务
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("后台轮询服务", fontWeight = FontWeight.Bold)
                Text(
                    if (serviceRunning) "运行中：正在后台拉取新消息"
                    else "已停止：不会收到新消息",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (serviceRunning) {
                    OutlinedButton(onClick = onStopService, modifier = Modifier.fillMaxWidth()) {
                        Text("停止服务")
                    }
                } else {
                    Button(onClick = onStartService, modifier = Modifier.fillMaxWidth()) {
                        Text("启动服务")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "服务以前台服务方式运行，带一条常驻通知，App 被划掉也不会停。" +
                        "手机重启后会自动恢复（如果你之前是开着的）。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 轮询间隔
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("轮询间隔", fontWeight = FontWeight.Bold)
                Text(
                    "每隔多久去服务端拉一次新消息。间隔越短消息越及时，" +
                        "但越费电。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 120).forEach { seconds ->
                        val selected = pollInterval == seconds
                        if (selected) {
                            Button(onClick = { onSetPollInterval(seconds) }) {
                                Text("${seconds}秒")
                            }
                        } else {
                            OutlinedButton(onClick = { onSetPollInterval(seconds) }) {
                                Text("${seconds}秒")
                            }
                        }
                    }
                }
            }
        }

        // 声音 / 震动
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("通知声音", fontWeight = FontWeight.Bold)
                    Switch(checked = soundEnabled, onCheckedChange = onSetSoundEnabled)
                }
                Text(
                    if (ringtoneUri.isNullOrBlank()) "当前：系统默认通知音（可在首页“自定义铃声”里换）"
                    else "当前：已选自定义铃声",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("震动", fontWeight = FontWeight.Bold)
                    Switch(checked = vibrationEnabled, onCheckedChange = onSetVibrationEnabled)
                }
            }
        }

        // 省电优化
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("省电优化", fontWeight = FontWeight.Bold)
                Text(
                    "有些手机（小米、华为、OPPO、vivo 等）会杀后台。\n" +
                        "如果收不到推送，先到系统设置里把本 App 设为“允许后台运行”" +
                        "并关掉电池优化。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = { openBatterySettings(context) }) {
                    Text("打开电池优化设置")
                }
            }
        }

        // 关于
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("关于", fontWeight = FontWeight.Bold)
                Text("推送接收 ${appVersionName(context)}")
                Text("服务器：https://push.0515364.xyz")
                Text("不依赖谷歌服务，国内安卓机也能用。")
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("设备 ID", text))
}

/** 从 PackageManager 读安装包的版本名，避免关于页里写死的版本号和实际发版不一致。 */
private fun appVersionName(context: Context): String = try {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    info.versionName ?: ""
} catch (e: Exception) {
    ""
}

private fun openBatterySettings(context: Context) {
    try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val packageName = context.packageName
        val intent = if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (ignored: Exception) {
        }
    }
}
