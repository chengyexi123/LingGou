# 测试说明

## 静态设计稿的验证范围

在 Windows、JDK 21 和 Android SDK 36 的环境下，公开版调试 APK 和设备测试 APK 均编译成功。Android JVM 单测 307 项通过，无失败或跳过。新增 20 项涉及提示词、布局与配色、作品墙、详情和示例复现。本次没有重新运行真机、模拟器或可选 Node 服务的测试。

新提示词按首版功能选择主区块，让题名、署名和属性在列表与详情之间保持一致。提示词示例和 SVG 渲染器共用布局映射。配色先取项目实际色号，缺色时才使用视觉预设。项目资料单独编码，模型回答须通过格式和功能覆盖检查。

在隔离目录用应用的提示词生成器构造了「候鸟行记」的虚构需求，通过 Claude Code 和 WorkBuddy 调用 DeepSeek。第一次返回两页，包含五幅作品、主题筛选和第一幅作品的资料。保留这次回答，用 JVM 执行应用的解析和绘图代码。网页插图由本地矢量绘制规则生成，题材有局限。这里没有测试手机直连模型或其他行业的端到端效果。

用同一份页面数据检查了升级前后的输出。「晚风电台」两页手机 SVG 逐字节相同，README 的手机 PNG 也保持原样。宽屏侧栏的作品墙和作品详情改用同一套绘图规则。首图尺寸、署名位置和留白参考了 [Magnum Photos](https://www.magnumphotos.com/) 的作品编排以及 [Linear 的界面设计复盘](https://linear.app/now/how-we-redesigned-the-linear-ui)，未引入外站图像。

## 此前开发包导出升级的检查

在 Windows 上使用 JDK 21、Android SDK 36 和已缓存的 Gradle 依赖构建公开版。将仓库中的 `server/` 复制到独立目录后，按锁文件离线安装依赖并测试。

| 检查 | 结果 |
|---|---|
| Android 调试 APK 与设备测试 APK 编译 | 通过，调试 APK 的 v2 签名校验通过 |
| Android JVM 单测 | 287 项通过，无跳过 |
| Node 依赖安装、Prisma 客户端生成和 TypeScript 构建 | 通过 |
| Node 测试 | 23 项通过，无跳过 |

本次没有连接真实 MySQL 或应用内 AI 服务，没有重跑 Android 真机或模拟器测试。设备测试 APK 仅完成编译。尚未验证其他系统上的全新依赖下载。

新增 26 项 Android 单测，覆盖开工指令、按平台生成的开工卡、导入导出与检索约定，以及四张功能表的编号和标题一致性。例如，需求正文提到 F03，但验收表漏掉这一行时，本地检查应提示具体文件和编号。

## 复现作品墙设计稿

「纸上漫游」沿用已导出的 [页面结构](../android/app/src/test/resources/gallery-example/draft.json) 和 [设计参数](../android/app/src/test/resources/gallery-example/tokens.json)。两份输入来自同一个开发包。示例测试还原项目的平台、设计规范、布局、色板和页面导航，调用与 App 预览、开发包导出共用的 [SVG 渲染器](../android/app/src/main/java/com/linggou/app/feature/project/DynamicSvgRenderer.kt)。复现不调用模型，不需要密钥。

在 `android/` 目录运行下面的命令。Windows 使用 `gradlew.bat`，macOS 和 Linux 使用 `./gradlew`。

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "*WebGalleryExampleTest*" --rerun-tasks
```

浏览器打开 `app/build/reports/gallery-example/preview.svg` 即可查看作品墙，`page-02.svg` 是详情页。README 左图是前者在浏览器中的两倍分辨率截图。可与[入库的 SVG](../docs/demo/design-web-wide.svg)核对。不同设备的中文字体可能略有差异。

宽屏左侧导航布局中，当页面仅包含作品网格和筛选两个区块，且有 3 至 6 个作品、1 至 6 个筛选项时，渲染器采用这套排版。插图由本地规则结合标题关键词和用户配色绘制。其他页面沿用通用排版。示例测试还会核对作品标题、作者、筛选词、导航和配色，检查是否包含外链图片或脚本。

## 桌面项目试交付

用相同的 Windows 失物登记台需求，分别调用升级前后的 Android 导出逻辑。两份开发包各有 10 个文件。入口文件 `AGENTS.md` 从 9,680 字节减到 7,005 字节，整包解压后从 59,682 字节增至 61,860 字节，补充了检索、全量导出和异常处理的验收条件。

让独立的 DeepSeek 编程会话读取解压后的开发包，发给它 App 生成的开工指令。会话只有文件读写权限，构建和测试由审核方独立执行。

1. 第一轮读取九份资料后触及输出上限，没有交出源码。第二轮保留这十份文件，只调整开工指令，要求先读开工卡并写出首个小文件，再按任务依赖补读规范。
2. 第二轮交出的程序能打包，71 项样例测试中有 69 项通过。一项用实体列表和编号列表直接比较，另一项把损坏文件的初始化失败误报为打开失败。返修一次后，71 项全部通过。
3. 独立复验用五条记录检查重启、特殊字符和 CSV 全量导出。另用 Qt 离屏窗口登记三条记录，重开后搜索“水杯”只显示一条，导出的 CSV 仍有三条。系统文件选择框由测试提供保存路径。
4. 用 PyInstaller 打包后，从实际交付目录两次启动 Windows 程序，窗口均能响应并正常退出。未在另一台电脑复测。

本次提交将两处返修经验补进了 `API.md` 和 `DATABASE.md` 的生成规则。最终版经过导出内容核对和自动化测试，尚未用它再做一轮独立开发。上述 71 项属于样例项目，未计入灵构自己的 287 项测试。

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
