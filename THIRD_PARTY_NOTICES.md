# 素材与第三方说明

[MIT 许可证](LICENSE)适用于本项目作者持有权利并按该许可发布的代码。第三方素材、商标及依赖沿用各自的授权条件。

## 图片与色板

项目维护者确认有权在本项目中公开分发随附的配色参考图。该说明不额外授予图片的独立再分发、商用或再许可权。单独使用图片前请向相应权利人核实。

| 文件位置 | 内容 |
|---|---|
| `android/app/src/main/assets/palettes/hok-*.jpg` | 《王者荣耀》角色和皮肤海报，相关作品及标识归原权利人所有 |
| `android/app/src/main/assets/palettes/art-*.jpg` | 名画参考图，作品信息可查阅[手机配色数据](android/app/src/main/java/com/linggou/app/core/local/LocalSeedData.kt) |
| `server/uploads/palettes/` | 联网服务使用的同组参考图 |
| `android/app/src/main/assets/gallery/`、`assets/seed/` 与 `server/uploads/seed/` | 画廊示例封面和页面预览 |
| `docs/demo/` | 应用运行截图，部分内容来自 AI 实测示例 |

## 工具与依赖

- [Gradle](https://gradle.org/) 8.13 Wrapper 使用上游分发的脚本和 JAR，附 [Gradle 许可](docs/licenses/Gradle-LICENSE.txt) 与 [NOTICE](docs/licenses/Gradle-NOTICE.txt)。
- Android 库和版本见 [Gradle 版本目录](android/gradle/libs.versions.toml) 和 [应用构建配置](android/app/build.gradle.kts)。Node 的直接依赖和锁定版本分别见 [package.json](server/package.json) 和 [package-lock.json](server/package-lock.json)。
- 内置设计规则参考 [Material Design 3](https://developer.android.com/develop/ui/compose/designsystems/material3) 和 [Stringers](https://stringers.io/)。仓库提供项目内的设计规则与实现，不随附外部 Skill 安装包。
