# 测试说明

## 本次整理时的检查

在独立临时目录复制公开版源码，使用已缓存的 Android 构建依赖进行验证。执行结果如下。

| 检查 | 结果 |
|---|---|
| Android 调试 APK 与设备测试 APK 编译 | 通过 |
| Android JVM 单测 | 147 项通过，无跳过 |
| Node 依赖安装、Prisma 客户端生成和 TypeScript 构建 | 通过 |
| Node 测试 | 11 项通过 |

本轮没有连接真实 MySQL 或 AI 服务，没有重跑真机或模拟器测试。构建使用 Windows、JDK 21 和 Android SDK 36。尚未验证其他系统上的全新依赖下载。

## 在模拟器检查手机后端

使用不含个人数据的专用模拟器，先按照[项目说明](../README.md)构建。在 `android/` 目录运行以下命令。安装前请核对 `adb devices` 只列出要测试的模拟器。

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.linggou.app.test/com.linggou.app.PhoneSmokeTest
adb shell am force-stop com.linggou.app
adb shell am instrument -w -e verify true com.linggou.app.test/com.linggou.app.PhoneSmokeTest
```

第一轮会写入测试项目，第二轮检查强停后的持久化。升级迁移的专项参数见[手机数据库说明](database.md)。
