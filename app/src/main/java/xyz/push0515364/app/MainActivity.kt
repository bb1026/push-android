package xyz.push0515364.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import xyz.push0515364.app.ui.AddKeyScreen
import xyz.push0515364.app.ui.ApplyScreen
import xyz.push0515364.app.ui.AppViewModel
import xyz.push0515364.app.ui.DocsScreen
import xyz.push0515364.app.ui.HistoryScreen
import xyz.push0515364.app.ui.KeyListScreen
import xyz.push0515364.app.ui.MessageDetailScreen
import xyz.push0515364.app.ui.ServerScreen
import xyz.push0515364.app.ui.SettingsScreen
import xyz.push0515364.app.ui.theme.PushAppTheme

/**
 * 主界面：底部三个 Tab（服务器 / 历史消息 / 设置），
 * 再加 Key 列表、添加 Key、申请、文档、消息详情这几个子页面。
 */
class MainActivity : ComponentActivity() {

    companion object {
        /** 点通知打开 App 时带的 extra：要打开的那条消息 id。 */
        const val EXTRA_OPEN_MESSAGE_ID = "open_message_id"
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 结果在首页的状态卡上能看到，不用额外处理 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PushAppTheme {
                MainScreen(
                    openMessageId = intent.getStringExtra(EXTRA_OPEN_MESSAGE_ID),
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                this, Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MainScreen(
    openMessageId: String?,
    onRequestNotificationPermission: () -> Unit,
    viewModel: AppViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val keys by viewModel.keys.collectAsState()
    val applications by viewModel.applications.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val deviceId by viewModel.deviceId.collectAsState()
    val pollInterval by viewModel.pollInterval.collectAsState()
    val soundEnabled by viewModel.soundEnabled.collectAsState()
    val vibrationEnabled by viewModel.vibrationEnabled.collectAsState()
    val serviceRunning by viewModel.serviceRunning.collectAsState()
    val ringtoneUri by viewModel.ringtoneUri.collectAsState()

    // 首次打开：生成设备 ID；没给通知权限就申请一次；
    // 有已注册的 Key 且服务没在跑，就自动把后台服务开起来。
    // 只自动开一次（remember 标志位）：用户在设置里手动停掉服务后，
    // 不能一回到首页就又被自动拉起来。
    var autoStartAttempted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        viewModel.ensureDeviceId()
        onRequestNotificationPermission()
    }
    LaunchedEffect(keys, serviceRunning) {
        if (!autoStartAttempted && keys.isNotEmpty() && !serviceRunning) {
            autoStartAttempted = true
            viewModel.startService()
        }
    }
    // 点通知进来：直接打开那条消息，并标记已读。
    LaunchedEffect(openMessageId) {
        if (!openMessageId.isNullOrBlank()) {
            viewModel.markMessageRead(openMessageId)
            navController.navigate("message/$openMessageId")
        }
    }
    // 一次性提示。
    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = currentDestination?.hierarchy?.any { dest ->
        dest.route in listOf("server", "history", "settings")
    } == true

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    listOf(
                        Triple("server", "服务器", Icons.Default.Home),
                        Triple("history", "历史消息", Icons.Default.History),
                        Triple("settings", "设置", Icons.Default.Settings)
                    ).forEach { (route, label, icon) ->
                        NavigationBarItem(
                            selected = currentDestination?.hierarchy?.any { it.route == route } == true,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "server",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("server") {
                ServerScreen(
                    keys = keys,
                    onAddKey = { navController.navigate("add_key") },
                    onOpenKeys = { navController.navigate("keys") },
                    onOpenApply = { navController.navigate("apply") },
                    onOpenDocs = { navController.navigate("docs") },
                    viewModel = viewModel
                )
            }
            composable("history") {
                HistoryScreen(
                    messages = messages,
                    onOpenMessage = { id -> navController.navigate("message/$id") },
                    onDeleteMessage = { viewModel.deleteMessage(it) },
                    onRefresh = { viewModel.refreshMessages() },
                    onClearAll = { viewModel.clearMessages(0) },
                    onClearOlderThan = { days -> viewModel.clearMessages(days) },
                    onMarkAllRead = { viewModel.markAllRead() }
                )
            }
            composable("settings") {
                SettingsScreen(
                    deviceId = deviceId,
                    pollInterval = pollInterval,
                    soundEnabled = soundEnabled,
                    vibrationEnabled = vibrationEnabled,
                    serviceRunning = serviceRunning,
                    ringtoneUri = ringtoneUri,
                    onSetPollInterval = { viewModel.setPollInterval(it) },
                    onSetSoundEnabled = { viewModel.setSoundEnabled(it) },
                    onSetVibrationEnabled = { viewModel.setVibrationEnabled(it) },
                    onStartService = { viewModel.startService() },
                    onStopService = { viewModel.stopService() }
                )
            }
            composable("keys") {
                KeyListScreen(
                    keys = keys,
                    onAddKey = { navController.navigate("add_key") },
                    onDeleteKey = { viewModel.removeKey(it) },
                    onOpenApply = { navController.navigate("apply") }
                )
            }
            composable("add_key") {
                AddKeyScreen(
                    onSubmit = { name, key ->
                        viewModel.addKey(name, key) {
                            navController.popBackStack()
                        }
                    },
                    onCancel = { navController.popBackStack() }
                )
            }
            composable("apply") {
                ApplyScreen(
                    applications = applications,
                    onSubmit = { keyName, applicant, contact, purpose, note, onDone ->
                        viewModel.submitApplication(
                            keyName, applicant, contact, purpose, note, onDone
                        )
                    },
                    onRefresh = { viewModel.refreshApplication(it) },
                    onAddIssuedKey = { viewModel.addIssuedKey(it) }
                )
            }
            composable("docs") {
                DocsScreen()
            }
            composable(
                route = "message/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id").orEmpty()
                val message = messages.firstOrNull { it.id == id }
                if (message != null) {
                    MessageDetailScreen(message = message)
                } else {
                    Text("这条消息找不到了，可能已被删除。")
                }
            }
        }
    }
}
