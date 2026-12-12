package xyz.push0515364.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import xyz.push0515364.app.network.PushApi

/**
 * App 的数据层：Room（Key / 申请 / 消息）+ DataStore（设备 ID、设置）+ 服务端接口。
 * 所有网络调用都在 IO 线程由调用方调度（ViewModel / 前台服务）。
 */
class PushRepository(context: Context) {

    private val appContext = context.applicationContext
    val db: AppDatabase = AppDatabase.get(appContext)
    val prefs = AppPreferences(appContext)
    val api = PushApi()

    // ---- 设备 ID ----
    suspend fun deviceId(): String = prefs.getDeviceId()
    suspend fun deviceName(): String = prefs.getDeviceName()

    // ---- Key ----
    val keysFlow: Flow<List<KeyEntity>> = db.keyDao().observeAll()

    suspend fun keys(): List<KeyEntity> = db.keyDao().getAll()

    /**
     * 添加一个 Key：先在服务端把 Key 和本机设备 ID 绑在一起，
     * 成功后才存进本地数据库（registered = true）。
     * 返回 null 表示成功，否则是错误原因。
     */
    suspend fun addKey(name: String, key: String): String? {
        val cleanKey = key.trim()
        if (cleanKey.length < 4) return "Key 太短了，请检查是否输错"
        val deviceId = deviceId()
        val deviceName = deviceName()
        return when (val r = api.register(cleanKey, deviceId, deviceName)) {
            is PushApi.ApiResult.Ok -> {
                db.keyDao().upsert(
                    KeyEntity(
                        key = cleanKey,
                        name = name.trim().ifBlank { cleanKey.take(4) + "…" + cleanKey.takeLast(4) },
                        deviceId = deviceId,
                        registered = true
                    )
                )
                null
            }
            is PushApi.ApiResult.Err -> r.message
        }
    }

    /** 删除一个 Key：先在服务端解绑，再删本地记录。 */
    suspend fun removeKey(key: String) {
        val entity = db.keyDao().getByKey(key)
        val deviceId = entity?.deviceId ?: deviceId()
        // 解绑失败也不阻塞本地删除（比如服务端已经解绑过了）。
        try { api.unregister(key, deviceId) } catch (e: Exception) { /* ignore */ }
        db.keyDao().deleteByKey(key)
    }

    // ---- 轮询 ----
    /**
     * 对每个已注册的 Key 拉一次收件箱，把新消息存进数据库并返回它们
     * （调用方负责弹系统通知）。拉取失败的 Key 会被跳过，下次再试。
     */
    suspend fun pollOnce(): List<MessageEntity> {
        val deviceId = deviceId()
        val newMessages = mutableListOf<MessageEntity>()
        for (keyEntity in db.keyDao().getAll()) {
            if (!keyEntity.registered) continue
            val result = try {
                api.inbox(keyEntity.key, deviceId, keyEntity.lastMessageId)
            } catch (e: Exception) {
                continue
            }
            when (result) {
                is PushApi.ApiResult.Ok -> {
                    val messages = result.value
                    if (messages.isNotEmpty()) {
                        val entities = messages.map { m ->
                            MessageEntity(
                                id = m.id,
                                keyValue = keyEntity.key,
                                keyName = keyEntity.name,
                                title = m.title.ifBlank { "新消息" },
                                body = m.body,
                                group = m.group,
                                url = m.url,
                                time = m.time
                            )
                        }
                        db.messageDao().insertAll(entities)
                        newMessages.addAll(entities)
                        // 游标前进到最后一条消息。
                        db.keyDao().update(keyEntity.copy(lastMessageId = messages.last().id))
                    }
                }
                is PushApi.ApiResult.Err -> {
                    // 403（比如 Key 在后台被解绑了）就标记为未注册，下次不再轮询它。
                    if (result.message.contains("不一致") || result.message.contains("还没有绑定")) {
                        db.keyDao().update(keyEntity.copy(registered = false))
                    }
                }
            }
        }
        return newMessages
    }

    // ---- 申请 ----
    val applicationsFlow: Flow<List<ApplicationEntity>> = db.applicationDao().observeAll()

    /**
     * 提交申请。成功返回申请编号（已存进数据库），失败返回错误原因。
     * 注意：服务端返回的是 HTML 页面，申请编号从页面里解析出来。
     */
    suspend fun submitApplication(
        keyName: String,
        applicant: String,
        contact: String,
        purpose: String,
        note: String
    ): Pair<String?, String?> {
        return when (val r = api.apply(keyName, applicant, contact, purpose, note)) {
            is PushApi.ApiResult.Ok -> {
                val id = r.value
                db.applicationDao().upsert(
                    ApplicationEntity(
                        id = id,
                        name = keyName.trim(),
                        applicant = applicant.trim(),
                        contact = contact.trim(),
                        purpose = purpose.trim(),
                        note = note.trim(),
                        status = "pending"
                    )
                )
                Pair(id, null)
            }
            is PushApi.ApiResult.Err -> Pair(null, r.message)
        }
    }

    /**
     * 查一条申请的进度，更新本地记录。
     * 返回更新后的申请；如果刚获批且有 Key，调用方可以提示用户加入 Key 列表。
     */
    suspend fun refreshApplication(id: String): ApplicationEntity? {
        val local = db.applicationDao().getById(id) ?: return null
        return when (val r = api.applicationStatus(id)) {
            is PushApi.ApiResult.Ok -> {
                val updated = local.copy(
                    status = r.value.status,
                    issuedKey = r.value.issuedKey ?: local.issuedKey,
                    rejectReason = r.value.rejectReason
                )
                db.applicationDao().update(updated)
                updated
            }
            is PushApi.ApiResult.Err -> null
        }
    }

    /** 获批的 Key 加入 Key 列表（走正常的注册流程）。 */
    suspend fun addIssuedKey(application: ApplicationEntity): String? {
        val key = application.issuedKey ?: return "这条申请还没有下发 Key"
        val err = addKey(application.name, key)
        if (err == null) {
            db.applicationDao().update(application.copy(addedToKeys = true))
        }
        return err
    }

    // ---- 消息 ----
    val messagesFlow: Flow<List<MessageEntity>> = db.messageDao().observeAll()
    val unreadCountFlow: Flow<Int> = db.messageDao().observeUnreadCount()

    suspend fun markMessageRead(id: String) = db.messageDao().markRead(id)
    suspend fun markAllRead() = db.messageDao().markAllRead()
    suspend fun deleteMessage(message: MessageEntity) = db.messageDao().delete(message)
    suspend fun clearMessages() = db.messageDao().deleteAll()

    // ---- 测试推送 ----
    suspend fun sendTest(key: String): String? {
        return when (val r = api.sendTest(key)) {
            is PushApi.ApiResult.Ok -> null
            is PushApi.ApiResult.Err -> r.message
        }
    }
}
