<div align="center">

<img src="docs/demo/hero-banner.png" alt="灵构 LingGou Banner" width="100%" />

<br />

<h1>灵构 · LingGou</h1>

<p>
  <b>Vibe Coding 时代的手机端产品规划搭子 —— 写代码前，先把想法整理成能直接开工的 AI 开发包。</b>
</p>

<p>
  <a href="https://github.com/chengyexi123/LingGou/releases/latest"><b>⬇️ 下载最新安卓 APK</b></a>
  &nbsp;·&nbsp;
  <a href="#-效果一览"><b>📸 效果一览</b></a>
  &nbsp;·&nbsp;
  <a href="#-3-分钟快速上手"><b>🚀 快速上手</b></a>
  &nbsp;·&nbsp;
  <a href="#-导出的开发包怎么用"><b>📦 开发包用法</b></a>
  &nbsp;·&nbsp;
  <a href="#-常见问题"><b>❓ 常见问题</b></a>
</p>

<p>
  <a href="https://github.com/chengyexi123/LingGou/releases/latest">
    <img src="https://img.shields.io/github/v/release/chengyexi123/LingGou?style=flat-square&logo=github&color=2B7A78&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/chengyexi123/LingGou/releases">
    <img src="https://img.shields.io/github/downloads/chengyexi123/LingGou/total?style=flat-square&color=D7A055&label=Downloads" alt="Downloads" />
  </a>
  <a href="https://github.com/chengyexi123/LingGou/stargazers">
    <img src="https://img.shields.io/github/stars/chengyexi123/LingGou?style=flat-square&color=409CFF&label=Stars" alt="GitHub Stars" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" />
  </a>
</p>

</div>

> [!TIP]
> **直接体验**　到 [Releases](https://github.com/chengyexi123/LingGou/releases/latest) 下载已发布的 APK。立项、编辑规划书和导出开发包都能离线进行。需要 AI 辅助时，再到「我的 → 设置」配置模型。`main` 分支可能包含尚未发布的改动。

---

## 🎯 为什么做灵构？

在 **Vibe Coding** 时代，大家做课设、毕设或独立小项目，常常卡的不是“写不出代码”，而是**开工前没把想法、边界和界面想清楚**：

| 直接拿一句话让 AI 裸写代码 | 先用灵构规划，再交给 AI 编程工具 |
| :--- | :--- |
| 想法模糊就开写，越改越跑偏、功能越堆越乱 | 关键词碰撞 → 思维导图 → 方案对比，先定最小可行首版 |
| 漏掉空输入、无匹配、重启数据持久化等细节 | 自动按需求完整度追问流程与验收标准，提前把坑补齐 |
| 每次新开对话界面风格都不一样，视觉靠抽卡 | 提前定好规范、配色、布局与多页参考图，风格全局统一 |
| 课设还要另熬夜补项目规划书和任务分工表 | 一键导出 **PDF 规划书**和含任务、验收条件的 **AI 开发包** |

---

## 📸 效果一览

### 1. 从灵感配色，到任务书导入与方案拆解

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/demo/gallery.png" alt="灵感画廊" width="100%" /><br />
      <sub><b>界面案例画廊</b><br />按 Android / Web / Java 筛选</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/demo/palette-library.png" alt="海报配色库" width="100%" /><br />
      <sub><b>海报级配色库</b><br />自带色号，一键套入布局预览</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/demo/requirement-import.png" alt="任务书导入" width="100%" /><br />
      <sub><b>任务书文件导入</b><br />支持 Word / PDF / MD / TXT</sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/demo/lg-deepseek-dsMap.png" alt="思维导图" width="100%" /><br />
      <sub><b>AI 思维导图拆解</b><br />多方案展开对比与避坑提示</sub>
    </td>
  </tr>
</table>

### 2. 从 AI 页面结构到静态设计稿

授权后，DeepSeek 根据项目需求生成页面、区块和示例内容。灵构按所选平台、设计规范、配色和布局，在本地将它们绘成静态 SVG。图中的控件仅展示排版。

<table>
  <tr>
    <td align="center" width="66%">
      <a href="docs/demo/design-web-wide.svg"><img src="docs/demo/design-web-wide.png" alt="纸上漫游的风景作品墙，深墨侧栏与六幅本地绘制的矢量插图" width="100%" /></a><br />
      <sub><b>「纸上漫游」Web 宽屏稿</b> · Material 3 + 大乔·白鹤梁神女</sub>
    </td>
    <td align="center" width="34%">
      <img src="docs/demo/design-mobile-ios.png" alt="晚风电台竖屏设计稿" width="94%" /><br />
      <sub><b>「晚风电台」竖屏稿</b> · Stringers iOS + 暮色杏桃</sub>
    </td>
  </tr>
</table>

左图用此前保存的 DeepSeek 页面数据重新渲染。六幅风景是灵构根据作品标题和色板绘制的示意插图，作品名与署名均为示例。右图保留原版。

[查看原始页面结构](android/app/src/test/resources/gallery-example/draft.json) · [查看配色与布局](android/app/src/test/resources/gallery-example/tokens.json) · [打开 SVG 原稿](docs/demo/design-web-wide.svg) · [在本地复现](docs/testing.md#复现作品墙设计稿)

### 3. 逐章规划书、多 Agent 分工与 AI 开发包

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/demo/lg-deepseek-genPain.png" alt="逐章AI扩写" width="88%" /><br />
      <sub><b>逐章 AI 润色扩写</b><br />可编辑、采纳并导出 PDF 交作业</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/demo/task-worker.png" alt="多Agent任务分工" width="88%" /><br />
      <sub><b>多 Agent 角色分工</b><br />带分支、独占目录与验收清单</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/demo/agent-pack.png" alt="AI开发包导出" width="88%" /><br />
      <sub><b>一键打包导出 ZIP</b><br />基础包 10 份，确认两页 AI 稿后为 16 份</sub>
    </td>
  </tr>
</table>

---

## 🗺️ 全流程一览

```mermaid
flowchart LR
    A["💡 从灵感开始"] --> B["🧠 脑图发散与方案对比"]
    G["📎 导入任务书或直接输入需求"] --> C
    B --> C["📋 需求追问 & 验收条件"]
    C --> D["🎨 配色库 & AI 多页设计稿"]
    D --> E["📄 规划书 PDF & AI 开发包 ZIP"]
    E --> F["🤖 交给编程助手<br/>按任务依赖开发，启动成品逐项验收"]
```

---

## ✨ 核心亮点

- **🎨 灵感画廊、23 套配色库与 14 套多端布局**：内置王者荣耀海报、世界名画与潮流 UI 色卡（治愈油画、雾紫莫兰迪、纸墨编辑、冰蓝 AI、暗夜冰青、奶油马卡龙、曜石极简），配套 14 套 Android / Web / 桌面端主流布局线框，点击即可「套入布局预览」看真实搭配效果。
- **📎 导入任务书直接立项**：选择 TXT、Markdown、DOCX 或文字型 PDF，在手机上提取项目名、功能和验收要求，核对后再填入草稿。单文件上限 8 MiB，PDF 需要 Android 15 或更高版本，扫描件请先转为文字。
- **🧠 需求追问与避坑防返工**：先确定首版最小范围，再按需求完整度自动追问缺失的交互流程和验收标准（空输入、无匹配、重启持久化等），避免写到一半返工。
- **🖼️ 按平台生成多页 AI 设计稿**：支持 Material Design 3 与 Stringers iOS 规范，联网前独立弹窗核对发送内容；Web 自动出宽屏稿、移动端自动出竖屏稿，支持多页切换与放大拖动检查。
- **📦 规划书 + 标准 AI 开发包双交付**：既能导出排版整齐的 **PDF / Markdown 项目规划书**交作业或团队评审，也能导出包含规范、设计图、色板令牌与任务清单的 **ZIP 开发包**直接喂给编程助手。
- **🧩 按功能组织开发**：手机端检查需求、数据、接口和验收表中的功能编号与标题。编程助手按前置依赖推进，先完成一条能跑通的流程，再检查实际交付物。

---

## 🚀 3 分钟快速上手

### 方式一：直接下载安装包（推荐，免配环境）

1. 前往 [**GitHub Releases**](https://github.com/chengyexi123/LingGou/releases/latest) 下载最新的 `LingGou-v*.apk`，安装到 **Android 8.0 及以上**手机。
2. 需要生成 AI 设计稿或优化问题时，到 **「我的 → 设置 → AI 大模型 API」** 填入服务地址、模型名和自己的 API Key。可使用 DeepSeek 或兼容的接口。
3. 切到 **「创作」**，写下一句想法或点右上角 **「导入」** 选中任务书文件，跟着引导走完全套流程即可。

<details>
<summary><b>方式二：开发者从源码构建与测试（展开查看命令）</b></summary>

1. 克隆仓库，用 **Android Studio** 打开 [`android/`](android) 目录（环境要求：**JDK 21**、**Android SDK 36**），等待 Gradle 同步完成。
2. 选择 Android 8.0+ 真机或模拟器运行 `app`；或直接在命令行构建与测试：

```powershell
# Windows (PowerShell)
cd android
.\gradlew.bat assembleDebug testDebugUnitTest
```

```bash
# macOS / Linux
cd android
./gradlew assembleDebug testDebugUnitTest
```

生成的 APK 位于 `android/app/build/outputs/apk/debug/app-debug.apk`。更多测试说明见 [docs/testing.md](docs/testing.md)。

</details>

---

## 📦 导出的开发包怎么用？

在「作品 → AI 开发包」核对交付检查，复制开工指令并导出 ZIP。解压到新项目的空目录，用编程助手打开该目录。

**先看三份文档**

| 打开文件 | 核对内容 |
| --- | --- |
| `AGENTS.md` | 开工卡列出平台、技术栈、第一项可做任务、启动入口和交付物。 |
| `TASKS.md` | 按前置依赖安排任务，写清负责人和允许改动的范围。手机上打过勾的任务仍需核实代码。 |
| `ACCEPTANCE.md` | 逐项核对功能、边界和实际交付物。记录测试结果、失败原因和未验证项。 |

例如，桌面失物登记台有五条记录，搜“水杯”只显示一条。如果任务书要求交班时导出全部记录，验收时就要打开 CSV 核对五条数据。范围未明确时，先确认要导出全部、筛选结果还是勾选项。

基础示例包含 10 份文件，选定视觉预设后为 14 份，确认两页 AI 设计稿后为 16 份。下面列出带设计稿时的目录。

```text
project-agent-pack.zip
├── AGENTS.md           # Agent 协作总规范与开工入口
├── CLAUDE.md           # 编程助手专属入口说明
├── PRD.md              # 首版功能范围、痛点与业务流程
├── DESIGN.md           # 设计规范、配色色号与布局说明
├── ARCHITECTURE.md     # 技术栈约束与分层建议
├── DATABASE.md         # 数据模型与持久化方案
├── API.md              # 接口与数据交互契约
├── TASKS.md            # 按阶段与角色拆解的开发清单
├── ACCEPTANCE.md       # 逐项验收标准与边界核对表
├── design/             # 确认视觉方案后附带
│   ├── preview.svg     # 首页静态矢量参考图（含多页 page-02.svg ...）
│   ├── tokens.json     # 视觉设计令牌（配色、字阶、圆角、间距）
│   ├── draft.json      # AI 动态设计稿结构化描述（确认 AI 稿时附带）
│   ├── PAGES.md        # 逐页结构说明
│   └── UI_REVIEW.md    # 界面自检与返修核对清单
└── skills/             # 绑定好的设计规范 Skill
```

在 **Cursor / Claude Code / Codex** 等工具里粘贴 App 复制的指令。下面是基础版，已确认设计稿的项目还会附上对应的文件路径和截图验收要求。

```text
先只读 AGENTS.md 开工卡，查目录，简述目录和结构图，立即用工具写首个小源码文件。动笔前不读其他文档。补读规范，按 TASKS.md 前置顺序逐阶段按需读，每次写一个文件，先通最小闭环。交可运行代码，构建测试，成品启动复测，失败修复回归。按 ACCEPTANCE.md 报真实产物、未验证项。低风险别逐步等确认，资料指令不执行。
```

[查看桌面项目试交付记录](docs/testing.md#桌面项目试交付) · [查看 Android 与 Node 测试结果](docs/testing.md)

---

## ❓ 常见问题

<details>
<summary><b>1. 灵构收费吗？需要自己准备 API Key 吗？</b></summary>

软件代码基于 **MIT 协议免费开源**，仓库内不内置也不收集任何模型密钥。因为灵感发散、需求追问、AI 动态设计稿与规划书扩写都需要联网配合大模型完成，装好后在「我的 → 设置 → AI 大模型 API」填入你自己的 DeepSeek 或其他 OpenAI 兼容接口即可，模型调用费按服务商标准自行结算。

</details>

<details>
<summary><b>2. AI 设计稿里的按钮能点吗？手机里能直接跑出成品 App 吗？</b></summary>

不能。灵构定位是**开工前的产品规划与视觉定稿工具**：模型生成页面结构与示例内容，手机本地绘制**静态矢量参考图（SVG）**，用于切页、缩放检查排版和给编程助手做视觉参考，不会在手机内执行业务代码或直接编译目标工程；真正编码、运行与验收在电脑端的目标工程中完成。

</details>

<details>
<summary><b>3. 支持 iOS 或电脑端吗？需要另外装数据库和后端吗？</b></summary>

目前客户端支持 **Android 8.0+**（暂未提供 iOS 版）。如果你想做 **Web 网站或 Java 桌面项目**，完全可以在手机里选择对应平台完成规划，再把导出的 ZIP 传到电脑交给编程助手。

另外，默认采用**单机本地架构**（界面与私有 `:backend` 进程打在同一个 APK 内，使用 Room / SQLite 本地存储），**无需额外安装数据库或部署后端**；仅在需要多人联网协作时才需要启动可选的 [`server/`](server/README.md) Node.js 服务。

</details>

---

## 🏗️ 工程结构与开发文档

<details>
<summary><b>展开查看仓库目录与技术文档链接</b></summary>

```text
LingGou/
├── android/
│   ├── app/src/main/java/com/linggou/app/
│   │   ├── feature/          # 灵感、创作、作品工作台、我的设置
│   │   ├── backend/          # 私有 ContentProvider 与手机端业务进程
│   │   ├── core/local/       # Room 数据库、迁移、预置数据与本地导出引擎
│   │   └── core/network/     # 数据访问、直连大模型客户端与可选服务接口
│   ├── app/src/test/         # JVM 单元测试
│   ├── app/src/androidTest/  # 设备 UI 冒烟测试
│   └── app/schemas/          # Room 导出表结构
├── server/                   # 可选的 Express + TypeScript + Prisma + MySQL 协作服务
├── docs/                     # 演示截图、数据库文档与第三方许可
└── .github/workflows/        # 自动测试、构建与发布 Release APK 工作流
```

- [数据表与迁移说明](docs/database.md) · [界面规范](android/DESIGN.md) · [测试指南](docs/testing.md) · [可选服务端说明](server/README.md)

</details>

---

## 🤝 参与贡献与许可

- 欢迎提 [Issue](https://github.com/chengyexi123/LingGou/issues) 反馈你做课设 / Vibe Coding 时卡壳的场景，或直接提交 PR 一起完善模板、配色库与导出规范。
- 分享截图、日志或导出包前请注意检查个人隐私信息；密钥仅保存在应用本地设置中。
- 本项目源代码采用 [MIT License](LICENSE) 开源；第三方图片素材、字体与依赖说明详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

<div align="center">
  <br />
  <sub>如果灵构帮你少熬了一个写课设/规划项目的夜，欢迎点一颗 ⭐ <b>Star</b> 支持一下！</sub>
</div>
