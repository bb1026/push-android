package xyz.push0515364.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import xyz.push0515364.app.network.PushApi

/**
 * App 的数据层：Room（Key / 申请 / 消息）+ DataStore（设备 ID、设置）+ 服务端接口。
 * 所有网络调用内部统一切到 Dispatchers.IO：
 * ViewModel 用的是 viewModelScope（主线程），OkHttp 的同步 execute 如果在主线程
 * 跑会抛 NetworkOnMainThreadException，所以注册 / 解绑 / 拉收件箱 / 申请 / 测试推送
 * 都不能直接在主线程调用。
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
        val result = withContext(Dispatchers.IO) { api.register(cleanKey, deviceId, deviceName) }
        return when (val r = result) {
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
        try {
            withContext(Dispatchers.IO) { api.unregister(key, deviceId) }
        } catch (e: Exception) { /* ignore */ }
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
                withContext(Dispatchers.IO) {
                    api.inbox(keyEntity.key, deviceId, keyEntity.lastMessageId)
                }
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
                        // 只有真正插进去的行才弹通知：库里已有的（含用户删掉的墓碑行）
                        // 会被 IGNORE，rowId 是 -1，不会再打扰用户。
                        val rowIds = db.messageDao().insertAll(entities)
                        val inserted = entities.filterIndexed { index, _ ->
                            rowIds.getOrNull(index) != null && rowIds[index] != -1L
                        }
                        newMessages.addAll(inserted)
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
        val result = withContext(Dispatchers.IO) {
            api.apply(keyName, applicant, contact, purpose, note)
        }
        return when (val r = result) {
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
        val result = withContext(Dispatchers.IO) { api.applicationStatus(id) }
        return when (val r = result) {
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

    /** 单条删除：软删除，刷新 / 轮询不会再把它拉回来。 */
    suspend fun deleteMessage(message: MessageEntity) = db.messageDao().markDeleted(message.id)

    /** 批量清除全部历史：软删除，同样不会被刷新复活。 */
    suspend fun clearMessages() = db.messageDao().markAllDeleted()

    /** 清除 N 天前的记录（days = 1 / 5）；days <= 0 时等于全部清除。 */
    suspend fun clearMessagesOlderThan(days: Int): Int = withContext(Dispatchers.IO) {
        if (days <= 0) {
            db.messageDao().markAllDeleted()
            return@withContext -1
        }
        val cutoff = System.currentTimeMillis() - days.toLong() * 24 * 60 * 60 * 1000
        db.messageDao().markDeletedBefore(cutoff)
        0
    }

    /**
     * 手动刷新历史：不带游标重新拉一次最近 20 条（after 为空），
     * 已存在的消息按 id 去重（DAO 是 IGNORE），所以重复点刷新不会产生重复记录。
     * 返回新增条数。
     */
    suspend fun refreshInbox(): Int = withContext(Dispatchers.IO) {
        val deviceId = deviceId()
        var added = 0
        for (keyEntity in db.keyDao().getAll()) {
            if (!keyEntity.registered) continue
            val result = try {
                api.inbox(keyEntity.key, deviceId, "")
            } catch (e: Exception) {
                continue
            }
            when (result) {
                is PushApi.ApiResult.Ok -> {
                    val messages = result.value
                    if (messages.isEmpty()) continue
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
                    // 先算出真正新增的条数（库里已有的不重复插入）。
                    // 注意：用户删掉的消息行还在库里（deleted = 1 的墓碑），
                    // 所以这里的 id 集合天然包含它们，刷新不会让删掉的消息复活。
                    val existingIds = db.messageDao().getAllIds().toHashSet()
                    val fresh = entities.filter { it.id !in existingIds }
                    if (fresh.isNotEmpty()) {
                        val rowIds = db.messageDao().insertAll(fresh)
                        added += rowIds.count { it != -1L }
                    }
                    // 游标推进到这次最后一条，避免下次轮询重复拉。
                    val last = messages.last().id
                    if (last.isNotBlank()) {
                        db.keyDao().update(keyEntity.copy(lastMessageId = last))
                    }
                }
                is PushApi.ApiResult.Err -> Unit
            }
        }
        added
    }

    // ---- 测试推送 ----
    suspend fun sendTest(key: String): String? {
        val result = withContext(Dispatchers.IO) { api.sendTest(key) }
        return when (val r = result) {
            is PushApi.ApiResult.Ok -> null
            is PushApi.ApiResult.Err -> r.message
        }
    }
}
