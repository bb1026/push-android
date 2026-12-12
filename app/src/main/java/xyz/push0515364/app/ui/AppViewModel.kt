package xyz.push0515364.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import xyz.push0515364.app.PushApplication
import xyz.push0515364.app.data.ApplicationEntity
import xyz.push0515364.app.data.KeyEntity
import xyz.push0515364.app.data.MessageEntity
import xyz.push0515364.app.data.PushRepository
import xyz.push0515364.app.service.PollService

/**
 * 全局 ViewModel：各页面共用（Key / 申请 / 消息 / 设置）。
 * 一次性提示（成功/失败）走 eventFlow，页面里用 Snackbar 显示。
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repo: PushRepository = (application as PushApplication).repository

    val keys: StateFlow<List<KeyEntity>> = repo.keysFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val applications: StateFlow<List<ApplicationEntity>> = repo.applicationsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val messages: StateFlow<List<MessageEntity>> = repo.messagesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )
    val unreadCount: StateFlow<Int> = repo.unreadCountFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), 0
    )
    val deviceId: StateFlow<String?> = repo.prefs.deviceIdFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )
    val pollInterval: StateFlow<Int> = repo.prefs.pollIntervalFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000),
        xyz.push0515364.app.data.AppPreferences.DEFAULT_POLL_INTERVAL_SECONDS
    )
    val soundEnabled: StateFlow<Boolean> = repo.prefs.soundEnabledFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), true
    )
    val vibrationEnabled: StateFlow<Boolean> = repo.prefs.vibrationEnabledFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), true
    )
    val serviceRunning: StateFlow<Boolean> = repo.prefs.serviceRunningFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )
    val ringtoneUri: StateFlow<String?> = repo.prefs.ringtoneUriFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    private fun emit(message: String) {
        viewModelScope.launch { _events.emit(message) }
    }

    /** 确保设备 ID 已生成（首次打开时生成 UUID）。 */
    fun ensureDeviceId() {
        viewModelScope.launch { repo.deviceId() }
    }

    fun addKey(name: String, key: String, onDone: () -> Unit) {
        viewModelScope.launch {
            val err = repo.addKey(name, key)
            if (err == null) {
                emit("Key 已添加并注册到这台设备")
                onDone()
            } else {
                emit(err)
            }
        }
    }

    fun removeKey(key: String) {
        viewModelScope.launch {
            repo.removeKey(key)
            emit("已删除并解绑")
        }
    }

    fun submitApplication(
        keyName: String,
        applicant: String,
        contact: String,
        purpose: String,
        note: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            val (id, err) = repo.submitApplication(keyName, applicant, contact, purpose, note)
            if (id != null) {
                emit("申请已提交，申请编号：$id")
                onDone(id)
            } else {
                emit(err ?: "提交失败")
            }
        }
    }

    fun refreshApplication(id: String) {
        viewModelScope.launch {
            val updated = repo.refreshApplication(id)
            if (updated == null) {
                emit("查询失败，请检查网络或申请编号")
            } else when (updated.status) {
                "approved" -> emit("已通过审核，Key 已下发")
                "rejected" -> emit("申请未通过：${updated.rejectReason.ifBlank { "未说明原因" }}")
                else -> emit("还在等待管理员审核")
            }
        }
    }

    fun addIssuedKey(application: ApplicationEntity) {
        viewModelScope.launch {
            val err = repo.addIssuedKey(application)
            if (err == null) emit("Key 已加入列表并注册到这台设备")
            else emit(err)
        }
    }

    fun sendTest(key: String) {
        viewModelScope.launch {
            val err = repo.sendTest(key)
            if (err == null) emit("测试推送已发出，请留意通知")
            else emit(err)
        }
    }

    fun markMessageRead(id: String) {
        viewModelScope.launch { repo.markMessageRead(id) }
    }

    fun markAllRead() {
        viewModelScope.launch { repo.markAllRead() }
    }

    fun deleteMessage(message: MessageEntity) {
        viewModelScope.launch { repo.deleteMessage(message) }
    }

    /** 手动刷新历史消息：重新拉一次收件箱最近 20 条。 */
    fun refreshMessages() {
        viewModelScope.launch {
            val added = repo.refreshInbox()
            if (added > 0) emit("已刷新，新增 $added 条消息")
            else emit("已刷新，没有新消息")
        }
    }

    /** days = 1 / 5 表示清除 N 天前的记录；days <= 0 表示全部清除。 */
    fun clearMessages(days: Int = 0) {
        viewModelScope.launch {
            repo.clearMessagesOlderThan(days)
            emit(if (days <= 0) "历史消息已全部清除" else "已清除 $days 天前的历史消息")
        }
    }

    fun setPollInterval(seconds: Int) {
        viewModelScope.launch { repo.prefs.setPollInterval(seconds) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.setSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.setVibrationEnabled(enabled) }
    }

    fun setRingtoneUri(uri: String?) {
        viewModelScope.launch { repo.prefs.setRingtoneUri(uri) }
    }

    fun startService() {
        PollService.start(getApplication())
        emit("后台轮询服务已启动")
    }

    fun stopService() {
        PollService.stop(getApplication())
        emit("后台轮询服务已停止")
    }
}
