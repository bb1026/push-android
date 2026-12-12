package xyz.push0515364.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 推送参数与常见问题（首页“文档与示例”打开）。
 *
 * 1.0.8：每个示例右侧加了「复制」按钮，标题右边还有「复制全部示例」，
 *        点一下直接进剪贴板，不用手动选中长按。
 */
@Composable
fun DocsScreen() {
    val scrollState = rememberScrollState()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    // 三段示例的纯文本，复制时用同一份，避免屏幕上显示的和复制到的内容不一致。
    val getExample = "https://push.0515364.xyz/你的KEY/标题/内容?group=example&ttl=600"
    val formExample = "curl -X POST https://push.0515364.xyz/你的KEY \\\n" +
        "  -d \"title=标题\" -d \"body=内容\" -d \"group=example\" -d \"ttl=600\""
    val jsonExample = "curl -X POST https://push.0515364.xyz/push \\\n" +
        "  -H \"Content-Type: application/json\" \\\n" +
        "  -d '{\"device_key\": \"你的KEY\", \"title\": \"标题\", \"body\": \"内容\", " +
        "\"group\": \"example\", \"ttl\": 600}'"

    fun copy(text: String, label: String) {
        clipboard.setText(AnnotatedString(text))
        Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("推送参数", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            // 一次把三段示例全复制走，方便贴到电脑上改。
            TextButton(
                onClick = {
                    copy(
                        listOf(getExample, formExample, jsonExample).joinToString("\n\n"),
                        "全部示例"
                    )
                }
            ) { Text("复制全部示例") }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "给一个 Key 发推送，有三种方式（把“你的KEY”换成自己的 Key）：",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        Text("1. GET 方式", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        CodeBlock(code = getExample, onCopy = { copy(getExample, " GET 示例") })

        Spacer(modifier = Modifier.height(12.dp))
        Text("2. POST 表单方式", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        CodeBlock(code = formExample, onCopy = { copy(formExample, "表单示例") })

        Spacer(modifier = Modifier.height(12.dp))
        Text("3. POST JSON 方式", fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        CodeBlock(code = jsonExample, onCopy = { copy(jsonExample, "JSON 示例") })

        Spacer(modifier = Modifier.height(12.dp))
        Text("参数说明", fontWeight = FontWeight.Bold)
        Text(
            "· title：标题（不填就只显示内容）\n" +
                "· body：正文\n" +
                "· group：分组，同一分组的消息会折叠在一起\n" +
                "· ttl：消息在服务端保留的秒数（默认 600）\n" +
                "· url：点通知后打开的链接"
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text("常见问题", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Q：收不到推送怎么办？\n" +
                "A：先检查三点：① 后台服务是不是开着（设置里看）；" +
                "② 通知权限开了没有（首页上有状态）；" +
                "③ Key 是不是已经注册到这台设备（服务器列表里看“已绑定”）。\n" +
                "如果都没问题，点首页的“发送测试”试一次。\n\n" +
                "Q：换手机了怎么办？\n" +
                "A：新手机上装好 App、添加同一个 Key，注册时会顶掉旧手机的绑定，" +
                "之后通知就只发到新手机。旧手机上的 Key 可以删掉。\n\n" +
                "Q：一个 Key 能绑几台设备？\n" +
                "A：一台。一个 Key 同一时间只对应一台设备，" +
                "后注册的会顶掉先注册的。\n\n" +
                "Q：申请的 Key 多久能批下来？\n" +
                "A：看管理员什么时候审核。在申请页面点“查询进度”就能看到，" +
                "通过后会直接显示 Key，点“加入 Key 列表”就能用。\n\n" +
                "Q：消息在服务端存多久？\n" +
                "A：收件箱最多 50 条、7 天过期。App 轮询时会把消息存到本机，" +
                "本机的历史消息一直保留，直到你手动清空。"
        )
    }
}

/** 一段等宽示例代码 + 右上角复制按钮。 */
@Composable
private fun CodeBlock(code: String, onCopy: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 4.dp, end = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                code,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onCopy, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "复制",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}