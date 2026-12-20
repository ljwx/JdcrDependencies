# 用一个新 App 验收 JDCR SDK

本地集成版 `2026.12.20.1` 覆盖 13 个仓库。目录与同批 Maven 文件配套使用，不依赖 JitPack 上存在此版本。Android 使用 JDK 17、Gradle 9.5.0、AGP 9.3.1、Kotlin 2.4.21、Android SDK 37.1，最低 API 24。KmpApp 的应用插件版本由该工程独立管理。

## 工具链

已有 KMP 项目声明 Kotlin 2.4.21 后直接继续。独立 Android 工程需核对 **实际 Kotlin 编译器**。本次使用的 AGP 9.3.1 单独加载时选到 Kotlin 2.2，无法读取 2.4 的元数据。只用内置 Kotlin 的 Android 项目可在根构建脚本中将 Kotlin Gradle 插件与 SDK 对齐，`apply false` 不会为应用添加多平台目标。参见 [独立消费工程](build.gradle.kts)。

```kotlin
plugins {
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21" apply false
}
```

## 给新应用添加权限查询

本地接入包带有 `sdk-repo`，从 Git 单独检出时该目录默认忽略。需要 MQTT 或完整验收时用本仓库最新的本地制品，或从源码运行 [构建脚本](build-sdk.sh)。KmpApp 仍保留加 MQTT 前的 32 模块快照，使用该快照时沿用其配套目录。

将 `sdk-repo` 复制到应用的 `gradle/sdk-repo`，将 [版本目录](gradle/jdcr.versions.toml) 放在应用的 `gradle` 目录。保留 POM、.module 和各平台制品。首次构建仍需下载 Gradle 和第三方依赖。

在 `settings.gradle.kts` 已有的 `dependencyResolutionManagement` 内合并以下配置。专用仓库只处理 JDCR 两组坐标。

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        exclusiveContent {
            forRepository { maven { url = uri("gradle/sdk-repo") } }
            filter {
                includeGroupAndSubgroups("com.github.ljwx")
                includeGroupAndSubgroups("com.github.jdcr")
            }
        }
    }
    versionCatalogs {
        create("jdcr") { from(files("gradle/jdcr.versions.toml")) }
    }
}
```

在 Android 的 `dependencies` 或 KMP 的 `commonMain.dependencies` 内添加 `implementation(jdcr.permissions)`。在 AndroidManifest 的 manifest 元素下声明 `<uses-permission android:name="android.permission.CAMERA" />`。Android 入口可直接查询，查询不会拉起系统弹窗。

```kotlin
import androidx.activity.ComponentActivity
import com.jdcr.jdcrpermission.Permission
import com.jdcr.jdcrpermission.PermissionClient

suspend fun cameraStatus(activity: ComponentActivity) =
    PermissionClient(activity).status(Permission.CAMERA)
```

Android 权限模块经 `jdcrlog` 复用 DevBase。保留默认清单时，Startup 登记应用上下文并记录启动，前后台跟踪、Activity 跟踪与异常接管仍由宿主显式决定。查询权限无需手动开启这些功能。需要记录业务前后状态时，见[按业务记录申请结果](src/combined/kotlin/PermissionLogging.kt)。只在实际写日志的模块里添加 `implementation(jdcr.logs)`。显式申请在用户选择使用相机时进行。iOS 需提供相机用途说明。更多平台按目标变体选择，不要把 Android 的 Activity 传进共享业务代码。

## 常用组合

| 任务 | 最少依赖 | 宿主职责 |
| --- | --- | --- |
| 图片请求与来源类型、单帧处理、Compose 加载与展示 | 分别选 `jdcr.images`、`jdcr.image.processing`、`jdcr.image.compose` | 按需定义数据源与缓存键，调用方自行创建的加载器由其关闭 |
| 偏好、环境 | `jdcr.base` | Android 默认登记应用上下文并记录启动。按需启用前后台、Activity 和崩溃记录 |
| 日志 | `jdcr.logs` | 持有输出与关闭结果。数据库输出另选数据库 |
| 表存储、媒体协议 | `jdcr.database` 或 `jdcr.media.contract` | 升级前备份。扫描时间使用采集时刻 |
| 文件处理 | `jdcr.files`，Android 目录适配选 `jdcr.android.files` | 文件归属与授权 |
| HTTP、文件传输、WebSocket | 分别选 `jdcr.http`、`jdcr.transfer`、`jdcr.websocket` | 管理登录会话，关闭传输队列后再关闭会话 |
| MQTT 3.1.1 收发 | `jdcr.mqtt` | 指定服务、TLS 和客户端标识，消费消息，关闭连接。单独接入见[读取设备状态](src/mqtt/kotlin/ReadStatus.kt) |
| 导航、分页、刷新和状态 | `jdcr.navigation`、`jdcr.loadmore`、`jdcr.refresh`、`jdcr.multistate` 按需取用 | 业务访问条件与重试 |
| 网页内容 | `jdcr.webview`，有 Compose 页面时选 `jdcr.webview.compose` | 控制桥接权限、视图生命周期和历史 |
| 播放 | `jdcr.player`，需要画面时选 `jdcr.android.playerView` 或 `jdcr.player.compose` | 显式传 Android Context，账号隔离，页面退出后释放 |
| PCM、Android 录音、离线识别 | `jdcr.audio`、`jdcr.android.recorder`、`jdcr.android.sherpa` | 按需组合，声明权限，管理模型和录音寿命 |
| 扫码 | Android 已有像素只需 `jdcr.android.qr`，实时预览另加 `jdcr.android.camera`。iOS、JVM 的静态二维码识别选 `jdcr.camera`，扫码函数在各平台源集调用 | 仅在活跃时收帧，区分无结果和失败 |
| 蓝牙 | 共享协议 `jdcr.radio`，Android 连接选 `jdcr.android.ble`，服务端选 `jdcr.android.server` | 权限、订阅、重连和业务回执 |

共享模块的实际平台由对应 .module 决定。版本目录中的 `android` 分组只放在 Android 端。多个能力的交集决定应用可选的目标。

## 可重复的验收

已有成套制品时，从本目录运行 `./verify.sh /绝对路径/sdk-repo`。验证目录、传递依赖、元数据中的 SHA-256、Android 源码附件和 Gradle 变体，分别编译仅权限、仅 MQTT、无界面组合、完整组合。测试工程不使用依赖替换。

### 为什么保留四种组合

| 组合 | 验证的风险 | 判定依据 |
| --- | --- | --- |
| permissions | 仅声明权限入口能否独立调用，日志是否可用，有无意外的全局接管 | [权限消费测试](src/testPermissions/kotlin/PermissionUseTest.kt) 先独立查相机权限。另一条测试按合并清单显式启动 Provider，核对应用上下文和原异常处理器 |
| mqtt | 最小接入有无意外引入其他网络库或权限 | 编译 [读取设备状态](src/mqtt/kotlin/ReadStatus.kt)。核对有联网权限，无相机和切换网络权限，无自动网络监控、Ktor 或 Ditchoom Android 依赖 |
| standalone | 只用非界面能力会不会被迫带入界面组件 | 在[消费工程](build.gradle.kts)核对实际解析的依赖，保留日志链路，排除 Media3 UI、AppCompat 与 CameraX |
| combined | 单独能用的库是否互相冲突 | 引入目录中的全部别名，检查统一版本、旧权限坐标、重复类、清单和 APK 打包 |

2026-12-20 在本地版本 `2026.12.20.1` 上通过上述四种 Android Debug 组合和两项 Robolectric 测试。[制品校验](verify.py)检查了 33 个目录模块和 145 份模块元数据。加入独立 MQTT 制品后，13 个库的 413 个 Kotlin 生产文件均在同版源码附件中找到相同内容。四种合并清单各注册一次 DevBase 初始化器。测试中显式启动 Provider 只验证初始化逻辑，设备冷启动、混淆和各端实际运行需另验。

如果恢复日志后出现旧版本或重复类，先对照解析结果中的模块名和版本，再按 DevBase、日志、权限、业务能力的依赖顺序重建。不要为通过检查移除日志或强制替换实际依赖。

### 从源码构建

从源码重新产出全部目标时，在装有 Xcode、Android SDK 和 JDK 17 的 Mac 上运行 `./build-sdk.sh`。需要 Python 3.9 及以上。脚本默认以本仓库的父目录为源码目录，使用本机的工程名，详见 [构建脚本](build-sdk.sh)。HTTP 与播放器的 KMP 代码分别在 `codex/ktor3-kmp-transfer` 和 `codex/kmp-media-player`，如果在其他位置，用环境变量覆盖。

```sh
JDCR_ROOT=/绝对路径/各库父目录 \
JDCR_HTTP=/绝对路径/jdcrhttp \
JDCR_PLAYER=/绝对路径/MediaPlayer \
JDCR_REPO=/绝对路径/新的发布目录 \
./build-sdk.sh
```

源码构建还会按包内路径和内容核对源码附件，覆盖各库 `src/main` 与 `src/*Main` 下的 Kotlin 生产代码，排除 `app`。KMP 可能将共享源码分发到多个目标，因此只要求在同版附件中找到一致内容。若缺少文件或内容不符，先核对发布目录、版本和对应模块的源码打包配置，避免使用旧附件排查新代码。

脚本只写本地 Maven 目录。单独打开某个库时，默认从同级 `JdcrDependencies/sdk-repo` 查找其他 JDCR 模块。也可单次使用 `-PjdcrRepo=/绝对路径/sdk-repo`。升级时同步更新此处的 sdk 与各源码库版本目录的 jdcrSdk，在新目录发布以免旧制品掩盖缺失变体。应用接入前核对 Maven 依赖、存储升级和显式初始化，回滚时同时还原制品与版本目录。数据库已经升级时还需匹配的数据备份。
