package xyz.push0515364.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import xyz.push0515364.app.data.MessageEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 历史消息：本地数据库里收到的推送。 */
@Composable
fun HistoryScreen(
    messages: List<MessageEntity>,
    onOpenMessage: (String) -> Unit,
    onDeleteMessage: (MessageEntity) -> Unit,
    onClearAll: () -> Unit,
    onMarkAllRead: () -> Unit
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("历史消息", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            if (messages.isNotEmpty()) {
                TextButton(onClick = onMarkAllRead) { Text("全部已读") }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (messages.isEmpty()) {
            Text(
                "还没有收到消息。添加 Key 并开启后台服务后，" +
                    "这个 Key 的推送会显示在这里。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { m ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMessage(m.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    m.title,
                                    fontWeight = if (m.read) FontWeight.Normal else FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    m.body,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${m.keyName} · ${formatTime(m.time)}",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            IconButton(onClick = { onDeleteMessage(m) }) {
                                Icon(Icons.Default.Delete, contentDescription = "删除")
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = { showClearConfirm = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text("清空全部历史消息") }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空全部历史消息？") },
            text = { Text("本地保存的消息都会删掉，这个操作不能恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAll()
                    showClearConfirm = false
                }) { Text("清空") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }
}

/** 消息详情。 */
@Composable
fun MessageDetailScreen(message: MessageEntity) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(message.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(
            "${message.keyName} · ${formatTime(message.time)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(message.body, style = MaterialTheme.typography.bodyLarge)
        if (message.group.isNotBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("分组：${message.group}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (message.url.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text("链接：${message.url}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun formatTime(timeMillis: Long): String {
    val sdf = SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA)
    return sdf.format(Date(timeMillis))
}
