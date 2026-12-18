# 灵构 Android 界面规范

新增页面以灵感首页、项目工作台和已有 Compose 组件为准。这里记录的是灵构自己的样式，和用户从工作台导出的项目设计说明分开维护。构建项目无需安装额外的设计工具。

## 颜色和层级

- 背景用 `PorcelainBase`，主页面沿用 `SunsetCanvas` 的暗色背景。浮层留出状态栏、导航栏和输入法空间。
- 主文字用 `EspressoInk`，次要信息用 `WarmTaupe`。中文使用系统字体，标题、正文和辅助文字优先取 `LingGouTheme` 的字号与行高。
- 主操作用白底深色字的胶囊按钮，次操作用深色底、浅色字和细边。分段选中态用 `ActivePillFill`。玉绿色用于状态、进度和少量关系连线。
- 页面左右通常留 16 dp。章节和表单用 `PorcelainCard`，工作台常用 24 或 26 dp 圆角。卡片内用间距和分隔线组织内容。正文要能换行，减少重复说明，保留错误、数据来源和联网提示。

## 组件和动效

从 [designsystem](app/src/main/java/com/linggou/app/core/designsystem) 复用组件。

| 场景 | 沿用的组件 |
| --- | --- |
| 主要操作 | `ApricotPrimaryButton`，默认高度 52 dp |
| 页面内切换 | `LiquidGlassSegmentedBar`，滑动选中胶囊 |
| 悬浮按钮与导航 | `LiquidGlassCircleButton`、`LiquidGlassPillButton`、`LiquidGlassBottomBar` |
| 自定义可点击控件 | `stringersTactilePress`，每个操作只绑定一次点击 |
| 内容展开与切换 | `StringersMotion` 中的弹簧参数，遵循 `rememberReducedMotion` |

原项目的动效来源记录在 [StringersMotion.kt](app/src/main/java/com/linggou/app/core/designsystem/StringersMotion.kt)。颜色和排版以 [Color.kt](app/src/main/java/com/linggou/app/core/designsystem/Color.kt) 和 [Theme.kt](app/src/main/java/com/linggou/app/core/designsystem/Theme.kt) 为准。

## 新页面验收

在手机宽度下和原工作台对照。检查长标题、键盘弹出、滚动到底、空数据、加载、禁用、取消和返回时的状态。触控目标尽量达到 48 dp，留意图标附近误触、文字截断和固定按钮遮挡。使用真实项目数据走一遍新增流程。
