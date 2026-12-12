package xyz.push0515364.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import xyz.push0515364.app.data.KeyEntity
import xyz.push0515364.app.util.UsageText

/**
 * 服务器页（首页）：照着 Bark App 的样子做的，但没有 Bark 的品牌元素。
 * - 大标题 + 右上角“+”添加 Key
 * - 通知权限状态卡
 * - 用法示例卡（GET / POST / JSON 切换，复制 / 发送测试）
 * - 服务器列表 / 加密设置 / 自定义铃声
 * - 文档与示例（推送参数 / 常见问题）
 */
@Composable
fun ServerScreen(
    keys: List<KeyEntity>,
    onAddKey: () -> Unit,
    onOpenKeys: () -> Unit,
    onOpenApply: () -> Unit,
    onOpenDocs: () -> Unit,
    viewModel: AppViewModel
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var selectedKey by remember(keys) { mutableStateOf(keys.firstOrNull()) }
    var mode by remember { mutableStateOf(UsageText.Mode.GET) }
    var showEncryptDialog by remember { mutableStateOf(false) }

    // 通知权限（Android 13+ 才需要动态申请）。
    var hasNotificationPermission by remember {
        mutableStateOf(NotificationHelperState.hasPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotificationPermission = granted }
    // 每次回到这个页面都重新检查一次权限状态。
    LaunchedEffect(Unit) {
        hasNotificationPermission = NotificationHelperState.hasPermission(context)
    }

    // 自定义铃声：系统铃声选择器。
    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        viewModel.setRingtoneUri(uri?.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 大标题 + 添加按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "push.0515364.xyz",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = onAddKey,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
            ) {
                Icon(Icons.Default.Add, contentDescription = "添加 Key")
            }
        }

        // 通知权限卡
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasNotificationPermission) Icons.Default.Notifications
                        else Icons.Default.NotificationsOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasNotificationPermission) "通知权限已开启" else "通知权限未开启",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = if (hasNotificationPermission) "现在可以正常接收消息推送"
                        else "需要开启通知权限才能弹出提醒",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
                if (!hasNotificationPermission) {
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }) { Text("去开启") }
                }
            }
        }

        // 用法示例卡
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("使用示例", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Spacer(modifier = Modifier.height(12.dp))
                if (keys.isEmpty()) {
                    Text(
                        "还没有添加 Key。点右上角的 + 添加一个 Key，" +
                            "或者去申请页面申请一个新的 Key。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onAddKey) { Text("添加 Key") }
                        OutlinedButton(onClick = onOpenApply) { Text("申请 Key") }
                    }
                } else {
                    // Key 选择（多个 Key 时点名字切换）。
                    if (keys.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            keys.forEach { k ->
                                val selected = k.key == selectedKey?.key
                                OutlinedButton(
                                    onClick = { selectedKey = k },
                                    enabled = !selected
                                ) { Text(k.name) }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    // 选中的 Key 可能已被删掉（比如在服务器列表里删的），
                    // 找不到就回落到第一个。
                    val key = keys.firstOrNull { it.key == selectedKey?.key } ?: keys.first()
                    // GET / POST / JSON 切换
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        UsageText.Mode.entries.forEach { m ->
                            Text(
                                text = m.name,
                                modifier = Modifier
                                    .clickable { mode = m }
                                    .padding(vertical = 4.dp),
                                fontWeight = if (mode == m) FontWeight.Bold else FontWeight.Normal,
                                color = if (mode == m) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = UsageText.example(key.key, mode),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                copyText(context, UsageText.example(key.key, mode))
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("复制") }
                        Button(
                            onClick = { viewModel.sendTest(key.key) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("发送测试")
                        }
                    }
                    if (!key.registered) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "这个 Key 在服务端还没绑定成功，收不到推送，" +
                                "请删掉重加一次。",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 服务器列表 / 加密设置 / 自定义铃声
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column {
                MenuRow(
                    title = "服务器列表",
                    subtitle = if (keys.isEmpty()) "还没有 Key" else "${keys.size} 个 Key",
                    onClick = onOpenKeys
                )
                MenuRow(
                    title = "加密设置",
                    subtitle = "推送走 HTTPS 加密传输",
                    onClick = { showEncryptDialog = true }
                )
                MenuRow(
                    title = "自定义铃声",
                    subtitle = "选择收到推送时的铃声",
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "选择通知铃声")
                        }
                        ringtoneLauncher.launch(intent)
                    },
                    showDivider = false
                )
            }
        }

        // 文档与示例
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("文档与示例", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(
                    "查看推送参数和常见问题",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onOpenDocs() },
                        modifier = Modifier.weight(1f)
                    ) { Text("推送参数") }
                    OutlinedButton(
                        onClick = { onOpenDocs() },
                        modifier = Modifier.weight(1f)
                    ) { Text("常见问题") }
                }
            }
        }

        // 申请入口
        OutlinedButton(
            onClick = onOpenApply,
            modifier = Modifier.fillMaxWidth()
        ) { Text("没有 Key？去申请一个") }

        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showEncryptDialog) {
        AlertDialog(
            onDismissRequest = { showEncryptDialog = false },
            title = { Text("加密设置") },
            text = {
                Text(
                    "推送全程走 HTTPS 加密传输，服务端不存消息明文以外的信息。\n\n" +
                        "本服务暂不支持端到端加密（像 Bark 那样在客户端加解密），" +
                        "如果你要发敏感内容，建议只发提醒标题，详情另外再查。"
                )
            },
            confirmButton = {
                TextButton(onClick = { showEncryptDialog = false }) { Text("知道了") }
            }
        )
    }
}

@Composable
private fun MenuRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    showDivider: Boolean = true
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .padding(horizontal = 16.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )
        }
    }
}

private object NotificationHelperState {
    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("用法", text))
}
