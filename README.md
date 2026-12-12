# 推送接收 — push.0515364.xyz 安卓客户端

[![Build APK](https://github.com/bb1026/push-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/bb1026/push-android/actions/workflows/build-apk.yml)

一个推送接收 App（Kotlin + Jetpack Compose），对接用户自建的推送服务
https://push.0515364.xyz。**不依赖谷歌 FCM / Google Play 服务**，国内没有 Play 服务的
安卓手机也能用：后台用前台服务轮询服务端收件箱，收到新消息就弹一条系统通知。

> 注意：本项目只包含客户端代码，不含任何真实的 Key、密码或 Token。示例里的 Key
> 一律写成 `你的KEY`。

## 功能

- **后台接收**：前台服务每隔 N 秒（默认 30 秒，可改 15 / 30 / 60 / 120 秒）
  对每个已注册的 Key 拉一次收件箱，新消息存进本地数据库并弹系统通知。
  前台服务 + 常驻通知，App 被划掉也不会停；`START_STICKY` + 开机自启
  （`BOOT_COMPLETED`），重启手机后自动恢复。
- **设备 ID**：首次打开生成一个 UUID，存在 DataStore 里，之后每次注册、拉收件箱
  都用它。一个 Key 同一时间只绑一台设备（服务端规则：后注册的顶掉先注册的）。
- **Key 列表**：添加 / 删除 Key。添加时先调服务端注册接口，成功才存进本地；
  删除时先调服务端解绑。列表里显示名称、掩码 Key（前 4 后 4）、绑定状态，
  以及该 Key 的用法示例（curl GET / POST / JSON）。
- **申请 Key**：表单提交到服务端的申请页，返回的申请编号 `app_xxx` 立刻存进
  本地数据库（Room），重启也不会丢。“我的申请”里能看到每个编号的状态，
  点“查询进度”去服务端查；通过后显示下发的 Key，点“加入 Key 列表”就把它
  注册到这台设备上。
- **历史消息**：本地收到的消息列表（标题、正文、Key 名、时间），点开看详情。
  标题右侧有「刷新」按钮，手动重新拉一次收件箱最近 20 条；
  底部「清除历史记录」支持一键清除 1 天前 / 5 天前 / 全部。
- **设置**：设备 ID（带复制）、轮询间隔、声音 / 震动开关、自定义铃声、
  前台服务启停、省电优化（电池优化豁免）入口、关于。

## 在 Android Studio 里打开 / 编译

1. 用 Android Studio（Hedgehog 及以上，建议最新版）打开本目录
   `push-android/`（File → Open，选这个文件夹）。
2. 首次打开会提示下载 Android SDK（API 34）——按提示装好即可。
   `local.properties` 里 `sdk.dir` 会由 Android Studio 自动生成，
   不用手动改。
3. 点工具栏的 ▶（Run 'app'）装到手机上，或 Build → Build App Bundle(s) /
   APK(s) → Build APK(s)。

要求：JDK 17、Android SDK API 34、Gradle 8.7（项目自带 wrapper，
`./gradlew` 会自动下载）。

## 命令行编译 APK

```bash
cd push-android
./gradlew assembleDebug
```

Debug APK 在：

```
app/build/outputs/apk/debug/app-debug.apk
```

Release 包：`./gradlew assembleRelease`，
产物在 `app/build/outputs/apk/release/app-release.apk`。签名有两种来源：
环境变量 `ANDROID_KEYSTORE_PATH` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` /
`ANDROID_KEY_PASSWORD`（GitHub Actions 用这套），或工程外层的
`keystore/push.jks`（本地用这套，口令可用 `-PPUSH_STORE_PASS=…` 覆盖）。
两者都没有时不签名，只影响 release 包。

## 自动构建 APK（GitHub Actions）

仓库已配好 `.github/workflows/build-apk.yml`：

- 推送到 `main`、提交 Pull Request、或手动 **Run workflow**，都会用 JDK 17 +
  Gradle 8.7 + Android SDK 34 构建 **release 正式签名包**（keystore 从 Secrets
  解码到临时目录，不进仓库）。
- 构建完成后：Actions 里下载 `push-android-apk`（保留 90 天）；
  推送到 `main` 时还会自动把 APK 发到固定的 **Latest build** Release
  （每次覆盖旧包，直接点 https://github.com/bb1026/push-android/releases/latest 下载）。
- 打 `v*` 形式的 tag 时，额外再用 softprops/action-gh-release 附到对应 Release。

需要的 Secrets：`ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、
`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`。

> 仓库里没有二进制文件 `gradle/wrapper/gradle-wrapper.jar`（只能用文本方式提交），
> 因此本地克隆后 `./gradlew` 会因为缺 jar 失败：跑一次
> `gradle wrapper --gradle-version 8.7` 补齐，或直接用 `gradle assembleDebug`；
> Android Studio 和 GitHub Actions 都不需要 wrapper。

## 用到的服务端接口（全部在 https://push.0515364.xyz）

| 接口 | 说明 |
|---|---|
| `POST /android/register` JSON `{key, deviceId, deviceName}` | 把 Key 和本机设备 ID 绑在一起。Key 不存在 → 404，已停用 → 403，设备 ID 不合法 → 400 |
| `POST /android/unregister` JSON `{key, deviceId}` | 解绑（只有 deviceId 匹配时才解） |
| `GET /android/inbox?key=…&deviceId=…&after=<消息 id>` | 拉该设备的新消息，返回 `{ok, messages: [{id, title, body, group, url, time}]}`。`after` 是游标（上次最后一条消息的 id）；不带 `after` 返回最近 20 条。deviceId 和绑定的那台不一致 → 403 |
| `POST /apply` multipart 表单 `key_name / applicant / contact / purpose / note` | 提交 Key 申请。服务端返回的是 HTML 成功页，申请编号在 `<p class="big">app_xxx</p>` 里，App 用正则从页面里解析出来。通道关闭时页面写“申请通道目前已关闭”；必填项缺了写“请把带 * 的必填项填完整” |
| `GET /apply/status?id=app_xxx` | 查申请进度，返回 `{ok, application: {id, name, status, issuedKey, rejectReason, createdAt}}`；`status` 为 pending / approved / rejected，`issuedKey` 只有通过时才有 |
| `POST /push` JSON `{device_key, title, body}` | 发一条测试推送（`code` 200 为成功） |
| 发推送（给别人用，不走 App） | `GET https://push.0515364.xyz/<你的KEY>/<标题>/<内容>`，或 `POST /<key>` / `POST /push`，用法见 App 里“使用示例”卡片 |

## 设备 ID、Key 绑定、申请编号是怎么存的

- **设备 ID**：`data/Preferences.kt`，DataStore（`push_prefs`）。首次调用
  `getDeviceId()` 时生成 `UUID.randomUUID()` 并存起来，之后一直不变；
  设置页里显示，点复制能拷出来。设备名默认是手机型号（`Build.MODEL`）。
- **Key**：Room 表 `keys`（`data/Entities.kt` 的 `KeyEntity`），主键是 Key 本身，
  字段有名、设备 ID、是否已注册、拉消息的游标 `lastMessageId`（最后一条消息的
  id）。添加 Key 时先调 `POST /android/register`，服务端返回成功才入库；
  轮询时如果服务端报 403（比如 Key 在后台被解绑了），该 Key 会被标成未注册，
  下次不再轮询它。
- **申请**：Room 表 `applications`（`ApplicationEntity`），主键就是申请编号
  `app_xxx`，字段有 Key 名称、申请人、联系方式、用途、备注、状态、
  下发的 Key（`issuedKey`）、拒绝原因、是否已加入 Key 列表。
  提交成功后立刻入库；点“查询进度”会更新状态和 `issuedKey`；
  点“加入 Key 列表”走正常的添加流程（调 `/android/register` 注册到本机），
  成功后把 `addedToKeys` 标成 true。
- **消息**：Room 表 `messages`（`MessageEntity`），主键是服务端给的消息 id，
  字段有 Key、Key 名、标题、正文、分组、链接、时间、是否已读。
  轮询时按游标只取新消息，存库后弹通知；点通知打开 App 会直接跳到那条消息。

## 权限

- `INTERNET`、`ACCESS_NETWORK_STATE`：联网轮询。
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_DATA_SYNC`：后台轮询服务。
- `POST_NOTIFICATIONS`（Android 13+）：弹通知，首次打开会申请，首页有状态卡，
  没开会提示去开。
- `RECEIVE_BOOT_COMPLETED`：开机后自动恢复轮询服务（只在设置里服务开着时）。
- `VIBRATE`：震动提醒。

另外建议在设置页点“电池优化”，把 App 设为“不优化”，否则部分国产手机
（小米 / 华为 / OPPO / vivo 等）可能会在后台杀掉轮询服务。

## 项目结构

```
push-android/
├── keystore/push.jks               # release 签名（口令见 app/build.gradle.kts）
├── app/
│   ├── build.gradle.kts            # AGP 8.5.2 / Kotlin 1.9.24 / Room / DataStore / OkHttp
│   └── src/main/
│       ├── AndroidManifest.xml     # 权限 + 前台服务 + 开机广播
│       ├── java/xyz/push0515364/app/
│       │   ├── MainActivity.kt     # 底部导航（服务器 / 历史消息 / 设置）+ 子页面路由
│       │   ├── PushApplication.kt  # 全局 Repository 入口
│       │   ├── data/
│       │   │   ├── Entities.kt     # Room 实体 + DAO（Key / 申请 / 消息）
│       │   │   ├── AppDatabase.kt  # Room 数据库 push-app.db
│       │   │   ├── Preferences.kt  # DataStore（设备 ID、轮询间隔、声音/震动、铃声、服务状态）
│       │   │   └── PushRepository.kt  # 数据层：注册/解绑/轮询/申请/消息
│       │   ├── network/
│       │   │   └── PushApi.kt      # OkHttp 封装上面表格里的全部接口
│       │   ├── service/
│       │   │   ├── PollService.kt      # 前台服务：定时轮询收件箱
│       │   │   ├── BootReceiver.kt     # 开机后恢复服务
│       │   │   └── NotificationHelper.kt  # 通知渠道 + 发通知
│       │   ├── ui/
│       │   │   ├── AppViewModel.kt  # 全局 ViewModel
│       │   │   ├── ServerScreen.kt  # 服务器页（首页，没有第三方品牌元素）
│       │   │   ├── KeyScreens.kt    # Key 列表 + 添加 Key
│       │   │   ├── ApplyScreen.kt   # 申请表单 + 我的申请
│       │   │   ├── HistoryScreen.kt # 历史消息 + 详情
│       │   │   ├── SettingsScreen.kt # 设置
│       │   │   ├── DocsScreen.kt    # 推送参数 / 常见问题
│       │   │   └── theme/Theme.kt   # Material 3 主题（绿）
│       │   └── util/UsageText.kt    # curl 用法示例 + Key 掩码
│       └── res/                    # 主题、字符串、通知图标、启动图标
├── gradle/libs.versions.toml       # 依赖版本目录
├── gradle/wrapper/                 # Gradle 8.7 wrapper
└── README.md                       # 本文件
```

## 已知限制

- 轮询不是实时推送：最快 15 秒一次，比 FCM 推送慢一点，但不依赖谷歌服务。
- 通知铃声用系统铃声选择器，选的是系统通知音；自定义音频文件暂不支持。
- 加密：推送全程走 HTTPS；暂不支持端到端加密（服务端也不支持），敏感内容
  建议只发提醒标题。

## 版本记录

| 版本 | 改动 |
|---|---|
| 1.0.0 | 初版 |
| 1.0.1 | 加网络自检（后于 1.0.5 移除） |
| 1.0.2 | 移除「加密设置」入口 |
| 1.0.3 | OkHttp 固定 HTTP/1.1（代理/自建服务端协商不稳导致偶发拉取失败） |
| 1.0.4 | 修 NetworkOnMainThreadException：注册 / 解绑 / 拉收件箱 / 申请 / 测试推送全部切到 Dispatchers.IO |
| 1.0.5 | 删掉网络自检；历史消息页加「刷新」按钮 |
| 1.0.6 | 历史一键清除：1 天前 / 5 天前 / 全部（DAO `deleteBefore(sinceMillis)`） |
| 1.0.7 | 修「删了历史、刷新后又回来」：消息改为软删除（`deleted` 标记 + DAO 过滤），删除时清空标题/正文；批量清理历史做成正式入口（清空全部 + 二次确认） |
| 1.0.8 | 「推送参数」页每个示例加一键复制，顶部加「复制全部示例」；关于页版本号改为读取安装包真实版本 |

## 验证状态（2026-12-12，1.0.8）

- **1.0.8 已在 Linux（JDK 17 + Android SDK 34 + Gradle 8.7）命令行真实编译通过**：
  `:app:assembleDebug` 与 `:app:assembleRelease` 均 BUILD SUCCESSFUL，
  release 包 versionCode 9 / versionName 1.0.8，用 `keystore/push.jks` 签名，
  `apksigner verify --print-certs` 证书 SHA-256 与历史包一致（可覆盖升级）。
- 1.0.7 的软删除逻辑用 sqlite3 模拟验证过四个场景：删除后重插不复活、
  清空后刷新不复活、未读数剔除已删、正文已清空。
- 全部 XML 文件已用解析器验证通过；全部 Kotlin 文件已做括号平衡和
  交叉引用检查；接口字段已对照服务端源码逐一核对过。
- 装到真机后建议验证四条主流程：收推送、历史刷新、一键清除（1/5/全部）、开机自启。
