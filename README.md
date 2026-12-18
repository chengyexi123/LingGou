# 灵构 LingGou

**用一部 Android 手机，把想法整理成能交给编程 Agent 的项目资料。**

比如，你想做一个宿舍书架，逛书店时能查到一本书有没有买过。灵构可以帮你比较个人查重和室友共享两个方向，确定第一版要做什么，补上搜不到书时的提示，再把这些决定写进规划书和开发包。

| 找灵感 | 拆解方案 | 看 AI 设计稿 | 写规划书 |
|:---:|:---:|:---:|:---:|
| ![灵感画廊](docs/demo/gallery.png) | ![书架思维导图](docs/demo/lg-deepseek-dsMap.png) | ![晚风电台静态设计稿](docs/demo/lg-dynamic-musicfull.png) | ![书架用户痛点扩写](docs/demo/lg-deepseek-genPain.png) |

## 第一次运行

1. 下载仓库，用 Android Studio 打开 [android](android) 目录。使用 JDK 21、Android SDK 36，等待 Gradle 同步完成。
2. 选择 Android 8.0 或更新版本的手机或模拟器，运行 `app`。首次构建需要下载依赖。
3. 打开「创作」，写下“按书名保存图书，按书名查找图书”，创建作品。在「作品」中查看规划书和开发包。

手机默认运行本机模式。界面和私有后端装在同一个 APK 内，数据保存在手机上。离线可以整理需求、查看本地预设和导出资料。只有需要联网协作时才需要另行启动 [Node.js 服务](server/README.md)。

## 从想法到交付

| 阶段 | 可以做什么 |
|---|---|
| 灵感 | 浏览界面案例、配色和布局，把感兴趣的关键词放进灵感篮。 |
| 创作 | 碰撞关键词、展开思维导图、比较方案。已经有方向也可以直接立项。 |
| 需求 | 确认首版功能及顺序。导出前按需求完整度追问缺失的规则，可以跳过。 |
| 设计 | 默认使用 Material Design 3，也可以切换到 Stringers iOS。选择配色与布局，预览本地预设或申请生成 AI 稿。 |
| 交付 | 编辑规划书、拆分任务，导出 PDF、Markdown 或给编程 Agent 的 ZIP。 |

### 可选的 AI 功能

在「我的 → 设置 → AI 大模型 API」填写你自己的服务地址、模型和密钥。可选择 DeepSeek 等兼容接口。手机可以直接连接模型，无需经过本仓库的 Node 服务。模型服务可能收费。

在「作品 → 界面设计 → AI 生成设计稿」核对将要发送的项目资料、设计 Skill、布局和色号，确认后再请求模型。模型生成页面结构和示例内容，手机按选项绘制静态 SVG。可以切页、缩放和检查排版，稿内按钮没有业务功能。未配置模型时可以查看本地预设。

[查看摄影网站的宽屏示例](docs/demo/lg-dynamic-webfinal.png) · [查看手机播放器示例](docs/demo/lg-dynamic-musicfull.png)

### 开发包怎么用

把生成的 ZIP 解压到目标项目目录，让编程 Agent 先读 `AGENTS.md`，结合 `TASKS.md` 和验收要求实施。确认过的设计资料会随包导出，重点可以看 `DESIGN.md`、`design/preview.svg`、`design/tokens.json` 和 `skills/`。具体文件随项目选择变化。编码、运行和验收在目标工程完成。

## 工程结构

```text
android/
├── app/src/main/java/com/linggou/app/
│   ├── feature/          灵感、创作、作品、我的
│   ├── backend/          私有 ContentProvider 和手机端业务
│   ├── core/local/       Room、迁移、预置数据与本地设置
│   └── core/network/     数据访问、手机直连模型和可选服务接口
├── app/src/test/         JVM 单元测试
├── app/src/androidTest/  设备测试
└── app/schemas/          Room 数据库结构
server/                   可选的 Express、TypeScript、Prisma 和 MySQL 服务
docs/                     运行截图、数据库说明和第三方声明
```

手机界面通过 Binder 调用私有的 `:backend` 进程。工作区使用 Room 和 Android 自带的 SQLite，数据库首次运行时创建。手机不用额外安装数据库。

[数据表与迁移](docs/database.md) · [界面规范](android/DESIGN.md) · [可选服务端](server/README.md)

## 构建与测试

在 `android/` 下执行。Windows 使用 PowerShell。

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest assembleDebugAndroidTest
```

macOS 或 Linux 使用 Gradle Wrapper。

```sh
./gradlew assembleDebug testDebugUnitTest assembleDebugAndroidTest
```

生成的调试安装包位于 `android/app/build/outputs/apk/debug/app-debug.apk`。设备测试会写入示例项目，建议在专用模拟器上运行。详见[测试说明](docs/testing.md)。

## 数据与许可

- 仓库不提供模型密钥。手机端把接口设置保存在应用的本地偏好存储中。分享截图、日志、开发包或数据库前请检查其中的个人信息。
- 本项目代码使用 [MIT](LICENSE)。第三方图片、工具及依赖的适用范围见[素材与第三方说明](THIRD_PARTY_NOTICES.md)。
