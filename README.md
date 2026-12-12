# 推送接收 — push.0515364.xyz 安卓客户端

[![Build APK](https://github.com/bb1026/bark-push-android/actions/workflows/build-apk.yml/badge.svg)](https://github.com/bb1026/bark-push-android/actions/workflows/build-apk.yml)

一个 Bark 风格的推送接收 App（Kotlin + Jetpack Compose），对接自建推送服务
<https://push.0515364.xyz>。**不依赖谷歌 FCM / Google Play 服务**，国内没有
Play 服务的安卓手机也能用：后台用前台服务轮询服务端收件箱，收到新消息就弹一条系统通知。

> 本项目只包含客户端代码，不含任何真实的 Key、密码或 Token。

## 功能

- **后台接收**：前台服务每隔 N 秒（默认 30 秒，可改 15 / 30 / 60 / 120 秒）对每个已注册的
  Key 拉一次收件箱，新消息存进本地数据库并弹系统通知。前台服务 + 常驻通知，App 被划掉也不会停；
  `START_STICKY` + 开机自启（`BOOT_COMPLETED`），重启手机后自动恢复。
- **设备 ID**：首次打开生成一个 UUID，存在 DataStore 里，之后每次注册、拉收件箱都用它。
  一个 Key 同一时间只绑一台设备（服务端规则：后注册的顶掉先注册的）。
- **Key 列表**：添加 / 删除 Key。添加时先调服务端注册接口，成功才存进本地；删除时先调服务端解绑。
  列表里显示名称、掩码 Key（前 4 后 4）、绑定状态，以及该 Key 的用法示例（curl GET / POST / JSON）。
- **申请 Key**：表单提交到服务端的申请页，返回的申请编号 `app_xxx` 立刻存进本地数据库（Room）。
  “我的申请”里能看到每个编号的状态，点“查询进度”去服务端查；通过后显示下发的 Key，
  点“加入 Key 列表”就把它注册到这台设备上。
- **历史消息**：本地收到的消息列表（标题、正文、Key 名、时间），点开看详情，可单条删除或全部清空。
- **设置**：设备 ID（带复制）、轮询间隔、声音 / 震动开关、自定义铃声、前台服务启停、
  省电优化（电池优化豁免）入口、关于。

## 自动构建 APK（GitHub Actions）

仓库已配好 `.github/workflows/build-apk.yml`：

- 推送到 `main`、提交 Pull Request、或在 Actions 页面手动点 **Run workflow**，
  都会自动用 JDK 17 + Gradle 8.7 + Android SDK 34 构建调试版 APK。
- 构建完成后在本次运行的 **Artifacts** 里下载 `bark-push-android-apk`（90 天保留）。
- 推送形如 `v1.0.0` 的 tag 时，APK 会额外自动上传到 GitHub Release 附件里。

发一个正式版本：

```bash
git tag v1.0.0
git push origin v1.0.0
```

产出的 APK 是 **debug 签名**，可以直接侧载安装；要上架应用商店或长期分发，
请在 `app/build.gradle.kts` 里配上自己的 `signingConfigs`，并通过仓库 Secrets 传入
keystore（不要提交到代码仓库）。

## 在 Android Studio 里打开 / 编译

1. 用 Android Studio（Hedgehog 及以上，建议最新版）打开本仓库根目录。
2. 首次打开会提示下载 Android SDK（API 34）—— 按提示装好即可。
   `local.properties` 里的 `sdk.dir` 由 Android Studio 自动生成。
3. 点工具栏的 ▶（Run 'app'）装到手机上，或 Build → Build App Bundle(s) / APK(s) → Build APK(s)。

要求：JDK 17、Android SDK API 34、Gradle 8.7。

> 仓库里没放二进制文件 `gradle/wrapper/gradle-wrapper.jar`（只能用文本方式提交）。
> 需要 `./gradlew` 时，在本机跑一次 `gradle wrapper --gradle-version 8.7` 就会补齐 wrapper；
> 或者直接用 `gradle assembleDebug` / 让 Android Studio 自动处理。GitHub Actions 不需要 wrapper。

## 命令行编译 APK

```bash
gradle assembleDebug
# 或补齐 wrapper 后：./gradlew assembleDebug
```

Debug APK 在 `app/build/outputs/apk/debug/app-debug.apk`。

## 技术栈

| 层级 | 选型 |
| --- | --- |
| UI | Jetpack Compose + Material 3 + Navigation Compose |
| 状态 | ViewModel + StateFlow / SharedFlow |
| 本地存储 | Room（Key / 申请 / 消息）、DataStore（设备 ID 与设置） |
| 网络 | OkHttp + 原生 JSONObject |
| 后台 | 前台服务（dataSync）+ 常驻通知 + 开机广播 |

## 目录结构

```
app/src/main/java/xyz/push0515364/app/
├── MainActivity.kt          # 导航与底部 Tab
├── PushApplication.kt      # Application，持有 Repository
├── data/                   # Room 实体与 DAO、DataStore 设置、Repository
├── network/PushApi.kt       # 服务端接口（register / unregister / inbox / apply / push）
├── service/                # 前台轮询服务、通知封装、开机自启
├── ui/                     # 各页面（服务器 / 历史 / 设置 / 申请 / 文档）
└── util/UsageText.kt       # 用法示例文案与 Key 掩码
```

## 服务端接口

| 接口 | 说明 |
| --- | --- |
| `POST /android/register` | 绑定 Key ↔ 设备（body：`key` / `deviceId` / `deviceName`） |
| `POST /android/unregister` | 解绑当前设备 |
| `GET /android/inbox` | 拉取新消息（`key` / `deviceId` / `after` 游标） |
| `POST /apply` | 提交申请（multipart 表单，返回 HTML 页面，编号在其中） |
| `GET /apply/status` | 按申请编号查进度 |
| `POST /push` | 发一条测试推送（Bark 协议） |

## License

仅个人自用。未附加开源许可证，默认保留所有权利。
