# FIELDNOTE 校园巡检

FIELDNOTE 是一个使用 Kotlin 与 Jetpack Compose 开发的 Android 校园设备巡检应用。应用支持从本地测试接口获取巡检任务，也支持为临时设备手动建档；巡检结果可附带备注、状态和照片并保存到本机，现场定位轨迹可回放、保存并以 GPX 格式导出。

## 主要功能

- **联网设备清单**：按房间加载巡检任务，展示加载、空数据、错误、重试和请求取消状态。
- **自定义设备建档**：为接口清单之外的临时设备创建巡检任务。
- **现场检查单**：记录设备状态与备注，支持拍照或从相册选择，最多保存 3 张照片。
- **巡检档案**：使用 Room 查看历史记录、现场备注、巡检员、位置、时间和照片。
- **现场轨迹**：通过 GPS 连续记录位置，使用高德地图显示轨迹。
- **轨迹管理**：回放历史轨迹，并将其导出为 GPX 文件。
- **巡检员设置**：使用 Preferences DataStore 保存当前巡检员姓名。

## 技术栈

- Kotlin 2.2.10
- Jetpack Compose + Material 3
- Room 2.7.0（数据库版本 3，包含迁移及 Schema 导出）
- OkHttp 4.12.0
- Kotlin Coroutines
- Preferences DataStore
- 高德地图 Android SDK 11.3
- Android Gradle Plugin 9.2.1 / Gradle 9.4.1

应用最低支持 Android 7.0（API 24），`targetSdk` 为 36，`compileSdk` 为 37。

## 项目结构

实际 Gradle 工程位于 `android-lab02-MyFork/room-lab`：

```text
room-lab/
├─ app/
│  ├─ schemas/                    Room 数据库 Schema
│  └─ src/
│     ├─ main/java/.../           页面、控制器、网络与数据层
│     ├─ androidTest/             数据库与迁移仪器测试
│     └─ main/AndroidManifest.xml  权限、FileProvider 与高德 Key
├─ gradle/libs.versions.toml      依赖版本
├─ build.gradle.kts
└─ settings.gradle.kts
```

## 运行前配置

### 1. 环境要求

- Android Studio
- JDK 21（工程通过 `gradle/gradle-daemon-jvm.properties` 配置了 JDK 21）
- Android SDK 37
- 带有 Google 定位服务能力、支持 GPS 的模拟器或 Android 真机

### 2. 配置高德地图 Key

打开 `android-lab02-MyFork/room-lab/app/src/main/AndroidManifest.xml`，将占位内容替换为在高德开放平台申请的有效 Android Key：

```xml
<meta-data
    android:name="com.amap.api.v2.apikey"
    android:value="你的高德 Android Key" />
```

Key 需要与应用包名 `com.example.inspectionlab4.roomlab` 和签名 SHA-1 匹配。未配置 Key 时，高德地图和定位相关功能无法正常使用。

### 3. 准备巡检任务接口

任务接口地址目前固定在 `InspectionNetwork.kt` 中：

```text
http://10.0.2.2:8765/api/tasks
```

`10.0.2.2` 是 Android 官方模拟器访问宿主机回环地址的方式，因此需要在运行模拟器的电脑上启动监听 `8765` 端口的服务。接口接受以下查询参数：

- `room`：房间名称
- `scenario`：演示场景，可选值为 `normal`、`empty`、`error`、`retry`、`slow`、`malformed`
- `key`：客户端为一次加载生成的请求标识，用于重试时保持相同请求

成功响应示例：

```json
{
  "room": "A203",
  "tasks": [
    {
      "id": "EQ-001",
      "deviceName": "教室投影仪",
      "location": "A203",
      "status": "待巡检"
    }
  ]
}
```

使用真机时，需要将接口地址改为电脑在局域网中的可访问地址，并确保手机与电脑位于同一网络。

## 构建与运行

在命令行中先进入实际工程目录：

```powershell
cd android-lab02-MyFork/room-lab
```

Windows 构建调试 APK：

```powershell
.\gradlew.bat assembleDebug
```

macOS 或 Linux 构建：

```bash
./gradlew assembleDebug
```

也可以直接用 Android Studio 打开 `android-lab02-MyFork/room-lab`，等待 Gradle 同步完成后运行 `app` 配置。

首次使用照片和轨迹功能时，请允许相机、媒体选择以及定位权限。巡检记录、照片和轨迹默认保存在应用私有目录中，卸载应用会一并清除。

## 测试

数据库增删查行为和数据库迁移测试属于 Android 仪器测试，需要已启动的模拟器或已连接的设备：

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

当前测试覆盖：

- 同一巡检任务可保存为多条独立记录，并在重新打开数据库后保留
- 数据库从版本 2 迁移到版本 3 时保留旧记录并补齐新增字段

运行测试前，请确认设备允许安装测试 APK。项目当前没有独立的 JVM 单元测试。

## 本地数据说明

- 巡检档案与轨迹保存在 Room 数据库 `inspection.db`。
- 照片会复制到应用私有目录 `inspection_photos/`，不依赖相册中的原始 URI。
- 巡检员姓名保存在 Preferences DataStore。
- 轨迹点以 JSON 保存，并可通过系统文件选择器导出为 GPX。
- 轨迹仅支持新增与查看，当前界面不提供编辑或删除操作。

