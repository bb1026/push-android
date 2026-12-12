package xyz.push0515364.app.network

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * push.0515364.xyz 的接口（和服务端 mgmt.js 保持一致）。
 *
 * - POST /android/register {key, deviceId, deviceName} -> {ok, key, deviceId}
 *   一个 Key 同一时间只绑一台设备；后注册的顶掉先注册的。
 *   Key 不存在 404、已停用 403、设备 ID 不合法 400。
 * - POST /android/unregister {key, deviceId} -> {ok}
 * - GET /android/inbox?key=..&deviceId=..&after=<消息 id>
 *   -> {ok, messages: [{id, title, body, group, url, time}]}
 *   deviceId 必须和 Key 绑定的那台一致，否则 403。
 * - POST /apply：注意是 multipart 表单（key_name / applicant / contact /
 *   purpose / note），返回的是 HTML 页面，申请编号 app_xxx 在页面里，
 *   需要从 HTML 中解析出来。
 * - GET /apply/status?id=app_xxx
 *   -> {ok, application: {id, name, status, issuedKey, rejectReason, createdAt}}
 *   status: pending / approved / rejected；issuedKey 只有 approved 时才有。
 * - POST /push {device_key, title, body}：发一条测试推送。
 */
class PushApi {

    companion object {
        const val BASE_URL = "https://push.0515364.xyz"
    }

    private val client = OkHttpClient.Builder()
        // 固定 HTTP/1.1：部分自建服务端 / 反向代理对 HTTP/2 协商不稳定，
        // 之前出现过偶发拉取失败，这里强制走 1.1。
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    sealed class ApiResult<out T> {
        data class Ok<T>(val value: T) : ApiResult<T>()
        data class Err(val message: String) : ApiResult<Nothing>()
    }

    data class InboxMessage(
        val id: String,
        val title: String,
        val body: String,
        val group: String,
        val url: String,
        val time: Long
    )

    data class ApplicationStatus(
        val id: String,
        val name: String,
        val status: String,
        val issuedKey: String?,
        val rejectReason: String,
        val createdAt: Long
    )

    private fun postJson(path: String, json: JSONObject): ApiResult<JSONObject> {
        return try {
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url(BASE_URL + path).post(body).build()
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
                if (obj.optBoolean("ok", false)) {
                    ApiResult.Ok(obj)
                } else {
                    val msg = obj.optString("message", "").ifBlank {
                        "请求失败（HTTP ${resp.code}）"
                    }
                    ApiResult.Err(msg)
                }
            }
        } catch (e: Exception) {
            ApiResult.Err("网络错误：${e.message ?: "未知错误"}")
        }
    }

    /** 绑定 Key ↔ 设备 ID。 */
    fun register(key: String, deviceId: String, deviceName: String): ApiResult<Unit> {
        val json = JSONObject()
            .put("key", key)
            .put("deviceId", deviceId)
            .put("deviceName", deviceName)
        return when (val r = postJson("/android/register", json)) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> ApiResult.Err(r.message)
        }
    }

    /** 解绑（只删匹配的那台设备）。 */
    fun unregister(key: String, deviceId: String): ApiResult<Unit> {
        val json = JSONObject()
            .put("key", key)
            .put("deviceId", deviceId)
        return when (val r = postJson("/android/unregister", json)) {
            is ApiResult.Ok -> ApiResult.Ok(Unit)
            is ApiResult.Err -> ApiResult.Err(r.message)
        }
    }

    /** 拉这台设备的新消息。after 为空时返回最近 20 条。 */
    fun inbox(key: String, deviceId: String, after: String): ApiResult<List<InboxMessage>> {
        return try {
            val url = StringBuilder(BASE_URL + "/android/inbox?key=" + key + "&deviceId=" + deviceId)
            if (after.isNotBlank()) url.append("&after=").append(after)
            val request = Request.Builder().url(url.toString()).get().build()
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
                if (!obj.optBoolean("ok", false)) {
                    return ApiResult.Err(obj.optString("message", "拉取失败（HTTP ${resp.code}）"))
                }
                val list = mutableListOf<InboxMessage>()
                val arr = obj.optJSONArray("messages")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val m = arr.getJSONObject(i)
                        list.add(
                            InboxMessage(
                                id = m.optString("id"),
                                title = m.optString("title"),
                                body = m.optString("body"),
                                group = m.optString("group"),
                                url = m.optString("url"),
                                time = m.optLong("time", System.currentTimeMillis())
                            )
                        )
                    }
                }
                ApiResult.Ok(list)
            }
        } catch (e: Exception) {
            ApiResult.Err("网络错误：${e.message ?: "未知错误"}")
        }
    }

    /**
     * 提交 Key 申请。
     * 服务端接收的是 multipart 表单，成功后返回 HTML 页面，申请编号在
     * `<p class="big">app_xxx</p>` 里，这里用正则把它抠出来。
     * 申请通道关闭时页面里会写“申请通道目前已关闭”。
     */
    fun apply(
        keyName: String,
        applicant: String,
        contact: String,
        purpose: String,
        note: String
    ): ApiResult<String> {
        return try {
            val form = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("key_name", keyName)
                .addFormDataPart("applicant", applicant)
                .addFormDataPart("contact", contact)
                .addFormDataPart("purpose", purpose)
                .addFormDataPart("note", note)
                .build()
            val request = Request.Builder().url(BASE_URL + "/apply").post(form).build()
            client.newCall(request).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                if (html.contains("申请通道目前已关闭")) {
                    return ApiResult.Err("申请通道目前已关闭，暂时不能提交申请")
                }
                if (html.contains("请把带 * 的必填项填完整")) {
                    return ApiResult.Err("请把带 * 的必填项填完整：Key 名称、申请人、用途说明")
                }
                // 成功页：<p class="big">app_xxxxxxxxxx</p>
                val big = Regex("<p class=\"big\">\\s*(app_[A-Za-z0-9]+)\\s*</p>").find(html)
                val id = big?.groupValues?.getOrNull(1)
                    ?: Regex("app_[A-Za-z0-9]{10}").find(html)?.value
                if (id.isNullOrBlank()) {
                    return ApiResult.Err("提交后没拿到申请编号，请稍后在申请页查询")
                }
                ApiResult.Ok(id)
            }
        } catch (e: Exception) {
            ApiResult.Err("网络错误：${e.message ?: "未知错误"}")
        }
    }

    /** 用申请编号查进度。 */
    fun applicationStatus(id: String): ApiResult<ApplicationStatus> {
        return try {
            val request = Request.Builder()
                .url(BASE_URL + "/apply/status?id=" + id)
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
                if (!obj.optBoolean("ok", false)) {
                    return ApiResult.Err(obj.optString("message", "查不到这个申请编号"))
                }
                val a = obj.getJSONObject("application")
                ApiResult.Ok(
                    ApplicationStatus(
                        id = a.optString("id"),
                        name = a.optString("name"),
                        status = a.optString("status"),
                        issuedKey = if (a.isNull("issuedKey")) null else a.optString("issuedKey"),
                        rejectReason = a.optString("rejectReason"),
                        createdAt = a.optLong("createdAt", 0L)
                    )
                )
            }
        } catch (e: Exception) {
            ApiResult.Err("网络错误：${e.message ?: "未知错误"}")
        }
    }

    /** 发一条测试推送（走 /push 接口，标题“测试推送”）。 */
    fun sendTest(key: String): ApiResult<Unit> {
        return try {
            val json = JSONObject()
                .put("device_key", key)
                .put("title", "测试推送")
                .put("body", "这是一条来自安卓 App 的测试推送")
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url(BASE_URL + "/push").post(body).build()
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val obj = try { JSONObject(text) } catch (e: Exception) { JSONObject() }
                val code = obj.optInt("code", resp.code)
                if (code == 200) ApiResult.Ok(Unit)
                else ApiResult.Err(obj.optString("message", "发送失败（$code）"))
            }
        } catch (e: Exception) {
            ApiResult.Err("网络错误：${e.message ?: "未知错误"}")
        }
    }
}
