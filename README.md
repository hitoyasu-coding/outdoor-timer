# Outdoor Timer（户外模式定时器）

一个 Android 工具类 App：定时开启三星设备的「户外模式」（`display_outdoor_mode`），到点自动关闭。到点后屏幕亮度提升，适合户外强光下使用。

## 功能

- 选择定时时长：15 / 30 / 60 / 120 / 180 分钟，或自定义 1–1440 分钟
- 通过 [Shizuku](https://github.com/RikkaApps/Shizuku) 以 shell 身份写入系统设置，无需 root
- 到点由 `AlarmManager` 精确触发自动关闭，前台服务持续显示倒计时通知
- 系统设置是唯一数据源：外部关闭开关后 App 会自动对账，清理本地状态
- 自愈机制：进程被杀 / 重启后若发现开关残留为开但无有效定时器，会自动关闭，避免屏幕一直高亮耗电
- 写入失败保护：系统写入失败时保留定时器状态并调度重试，绝不提前清除本地状态

## 技术栈

| 项 | 版本 |
|---|---|
| Kotlin | 2.4.20 |
| Jetpack Compose + Material 3 | BOM |
| AGP | 9.4.1 |
| compileSdk / minSdk | 36 / 26 |
| 依赖注入 | 无（object 单例） |
| 玻璃效果 | [backdrop](https://github.com/Kyant0/AndroidLiquidGlass) + [capsule](https://github.com/Kyant0/Capsule) |
| 权限桥接 | Shizuku API 13.1.5 |

## 响应式 / 大屏适配

- **手机**：单栏卡片布局
- **平板 / 折叠屏**：窗口尺寸类（WindowWidthSizeClass）驱动布局；状态页两卡左右并排；进度环与倒计时重排
- **折叠屏**：Jetpack WindowManager `FoldingFeature` 感知桌面/书本形态，铰链避让
- 底部导航胶囊自动读取系统导航栏 inset 定位

## 构建

```bash
# 需在 local.properties 中配置 sdk.dir（本文件已被 .gitignore 忽略）
sdk.dir=/path/to/android-sdk

./gradlew assembleRelease
```

 APK 产物：`app/build/outputs/apk/release/app-release.apk`

> 项目 `settings.gradle.kts` 配置了阿里云 Maven 镜像以适配国内网络；如需使用官方仓库，可删除对应 `maven { url = uri("https://maven.aliyun.com/...") }` 行。

## 使用前提

1. 设备安装并启动 [Shizuku](https://github.com/RikkaApps/Shizuku)
2. 在本 App 内点击「去授权」授予 Shizuku 权限
3. 设备需支持 `display_outdoor_mode` 系统设置（ Samsung One UI 设备已验证）

## 许可证

MIT License — 详见 [LICENSE](LICENSE)。
