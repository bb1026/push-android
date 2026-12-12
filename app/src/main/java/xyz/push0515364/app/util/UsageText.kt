package xyz.push0515364.app.util

/**
 * 用法示例（和服务端首页、申请页的文案保持一致）。
 * 注意：示例里永远只放用户自己的 Key，绝不放别人的。
 */
object UsageText {

    const val BASE_URL = "https://push.0515364.xyz"

    enum class Mode { GET, POST, JSON }

    fun example(key: String, mode: Mode): String {
        return when (mode) {
            Mode.GET -> "curl -X GET \"$BASE_URL/$key/标题/内容?group=example&ttl=600\""
            Mode.POST -> "curl -X POST $BASE_URL/$key \\\n" +
                "  -d \"title=标题\" \\\n" +
                "  -d \"body=内容\" \\\n" +
                "  -d \"group=example\" \\\n" +
                "  -d \"ttl=600\""
            Mode.JSON -> "curl -X POST $BASE_URL/push \\\n" +
                "  -H \"Content-Type: application/json\" \\\n" +
                "  -d '{\"device_key\": \"$key\", \"title\": \"标题\", \"body\": \"内容\", \"group\": \"example\", \"ttl\": 600}'"
        }
    }

    /** 掩码显示 Key：前 4 后 4，中间省略。 */
    fun maskKey(key: String): String {
        return if (key.length <= 8) key else key.take(4) + "…" + key.takeLast(4)
    }
}
