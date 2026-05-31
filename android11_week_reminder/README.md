# Android 11 大小周提醒

这是重新创建的干净版本，专门给 Android 11 手机使用。

## 打开方式

Android Studio 中选择 `Open`，打开这个目录：

```text
E:\apk_user\big_and_little_weeks\android11_week_reminder
```

不要打开上一级目录，也不要打开 `app` 子目录。

## 运行步骤

1. 打开 Android Studio。
2. `Open` 本目录。
3. 如果提示 `Trust Project`，点信任。
4. 等待 Gradle Sync。
5. 如果提示下载 Gradle、Android Gradle Plugin 或 SDK 30，点允许。
6. 手机开启 USB 调试并连接电脑。
7. 顶部运行配置选择 `app`。
8. 设备选择你的 Android 11 手机。
9. 点绿色三角运行。

## 功能

- 显示本周是大周还是小周。
- 显示下周类型。
- 设置基准周。
- 设置基准周类型。
- 设置周五提醒时间。
- 开启或关闭周五提醒。
- 如果当前处于小周，按设置时间自动触发小周闹钟。
- 申请忽略电池优化，增强后台触发可靠性。
- 保活检测：开启后按你设置的分钟间隔发送通知。
- 手机重启后恢复提醒。

## 配置

```gradle
compileSdk 30
minSdk 30
targetSdk 30
```
