package xyz.push0515364.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import xyz.push0515364.app.data.ApplicationEntity

/**
 * 申请页面。
 *
 * 提交表单 → 服务端返回申请编号（app_xxx），立刻存进本地数据库，
 * 下面“我的申请”里能一直看到它，重启也不会丢。
 * 点“查询进度”会去服务端查状态；通过后会显示下发的 Key，
 * 点“加入 Key 列表”就把它注册到这台设备上。
 */
@Composable
fun ApplyScreen(
    applications: List<ApplicationEntity>,
    onSubmit: (String, String, String, String, String, (String) -> Unit) -> Unit,
    onRefresh: (String) -> Unit,
    onAddIssuedKey: (ApplicationEntity) -> Unit
) {
    val context = LocalContext.current
    var keyName by remember { mutableStateOf("") }
    var applicant by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var submittedId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("申请 Key", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            Text(
                "填好提交后会拿到一个申请编号，等管理员审核通过，" +
                    "凭编号在这里查到你的 Key，再加入 Key 列表就能收推送了。",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 刚提交完：把申请编号大字显示出来，并提醒保存。
        submittedId?.let { id ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("申请已提交", fontWeight = FontWeight.Bold)
                        Text("你的申请编号：", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(id, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        Text(
                            "编号已保存在本机“我的申请”里，不用自己记。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = { copyText(context, id) }) {
                            Text("复制申请编号")
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = keyName, onValueChange = { keyName = it },
                    label = { Text("Key 名称 *") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = applicant, onValueChange = { applicant = it },
                    label = { Text("申请人 *") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = contact, onValueChange = { contact = it },
                    label = { Text("联系方式") },
                    placeholder = { Text("比如微信号 / 手机号，方便管理员联系你") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = purpose, onValueChange = { purpose = it },
                    label = { Text("用途说明 *") },
                    placeholder = { Text("这个 Key 打算用来推什么消息") },
                    modifier = Modifier.fillMaxWidth(), minLines = 2
                )
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("备注") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Button(
                    onClick = {
                        onSubmit(keyName, applicant, contact, purpose, note) { id ->
                            submittedId = id
                            keyName = ""; applicant = ""; contact = ""; purpose = ""; note = ""
                        }
                    },
                    enabled = keyName.isNotBlank() && applicant.isNotBlank() && purpose.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("提交申请") }
            }
        }

        item {
            Text("我的申请", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        if (applications.isEmpty()) {
            item {
                Text("还没有申请过。", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(applications, key = { it.id }) { app ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(app.name, fontWeight = FontWeight.Bold)
                            Text(
                                when (app.status) {
                                    "approved" -> "已通过"
                                    "rejected" -> "已拒绝"
                                    else -> "待审核"
                                },
                                color = when (app.status) {
                                    "approved" -> MaterialTheme.colorScheme.primary
                                    "rejected" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Text(
                            "编号：${app.id}",
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (app.status == "rejected" && app.rejectReason.isNotBlank()) {
                            Text("原因：${app.rejectReason}")
                        }
                        if (app.status == "approved" && !app.issuedKey.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("你的 Key：", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                app.issuedKey,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { copyText(context, app.issuedKey) }) {
                                    Text("复制 Key")
                                }
                                if (!app.addedToKeys) {
                                    Button(onClick = { onAddIssuedKey(app) }) {
                                        Text("加入 Key 列表")
                                    }
                                } else {
                                    Text(
                                        "已加入 Key 列表",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { onRefresh(app.id) }) {
                                Text("查询进度")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("复制", text))
}
