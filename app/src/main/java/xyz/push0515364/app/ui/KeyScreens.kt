package xyz.push0515364.app.ui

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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xyz.push0515364.app.data.KeyEntity
import xyz.push0515364.app.util.UsageText

/** 服务器列表：已注册的 Key。 */
@Composable
fun KeyListScreen(
    keys: List<KeyEntity>,
    onAddKey: () -> Unit,
    onDeleteKey: (String) -> Unit,
    onOpenApply: () -> Unit
) {
    var keyToDelete by remember { mutableStateOf<KeyEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("服务器列表", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(
            "每个 Key 对应这台设备，通知只发到这里。",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (keys.isEmpty()) {
            Text("还没有添加 Key。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onAddKey) { Text("添加 Key") }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onOpenApply) { Text("去申请 Key") }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(keys, key = { it.key }) { k ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(k.name, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { keyToDelete = k }) {
                                    Icon(Icons.Default.Delete, contentDescription = "删除")
                                }
                            }
                            Text(
                                UsageText.maskKey(k.key),
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (k.registered) "已绑定这台设备" else "未绑定（收不到推送）",
                                color = if (k.registered) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onAddKey, modifier = Modifier.fillMaxWidth()) {
                Text("添加 Key")
            }
        }
    }

    val target = keyToDelete
    if (target != null) {
        AlertDialog(
            onDismissRequest = { keyToDelete = null },
            title = { Text("删除这个 Key？") },
            text = {
                Text("会先在服务端解绑这台设备，之后这个 Key 的推送就不再发到这里。")
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteKey(target.key)
                    keyToDelete = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { keyToDelete = null }) { Text("取消") }
            }
        )
    }
}

/** 添加 Key：输显示名 + Key，提交后在服务端绑定本机设备 ID。 */
@Composable
fun AddKeyScreen(
    onSubmit: (String, String) -> Unit,
    onCancel: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("添加 Key", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Text(
            "把你的 Key 填进来，App 会在服务端把它和这台设备绑在一起，" +
                "之后这个 Key 的推送就只发到这里。",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("显示名（比如：web test）") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text("Key") },
            placeholder = { Text("你的KEY") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "没有 Key？可以先去申请页面申请一个，审核通过后会拿到 Key。",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { onSubmit(name.trim(), key.trim()) },
            enabled = key.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("添加并注册到这台设备") }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("取消")
        }
    }
}
