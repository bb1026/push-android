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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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

/**
 * 历史消息：本地数据库里收到的推送。
 *
 * 1.0.7：
 * - 删除 / 批量清理改成「软删除」，删掉的记录不会再被刷新、轮询拉回来。
 * - 标题栏新增批量清理入口，底部按钮改成「批量清理历史」，清空全部要二次确认。
 */
@Composable
fun HistoryScreen(
    messages: List<MessageEntity>,
    onOpenMessage: (String) -> Unit,
    onDeleteMessage: (MessageEntity) -> Unit,
    onRefresh: () -> Unit,
    onClearAll: () -> Unit,
    onClearOlderThan: (Int) -> Unit,
    onMarkAllRead: () -> Unit
) {
    var showRangeDialog by remember { mutableStateOf(false) }
    var showConfirmAll by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (messages.isEmpty()) "历史消息" else "历史消息 · ${messages.size} 条",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (messages.isNotEmpty()) {
                    TextButton(onClick = onMarkAllRead) { Text("全部已读") }
                }
                // 刷新：手动重新拉一次收件箱（不带你现在的游标，最近 20 条）。
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新")
                }
                // 批量清理入口（列表为空时也留着，方便清空历史）。
                IconButton(onClick = { showRangeDialog = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "批量清理")
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (messages.isEmpty()) {
            Text(
                "还没有收到消息。添加 Key 并开启后台服务后，" +
                    "这个 Key 的推送会显示在这里。\n" +
                    "如果后台已经有推送记录、这里却是空的，点右上角的刷新按钮再拉一次。\n" +
                    "删除或清理过的记录不会被刷新重新拉回来。",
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
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = { showRangeDialog = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (messages.isEmpty()) "批量清理历史"
                else "批量清理历史（共 ${messages.size} 条）"
            )
        }
    }

    // 第一步：选清理范围。
    if (showRangeDialog) {
        AlertDialog(
            onDismissRequest = { showRangeDialog = false },
            title = { Text("批量清理历史") },
            text = {
                Column {
                    Text(
                        "请选择清理范围；清理后这些记录不会再被刷新拉回来。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onClearOlderThan(1); showRangeDialog = false },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("清理 1 天前的记录") }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onClearOlderThan(5); showRangeDialog = false },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("清理 5 天前的记录") }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            showRangeDialog = false
                            showConfirmAll = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("清空全部（${messages.size} 条）") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRangeDialog = false }) { Text("取消") }
            }
        )
    }

    // 第二步：清空全部要再确认一次，免得手滑。
    if (showConfirmAll) {
        AlertDialog(
            onDismissRequest = { showConfirmAll = false },
            title = { Text("确定清空全部？") },
            text = {
                Text("将清空本地 ${messages.size} 条历史消息，清空后不能恢复，刷新也不会再拉回来。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmAll = false
                        onClearAll()
                    }
                ) { Text("确定清空") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmAll = false }) { Text("取消") }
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