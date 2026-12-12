package xyz.push0515364.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** 一个已注册的 Key（对应一台设备：本机）。 */
@Entity(tableName = "keys")
data class KeyEntity(
    /** Key 本身（即 device_key）。 */
    @PrimaryKey val key: String,
    /** 显示名（用户自己起的，比如“web test”）。 */
    val name: String,
    /** 注册时用的本机设备 ID。 */
    val deviceId: String,
    /** 服务端是否已确认绑定。 */
    val registered: Boolean = false,
    /** 轮询收件箱时用到的游标：上次收到的最后一条消息 id。 */
    val lastMessageId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * 一条 Key 申请。
 * 申请编号（app_xxx）和获批后下发的 Key 都存在这里，重启、重装（备份开启时）都不会丢。
 */
@Entity(tableName = "applications")
data class ApplicationEntity(
    /** 申请编号，如 app_xxxxxxxxxx（服务端返回，查询进度就凭它）。 */
    @PrimaryKey val id: String,
    /** Key 名称。 */
    val name: String,
    val applicant: String,
    val contact: String,
    val purpose: String,
    val note: String,
    /** pending / approved / rejected */
    val status: String = "pending",
    /** 审核通过后服务端下发的 Key；未通过时为空。 */
    val issuedKey: String? = null,
    val rejectReason: String = "",
    /** 获批后是否已加入 Key 列表。 */
    val addedToKeys: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/** 一条收到的推送消息（来自 /android/inbox）。 */
@Entity(tableName = "messages")
data class MessageEntity(
    /** 服务端消息 id（收件箱里的唯一标识，也用作轮询游标）。 */
    @PrimaryKey val id: String,
    /** 它属于哪个 Key。 */
    val keyValue: String,
    /** 该 Key 的显示名（收到时快照，Key 改名后旧消息仍显示当时的名字）。 */
    val keyName: String,
    val title: String,
    val body: String,
    val group: String = "",
    val url: String = "",
    /** 服务端时间戳（毫秒）。 */
    val time: Long,
    val read: Boolean = false,
    /**
     * 本地是否已删除（软删除）。
     * 删除时不真的删行，只打这个标记并把正文清空：
     * 行还在，刷新 / 轮询再拉到同一条 id 时会被 IGNORE 挡住，
     * 所以删掉的消息不会「刷新一下又回来了」。
     */
    val deleted: Boolean = false
)

@Dao
interface KeyDao {
    @Query("SELECT * FROM keys ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<KeyEntity>>

    @Query("SELECT * FROM keys ORDER BY createdAt ASC")
    suspend fun getAll(): List<KeyEntity>

    @Query("SELECT * FROM keys WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): KeyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(key: KeyEntity)

    @Update
    suspend fun update(key: KeyEntity)

    @Delete
    suspend fun delete(key: KeyEntity)

    @Query("DELETE FROM keys WHERE `key` = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface ApplicationDao {
    @Query("SELECT * FROM applications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ApplicationEntity>>

    @Query("SELECT * FROM applications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ApplicationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ApplicationEntity)

    @Update
    suspend fun update(app: ApplicationEntity)

    @Delete
    suspend fun delete(app: ApplicationEntity)
}

@Dao
interface MessageDao {
    /** 列表里只显示没被删掉的。 */
    @Query("SELECT * FROM messages WHERE deleted = 0 ORDER BY time DESC, id DESC")
    fun observeAll(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): MessageEntity?

    /** 包含已删除的行：用来判断某条 id 是否已经见过（防重复插入 / 防删除后复活）。 */
    @Query("SELECT id FROM messages")
    suspend fun getAllIds(): List<String>

    /**
     * 批量插入，返回每行插入后的 rowId：命中同 id（含已删除的）返回 -1。
     * 调用方靠这个过滤，避免给「刚删掉的消息」再弹一次通知。
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(messages: List<MessageEntity>): List<Long>

    @Query("UPDATE messages SET `read` = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE messages SET `read` = 1 WHERE deleted = 0")
    suspend fun markAllRead()

    /** 单条删除：软删除，正文清空，行留着占位。 */
    @Query(
        "UPDATE messages SET deleted = 1, title = '', body = '', `group` = '', url = '' " +
            "WHERE id = :id"
    )
    suspend fun markDeleted(id: String)

    /** 全部清除（批量）：同样只打标记，刷新不会复活。 */
    @Query(
        "UPDATE messages SET deleted = 1, title = '', body = '', `group` = '', url = '' " +
            "WHERE deleted = 0"
    )
    suspend fun markAllDeleted()

    /** 清除早于 sinceMillis 的消息：用于「清除 1 天 / 5 天前的记录」。 */
    @Query(
        "UPDATE messages SET deleted = 1, title = '', body = '', `group` = '', url = '' " +
            "WHERE deleted = 0 AND time < :sinceMillis"
    )
    suspend fun markDeletedBefore(sinceMillis: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE `read` = 0 AND deleted = 0")
    fun observeUnreadCount(): Flow<Int>
}
