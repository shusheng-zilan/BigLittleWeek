# BigLittleWeek

一个面向 Android 11 的大小周提醒 App，用来显示当前是大周还是小周，并在指定时间发送提醒。

## 功能

- 显示本周是大周还是小周
- 显示下周大小周状态
- 设置基准周日期
- 设置基准周类型：大周 / 小周
- 设置每周五提醒时间
- 开启或关闭周五提醒
- 小周自动闹钟
- 保活检测：按自定义分钟间隔发送通知
- 请求忽略电池优化，提升后台触发可靠性
- 开机或 App 更新后自动恢复提醒

## 技术栈

- Java
- Android 原生 Activity + XML
- Gradle
- SharedPreferences
- AlarmManager
- NotificationManager

## Android 配置

```gradle
compileSdk 30
minSdk 30
targetSdk 30
```

当前版本优先适配 Android 11 测试机。

## 项目结构

```text
.
├── settings.gradle
├── build.gradle
├── gradle.properties
├── android11_week_reminder/
│   └── app/
│       ├── build.gradle
│       └── src/main/
│           ├── AndroidManifest.xml
│           ├── java/com/biglittle/weeks/
│           └── res/
└── README.md
```

根目录已经配置 Gradle，Android Studio 可以直接打开仓库根目录。

## 运行方式

1. 使用 Android Studio 打开仓库根目录。
2. 等待 Gradle Sync 完成。
3. 如果提示安装 Android SDK Platform 30，选择安装。
4. 连接 Android 11 手机并开启 USB 调试。
5. 运行配置选择 `app`。
6. 点击运行按钮安装到手机。

## 使用说明

第一次打开 App 后：

1. 设置基准周。
2. 选择基准周是大周还是小周。
3. 设置周五提醒时间。
4. 开启周五提醒。
5. 如需小周自动闹钟，设置小周闹钟时间并开启。
6. 如需检测后台唤醒能力，设置保活检测间隔并开启保活检测。

## 后台提醒说明

App 使用 `AlarmManager` 安排提醒。Android 11 上不需要额外的精确闹钟权限，但不同手机厂商可能会限制后台运行。

如果通知没有按时触发，请检查：

- 通知权限是否开启
- 是否允许自启动
- 电池策略是否设置为不限制
- 是否允许忽略电池优化

## 提交建议

应该提交源码、Gradle 配置和 README。

不应该提交：

- `.gradle/`
- `.idea/`
- `local.properties`
- `build/`
- APK / AAB 构建产物
- 本地签名文件
- 内部规划记录
