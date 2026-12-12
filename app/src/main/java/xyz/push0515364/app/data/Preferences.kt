package xyz.push0515364.app.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * 设备 ID 与设置（DataStore）。
 *
 * 设备 ID：首次打开 App 时生成一个 UUID，之后一直用它。
 * 它就是 /android/register 和 /android/inbox 里传的 deviceId，
 * 一个 Key 同一时间只对应这一台设备。
 */
class AppPreferences(private val context: Context) {

    companion object {
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        private val KEY_DEVICE_NAME = stringPreferencesKey("device_name")
        private val KEY_POLL_INTERVAL = intPreferencesKey("poll_interval_seconds")
        private val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        private val KEY_VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        private val KEY_SERVICE_RUNNING = booleanPreferencesKey("service_running")
        private val KEY_RINGTONE_URI = stringPreferencesKey("ringtone_uri")

        const val DEFAULT_POLL_INTERVAL_SECONDS = 30
    }

    /** 设备 ID：没有就生成一个并存下来（UUID，符合服务端 deviceId 规则）。 */
    suspend fun getDeviceId(): String {
        val existing = context.dataStore.data.first()[KEY_DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        context.dataStore.edit { prefs -> prefs[KEY_DEVICE_ID] = generated }
        return generated
    }

    val deviceIdFlow: Flow<String?> =
        context.dataStore.data.map { prefs -> prefs[KEY_DEVICE_ID] }

    /** 设备名：默认取机型（Build.MODEL），注册时顺手告诉服务端，方便在后台认出是哪台设备。 */
    suspend fun getDeviceName(): String {
        val existing = context.dataStore.data.first()[KEY_DEVICE_NAME]
        if (!existing.isNullOrBlank()) return existing
        val model = Build.MODEL ?: "Android"
        context.dataStore.edit { prefs -> prefs[KEY_DEVICE_NAME] = model }
        return model
    }

    suspend fun setDeviceName(name: String) {
        context.dataStore.edit { prefs -> prefs[KEY_DEVICE_NAME] = name }
    }

    val pollIntervalFlow: Flow<Int> =
        context.dataStore.data.map { prefs ->
            prefs[KEY_POLL_INTERVAL] ?: DEFAULT_POLL_INTERVAL_SECONDS
        }

    suspend fun setPollInterval(seconds: Int) {
        context.dataStore.edit { prefs -> prefs[KEY_POLL_INTERVAL] = seconds }
    }

    val soundEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { prefs -> prefs[KEY_SOUND_ENABLED] ?: true }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_SOUND_ENABLED] = enabled }
    }

    val vibrationEnabledFlow: Flow<Boolean> =
        context.dataStore.data.map { prefs -> prefs[KEY_VIBRATION_ENABLED] ?: true }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_VIBRATION_ENABLED] = enabled }
    }

    /** 前台服务是否正在运行（重启后靠它决定要不要自动恢复）。 */
    val serviceRunningFlow: Flow<Boolean> =
        context.dataStore.data.map { prefs -> prefs[KEY_SERVICE_RUNNING] ?: false }

    suspend fun setServiceRunning(running: Boolean) {
        context.dataStore.edit { prefs -> prefs[KEY_SERVICE_RUNNING] = running }
    }

    /** 自定义铃声的 URI（空 = 系统默认通知音）。 */
    val ringtoneUriFlow: Flow<String?> =
        context.dataStore.data.map { prefs -> prefs[KEY_RINGTONE_URI] }

    suspend fun setRingtoneUri(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(KEY_RINGTONE_URI) else prefs[KEY_RINGTONE_URI] = uri
        }
    }
}
