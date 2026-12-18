package com.linggou.app.feature.project

/**
 * 桌面端（platform = "DESKTOP"）的目标系统、技术栈与交付建议。
 * 目标系统、桌面技术栈与老师要求统一保存在 PlanNotes.tech 的首部与正文中，不新增表或重复字段。
 */

internal val desktopSystems: List<String> = listOf("跨平台", "Windows", "macOS", "Linux")

internal val desktopStacks: List<String> = listOf(
    "自动推荐",
    "C# + WPF",
    "C# + Avalonia",
    "Python + PySide6",
    "TypeScript + Electron",
    "TypeScript + Tauri",
    "Java + JavaFX",
    "C++ + Qt",
    "Swift + SwiftUI",
)

internal data class DesktopSpec(
    val os: String,
    val stack: String,
    val build: String,
    val test: String,
    val artifact: String,
    val storage: String,
    val structure: String,
    val summary: String,
)

private const val DEFAULT_SYSTEM = "跨平台"
private const val AUTO_STACK = "自动推荐"
private const val SYSTEM_LABEL = "目标系统"
private const val STACK_LABEL = "桌面技术栈"
private const val WINDOWS = "Windows"
private const val MACOS = "macOS"
private const val LINUX = "Linux"

private data class DesktopTechParts(
    val declaredSystem: String?,
    val declaredStack: String?,
    val body: String,
)

/**
 * 只替换首部的“目标系统：xxx\n桌面技术栈：xxx”两行，原技术正文原样保留；
 * 未选系统（空白/无效值）默认“跨平台”，未选技术栈默认“自动推荐”。
 * 不截断正文，超出 PlanNotes.tech 上限时由调用方提示，避免静默丢弃老师要求。
 */
internal fun withDesktopSelection(tech: String, os: String, stack: String): String {
    val body = splitDesktopTech(tech).body
    val system = normalizeDesktopSystem(os)
    val stackChoice = normalizeStackChoice(stack)
    val header = "$SYSTEM_LABEL：$system\n$STACK_LABEL：$stackChoice"
    return if (body.isBlank()) header else "$header\n$body"
}

internal fun desktopSpec(tech: String): DesktopSpec {
    val parts = splitDesktopTech(tech)
    val body = parts.body.trim()
    val declaredSystem = parts.declaredSystem?.let(::canonicalSystem)
    val declaredStackRaw = parts.declaredStack?.trim().orEmpty()
    val explicitStack = if (declaredStackRaw.isEmpty() || isAutoStack(declaredStackRaw)) {
        null
    } else {
        normalizeStackChoice(declaredStackRaw)
    }
    val baseOs = baseSystem(declaredSystem, body)
    val bodyStack = recommendStackFromBody(body, baseOs)
    val stack = explicitStack ?: bodyStack ?: defaultStackFor(baseOs)
    val system = resolveActualSystem(declaredSystem, body, stack)
    return DesktopSpec(
        os = system,
        stack = stack,
        build = buildForStack(stack, system),
        test = testForStack(stack, system),
        artifact = artifactForStack(stack, system),
        storage = storageGuidance(body),
        structure = structureForStack(stack),
        summary = summaryFor(
            stack = stack,
            system = system,
            fromBody = explicitStack == null && bodyStack != null,
            explicit = explicitStack != null,
        ),
    )
}

private fun splitDesktopTech(tech: String): DesktopTechParts {
    val normalized = tech.replace("\r\n", "\n").replace('\r', '\n')
    if (normalized.isBlank()) return DesktopTechParts(null, null, "")
    val lines = normalized.split('\n')
    var index = 0
    while (index < lines.size && lines[index].isBlank()) index++
    var system: String? = null
    var stack: String? = null
    var cursor = index
    var matchedHeader = false
    while (cursor < lines.size) {
        val line = lines[cursor].trim()
        val systemValue = headerValue(line, SYSTEM_LABEL)
        if (systemValue != null && system == null) {
            system = systemValue
            cursor++
            matchedHeader = true
            continue
        }
        val stackValue = headerValue(line, STACK_LABEL)
        if (stackValue != null && stack == null) {
            stack = stackValue
            cursor++
            matchedHeader = true
            continue
        }
        break
    }
    if (!matchedHeader) {
        return DesktopTechParts(null, null, normalized.trim('\n'))
    }
    val body = lines.drop(cursor).joinToString("\n").trimStart('\n')
    return DesktopTechParts(
        declaredSystem = system?.takeIf { it.isNotBlank() },
        declaredStack = stack?.takeIf { it.isNotBlank() },
        body = body,
    )
}

private fun headerValue(line: String, label: String): String? {
    if (!line.startsWith(label)) return null
    val rest = line.substring(label.length).trimStart()
    if (rest.isEmpty()) return ""
    if (rest.first() != '：' && rest.first() != ':') return null
    return rest.drop(1).trim()
}

private fun canonicalSystem(raw: String): String? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    desktopSystems.firstOrNull { it.equals(value, ignoreCase = true) }?.let { return it }
    val compact = value.replace(" ", "").lowercase()
    return when (compact) {
        "windows", "win", "win10", "win11", "windows10", "windows11", "windows系统", "windows桌面" -> WINDOWS
        "macos", "mac", "osx", "macosx", "mac系统" -> MACOS
        "linux", "ubuntu", "linux系统" -> LINUX
        "跨平台", "全平台", "多平台", "crossplatform", "cross-platform", "pc" -> DEFAULT_SYSTEM
        else -> null
    }
}

private fun normalizeDesktopSystem(raw: String): String = canonicalSystem(raw) ?: DEFAULT_SYSTEM

private fun isAutoStack(raw: String): Boolean {
    val compact = compactToken(raw)
    return compact == AUTO_STACK || compact == "自动" || compact == "智能推荐" || compact == "系统推荐" || compact == "auto"
}

private fun normalizeStackChoice(raw: String): String {
    val value = raw.trim()
    if (value.isEmpty()) return AUTO_STACK
    if (isAutoStack(value)) return AUTO_STACK
    val compact = compactToken(value)
    desktopStacks.firstOrNull { it != AUTO_STACK && compactToken(it) == compact }?.let { return it }
    return value
}

private fun compactToken(raw: String): String =
    raw.lowercase().replace(Regex("""[\s+＋/·,，、_\-]+"""), "")

private fun baseSystem(declaredSystem: String?, body: String): String {
    val inferred = inferSystemFromText(body)
    return when {
        declaredSystem != null && declaredSystem != DEFAULT_SYSTEM -> declaredSystem
        declaredSystem == DEFAULT_SYSTEM ->
            if (inferred != null && inferred != DEFAULT_SYSTEM) inferred else DEFAULT_SYSTEM
        else -> inferred ?: DEFAULT_SYSTEM
    }
}

private fun resolveActualSystem(declaredSystem: String?, body: String, stack: String): String {
    val base = baseSystem(declaredSystem, body)
    val exclusive = exclusiveSystemFor(stack)
    if (exclusive != null && (declaredSystem == null || declaredSystem == DEFAULT_SYSTEM)) return exclusive
    return base
}

private fun inferSystemFromText(text: String): String? {
    if (text.isBlank()) return null
    val windows = WINDOWS_TEXT_RE.containsMatchIn(text)
    val mac = MAC_TEXT_RE.containsMatchIn(text)
    val linux = LINUX_TEXT_RE.containsMatchIn(text)
    if (listOf(windows, mac, linux).count { it } >= 2) return DEFAULT_SYSTEM
    if (windows) return WINDOWS
    if (mac) return MACOS
    if (linux) return LINUX
    if (CROSS_TEXT_RE.containsMatchIn(text)) return DEFAULT_SYSTEM
    return null
}

private fun defaultStackFor(system: String): String = when (system) {
    WINDOWS -> "C# + WPF"
    MACOS -> "Swift + SwiftUI"
    LINUX -> "C++ + Qt"
    else -> "TypeScript + Electron"
}

private fun exclusiveSystemFor(stack: String): String? {
    val key = stack.lowercase()
    val family = stackFamily(stack)
    return when {
        family == StackFamily.DOTNET && (key.contains("wpf") || key.contains("winforms") || key.contains("winui")) -> WINDOWS
        key.contains("mfc") || key.contains("win32") -> WINDOWS
        key.contains("swiftui") || key.contains("appkit") || key == "swift" || key.startsWith("swift +") -> MACOS
        else -> null
    }
}

private val WINDOWS_TEXT_RE = Regex("""(?<![a-z])windows(?![a-z])|win10|win11|win7""", RegexOption.IGNORE_CASE)
private val MAC_TEXT_RE = Regex("""macos|mac\s*osx?|(?<![a-z])mac(?![a-z])|苹果电脑|苹果桌面""", RegexOption.IGNORE_CASE)
private val LINUX_TEXT_RE = Regex("""(?<![a-z])linux(?![a-z])|ubuntu|deepin|统信|麒麟|kylin|centos|fedora""", RegexOption.IGNORE_CASE)
private val CROSS_TEXT_RE = Regex("""跨平台|cross[\s-]*platform""", RegexOption.IGNORE_CASE)

private fun recommendStackFromBody(body: String, baseSystem: String): String? {
    if (body.isBlank()) return null
    earliestStackMatch(body, SPECIFIC_STACK_RULES)?.let { return it }
    val csharpStack = if (baseSystem == WINDOWS) "C# + WPF" else "C# + Avalonia"
    val languageRules = listOf(
        Regex("""(?<![a-z])c#|(?<![a-z])csharp(?![a-z])|\.net(?![a-z])|(?<![a-z])dotnet(?![a-z])""", RegexOption.IGNORE_CASE) to csharpStack,
        Regex("""(?<![a-z])java(?![a-z])""", RegexOption.IGNORE_CASE) to "Java + JavaFX",
        Regex("""(?<![a-z])python[23]?(?![a-z])""", RegexOption.IGNORE_CASE) to "Python + PySide6",
        Regex(
            """typescript|(?<![a-z])javascript(?![a-z])|(?<![a-z])node(?:\.?js)?(?![a-z])|(?<![a-z])deno(?![a-z])""",
            RegexOption.IGNORE_CASE,
        ) to "TypeScript + Electron",
        Regex("""c\+\+|(?<![a-z])cpp(?![a-z])""", RegexOption.IGNORE_CASE) to "C++ + Qt",
        Regex("""(?<![a-z])swift(?![a-z])""", RegexOption.IGNORE_CASE) to "Swift + SwiftUI",
        Regex(
            """(?<![a-z])golang(?![a-z])|(?<![a-z])go(?=\s*(?:语言|开发|桌面|客户端|应用|程序|gui|[，。;；,.]|\z))""",
            RegexOption.IGNORE_CASE,
        ) to "Go",
        Regex("""(?<![a-z])rust(?![a-z])""", RegexOption.IGNORE_CASE) to "Rust",
        Regex("""(?<![a-z])dart(?![a-z])""", RegexOption.IGNORE_CASE) to "Dart",
        Regex("""(?<![a-z])kotlin(?![a-z])""", RegexOption.IGNORE_CASE) to "Kotlin",
        Regex("""(?<![a-z])php(?![a-z])""", RegexOption.IGNORE_CASE) to "PHP",
    )
    return earliestStackMatch(body, languageRules)
}

private fun earliestStackMatch(text: String, rules: List<Pair<Regex, String>>): String? {
    var bestIndex = Int.MAX_VALUE
    var bestLength = -1
    var bestStack: String? = null
    rules.forEach { (regex, stack) ->
        val match = regex.find(text) ?: return@forEach
        val index = match.range.first
        val length = match.range.last - match.range.first + 1
        if (index < bestIndex || (index == bestIndex && length > bestLength)) {
            bestIndex = index
            bestLength = length
            bestStack = stack
        }
    }
    return bestStack
}

private fun stackRule(pattern: String, stack: String): Pair<Regex, String> =
    Regex(pattern, RegexOption.IGNORE_CASE) to stack

private val SPECIFIC_STACK_RULES: List<Pair<Regex, String>> = listOf(
    stackRule("""(?<![a-z])wpf(?![a-z])|windows\s+presentation\s+foundation""", "C# + WPF"),
    stackRule("""avalonia""", "C# + Avalonia"),
    stackRule("""winforms|windows\s+forms""", "C# + WinForms"),
    stackRule("""winui|windows\s+app\s+sdk""", "C# + WinUI"),
    stackRule("""(?<![a-z])maui(?![a-z])""", "C# + .NET MAUI"),
    stackRule("""xamarin""", "C# + Xamarin"),
    stackRule("""qt\s+for\s+python""", "Python + PySide6"),
    stackRule("""python[^。\n；;]{0,16}?(?<![a-z])qt\s*6?(?![a-z])""", "Python + PySide6"),
    stackRule("""(?<![a-z])qt\s*6?[^。\n；;]{0,16}?python""", "Python + PySide6"),
    stackRule("""pyside\s*6""", "Python + PySide6"),
    stackRule("""pyside\s*2""", "Python + PySide2"),
    stackRule("""pyside(?!\s*\d)""", "Python + PySide6"),
    stackRule("""pyqt\s*6""", "Python + PyQt6"),
    stackRule("""pyqt\s*5""", "Python + PyQt5"),
    stackRule("""pyqt(?!\s*\d)""", "Python + PyQt"),
    stackRule("""tkinter""", "Python + Tkinter"),
    stackRule("""wxpython""", "Python + wxPython"),
    stackRule("""(?<![a-z])kivy(?![a-z])""", "Python + Kivy"),
    stackRule("""(?<![a-z])electron(?![a-z])""", "TypeScript + Electron"),
    stackRule("""(?<![a-z])tauri(?![a-z])""", "TypeScript + Tauri"),
    stackRule("""javafx""", "Java + JavaFX"),
    stackRule("""(?<![a-z])swing(?![a-z])""", "Java + Swing"),
    stackRule("""(?<![a-z])swt(?![a-z])""", "Java + SWT"),
    stackRule("""(?<![a-z])qt\s*[56]?(?![a-z0-9])""", "C++ + Qt"),
    stackRule("""(?<![a-z])mfc(?![a-z])""", "C++ + MFC"),
    stackRule("""(?<![a-z])gtk(?![a-z])""", "C + GTK"),
    stackRule("""swiftui""", "Swift + SwiftUI"),
    stackRule("""appkit""", "Swift + AppKit"),
    stackRule("""flutter""", "Flutter Desktop"),
    stackRule("""(?<![a-z])fyne(?![a-z])""", "Go + Fyne"),
    stackRule("""(?<![a-z])wails(?![a-z])""", "Go + Wails"),
    stackRule("""(?<![a-z])egui(?![a-z])""", "Rust + egui"),
    stackRule("""(?<![a-z])slint(?![a-z])""", "Rust + Slint"),
    stackRule("""(?<![a-z])iced(?![a-z])""", "Rust + Iced"),
    stackRule("""compose\s*(?:desktop|multiplatform)""", "Kotlin + Compose Desktop"),
    stackRule("""(?<![a-z])unity(?![a-z])""", "Unity"),
    stackRule("""(?<![a-z])godot(?![a-z])""", "Godot"),
    stackRule("""(?<![a-z])delphi(?![a-z])""", "Delphi"),
)

private enum class StackFamily {
    DOTNET,
    PYTHON,
    JVM,
    CPP,
    GO,
    RUST,
    FLUTTER,
    DART,
    COMPOSE,
    SWIFT,
    ELECTRON,
    TAURI,
    GENERIC,
}

private fun stackFamily(stack: String): StackFamily {
    val key = stack.lowercase()
    return when {
        key.contains("electron") -> StackFamily.ELECTRON
        key.contains("tauri") -> StackFamily.TAURI
        key.contains("wpf") || key.contains("avalonia") || key.contains("winforms") || key.contains("winui") ||
            key.contains("maui") || key.contains("xamarin") || key.contains("c#") || key.contains(".net") -> StackFamily.DOTNET
        key.contains("swift") || key.contains("appkit") -> StackFamily.SWIFT
        key.contains("python") || key.contains("pyside") || key.contains("pyqt") || key.contains("tkinter") ||
            key.contains("wxpython") || key.contains("kivy") -> StackFamily.PYTHON
        key.contains("javafx") || key.contains("swing") || key.contains("swt") ||
            (key.contains("java") && !key.contains("javascript")) -> StackFamily.JVM
        key.contains("flutter") -> StackFamily.FLUTTER
        key == "dart" || key.startsWith("dart ") || key.startsWith("dart+") -> StackFamily.DART
        key.contains("compose") || key.contains("kotlin") -> StackFamily.COMPOSE
        key == "go" || key.startsWith("go ") || key.startsWith("go+") || key.contains("golang") ||
            key.contains("fyne") || key.contains("wails") -> StackFamily.GO
        key.contains("rust") || key.contains("egui") || key.contains("slint") || key.contains("iced") -> StackFamily.RUST
        key.contains("qt") || key.contains("qml") || key.contains("mfc") || key.contains("gtk") ||
            key.startsWith("c++") || key.startsWith("c ") || key.contains("wxwidgets") -> StackFamily.CPP
        else -> StackFamily.GENERIC
    }
}

private fun buildForStack(stack: String, system: String): String = when (stack) {
    "C# + WPF" ->
        "前提：Windows + .NET 8 SDK；在解决方案或项目目录执行 `dotnet build -c Release`。"
    "C# + Avalonia" ->
        "前提：.NET 8 SDK（Windows/macOS/Linux 均可）；执行 `dotnet build -c Release`。"
    "Python + PySide6" ->
        "前提：Python 3.10+ 且 `pip install PySide6 pyinstaller`；入口 `python main.py`，打包执行 `pyinstaller --noconfirm --windowed --name App main.py`。"
    "TypeScript + Electron" ->
        "前提：Node.js 20 LTS 与 npm/pnpm；`npm install` 后执行 `npm run build`（打包用 `npx electron-builder` 或项目 `npm run dist`）。"
    "TypeScript + Tauri" ->
        "前提：Node.js 20 LTS、Rust 工具链（rustup）及平台构建依赖（Windows：MSVC Build Tools + WebView2；macOS：Xcode CLT；Linux：webkit2gtk 等）；`npm install` 后执行 `npm run tauri build`。"
    "Java + JavaFX" ->
        "前提：JDK 21（LTS）+ Maven（或 Gradle）与 JavaFX 依赖；执行 `mvn -q clean package`（Gradle：`./gradlew build`）。"
    "C++ + Qt" ->
        "前提：Qt 6、CMake ≥3.21 与 C++17 编译器（Windows：MSVC/MinGW；macOS：Xcode CLT；Linux：gcc/clang 与 qt6-base-dev）；先 `cmake -S . -B build -DCMAKE_BUILD_TYPE=Release` 再 `cmake --build build --config Release`。"
    "Swift + SwiftUI" ->
        "前提：macOS + Xcode（含命令行工具）；执行 `xcodebuild -project App.xcodeproj -scheme App -configuration Release build`（SwiftPM 工程：`swift build -c release`）。"
    else -> customBuild(stack, system)
}

private fun testForStack(stack: String, system: String): String = when (stack) {
    "C# + WPF", "C# + Avalonia" ->
        "前提：已添加 xUnit/NUnit 测试项目（如 `dotnet new xunit -n App.Tests`）；执行 `dotnet test`。"
    "Python + PySide6" ->
        "前提：已安装 `pytest pytest-qt`；执行 `pytest -q`（至少覆盖业务与数据层）。"
    "TypeScript + Electron" ->
        "前提：已配置 Vitest/Jest；执行 `npm test`（端到端测试可选 `npm run test:e2e`）。"
    "TypeScript + Tauri" ->
        "前提：前端已配置 Vitest/Jest 且 Rust 工具链可用；执行 `npm test` 与 `cargo test --manifest-path src-tauri/Cargo.toml`。"
    "Java + JavaFX" ->
        "前提：已配置 JUnit 5 测试；执行 `mvn test`（Gradle：`./gradlew test`；UI 测试可选 TestFX）。"
    "C++ + Qt" ->
        "前提：已添加 Qt Test/QTest 测试目标；执行 `ctest --test-dir build --output-on-failure`。"
    "Swift + SwiftUI" ->
        "前提：macOS + Xcode；执行 `xcodebuild test -project App.xcodeproj -scheme App -destination 'platform=macOS'`（SwiftPM 工程：`swift test`）。"
    else -> customTest(stack, system)
}

private fun artifactForStack(stack: String, system: String): String = when (stack) {
    "C# + WPF" -> if (system == WINDOWS || system == DEFAULT_SYSTEM) {
        "Windows 交付物：`bin/Release/net8.0-windows/` 下的 `.exe` 与依赖，或 `dotnet publish -c Release -r win-x64 --self-contained true` 输出目录；WPF 仅支持 Windows；未假设已有签名证书。"
    } else {
        "$system 无法直接构建 WPF（仅支持 Windows）；需改选 Windows 目标后交付 exe；未假设已有签名证书。"
    }
    "C# + Avalonia" -> artifactByOs(
        system,
        windows = "`dotnet publish -c Release -r win-x64 --self-contained true`，产物位于 `bin/Release/.../publish/`（`.exe`）；未假设已有签名证书。",
        macOS = "`dotnet publish -c Release -r osx-arm64 --self-contained true`（Intel 用 osx-x64），产物为未签名可执行文件/应用包；首次打开若被 Gatekeeper 拦截需右键打开或自备证书，不假设已有证书。",
        linux = "`dotnet publish -c Release -r linux-x64 --self-contained true`，产物为可执行文件/目录，按目标发行版核对依赖。",
        cross = "在对应 OS 分别执行 `dotnet publish -c Release -r win-x64|osx-arm64|linux-x64 --self-contained true`，产物在各自 `publish/` 目录；macOS 产物默认未签名，不假设已有证书。",
    )
    "Python + PySide6" -> pythonArtifact(system)
    "TypeScript + Electron" -> artifactByOs(
        system,
        windows = "`release/win-unpacked/App.exe` 或 NSIS `.exe` 安装包（electron-builder）；未假设已有签名证书。",
        macOS = "`release/*.dmg` 或 `.zip`（electron-builder）；未配置签名证书时未签名/未公证，首次打开需右键或系统设置放行，不假设已有证书。",
        linux = "`release/*.AppImage` 或 `.deb`（electron-builder）。",
        cross = "在对应 OS 执行 `electron-builder --win|--mac|--linux`，产物在 `release/`（.exe/.dmg/.AppImage）；macOS 未签名需手动放行，不假设已有证书。",
    )
    "TypeScript + Tauri" -> artifactByOs(
        system,
        windows = "`src-tauri/target/release/bundle/msi/*.msi` 或 `nsis/*.exe`（另有免安装 exe）；未假设已有签名证书。",
        macOS = "`src-tauri/target/release/bundle/dmg/*.dmg` 或 `macos/*.app`；无签名证书时未签名/未公证，首次打开需手动放行，不假设已有证书。",
        linux = "`src-tauri/target/release/bundle/deb/*.deb` 或 `appimage/*.AppImage`。",
        cross = "在对应 OS 执行 `npm run tauri build`，产物位于 `src-tauri/target/release/bundle/`（Windows msi/nsis、macOS dmg、Linux deb/AppImage）；macOS 不假设已有签名证书。",
    )
    "Java + JavaFX" -> jvmArtifact(system)
    "C++ + Qt" -> artifactByOs(
        system,
        windows = "`build/Release/App.exe`，用 `windeployqt` 收集 Qt DLL/插件后整体分发；未假设已有签名证书。",
        macOS = "`build/App.app`（用 `macdeployqt` 打包依赖）；默认未签名/未公证，首次打开需右键打开或自备证书，不假设已有证书。",
        linux = "`build/App` 可执行文件（可用 `linuxdeployqt` 打 AppImage）；依赖目标系统 Qt 运行库。",
        cross = "在各 OS 用对应 Qt Kit 构建：Windows 产出 exe（`windeployqt`）、macOS 产出 `.app`（`macdeployqt`）、Linux 产出可执行文件/AppImage；macOS 不假设已有签名证书。",
    )
    "Swift + SwiftUI" -> swiftArtifact(system)
    else -> customArtifact(stack, system)
}

private fun structureForStack(stack: String): String = when (stack) {
    "C# + WPF", "C# + Avalonia" ->
        "Views/          界面窗口与控件（XAML/axaml）\nViewModels/     界面状态与命令绑定\nModels/         数据模型\nServices/       业务逻辑与输入校验\nData/           本地存储与文件读写\ntests/          单元测试"
    "Python + PySide6" ->
        "app/ui/         主窗口、侧栏与功能视图\napp/services/   业务逻辑与输入校验\napp/data/       本地存储与文件读写\ntests/          业务与数据层单元测试"
    "TypeScript + Electron" ->
        "src/main/       主进程、窗口生命周期与本地文件读写\nsrc/preload/    受控 IPC 预加载桥\nsrc/renderer/   界面视图与状态管理\ntests/          逻辑与数据层单元测试"
    "TypeScript + Tauri" ->
        "src/            前端界面与状态管理\nsrc-tauri/      Rust 命令层、窗口配置与本地能力\ntests/          前端与 Rust 单元测试"
    "Java + JavaFX" ->
        "src/main/java/  界面（FXML/控件）、控制器、服务与数据层\nsrc/main/resources/ FXML、样式与资源配置\nsrc/test/java/  单元测试"
    "C++ + Qt" ->
        "src/ui/         窗口、控件与交互\nsrc/core/       业务规则与校验\nsrc/data/       本地存储与文件读写\ntests/          Qt Test 单元测试"
    "Swift + SwiftUI" ->
        "Views/          SwiftUI 界面与窗口\nViewModels/     状态与业务编排\nModels/         数据模型\nServices/       业务逻辑与校验\nData/           本地存储与文件读写\ntests/          单元测试"
    else -> customStructure(stack)
}

private fun summaryFor(stack: String, system: String, fromBody: Boolean, explicit: Boolean): String {
    val base = when {
        explicit -> "$stack（$system）：已按所选桌面技术栈执行。"
        fromBody -> "$stack（$system）：沿用任务书正文技术选型，不强制替换。"
        else -> "$stack（$system）：${reasonForStack(stack)}"
    }
    val warning = compatibilityWarning(stack, system) ?: return base
    return "$base $warning"
}

private fun reasonForStack(stack: String): String = when (stack) {
    "C# + WPF" -> "Windows 原生，.NET 工具链成熟。"
    "C# + Avalonia" -> "C# 跨平台，一套代码覆盖 Windows/macOS/Linux。"
    "Python + PySide6" -> "Python 开发快，Qt 控件完整。"
    "TypeScript + Electron" -> "复用 Web/TypeScript，跨平台一致。"
    "TypeScript + Tauri" -> "包体小、内存低，前端复用高。"
    "Java + JavaFX" -> "JVM 跨平台，适合已有 Java 基础。"
    "C++ + Qt" -> "原生性能强，跨平台成熟。"
    "Swift + SwiftUI" -> "macOS 原生体验最佳。"
    else -> if (stack in desktopStacks) "按所选桌面技术栈执行。" else "按任务书正文执行，不强制替换为预设栈。"
}

private fun compatibilityWarning(stack: String, system: String): String? {
    val exclusive = exclusiveSystemFor(stack) ?: return null
    if (system == exclusive || system == DEFAULT_SYSTEM) return null
    return "注意：$stack 仅支持 $exclusive，请调整目标系统。"
}

private fun artifactByOs(
    system: String,
    windows: String,
    macOS: String,
    linux: String,
    cross: String,
): String = when (system) {
    WINDOWS -> "Windows 交付物：$windows"
    MACOS -> "macOS 交付物：$macOS"
    LINUX -> "Linux 交付物：$linux"
    else -> "跨平台交付物：$cross"
}

private fun pythonArtifact(system: String): String = artifactByOs(
    system,
    windows = "`dist/App/App.exe`（PyInstaller 目录模式）或单文件 exe；未假设已有签名证书。",
    macOS = "`dist/App.app`（`--windowed` 生成）；默认未签名，首次打开需右键或系统设置放行，不假设已有证书。",
    linux = "`dist/App/App` 可执行文件/目录（需目标系统具备对应 glibc 与图形库）。",
    cross = "在 Windows/macOS/Linux 各自执行 PyInstaller，分别得到 `dist/App/App.exe`、`dist/App.app`、`dist/App/App`；macOS 默认未签名，不假设已有证书。",
)

private fun jvmArtifact(system: String): String = artifactByOs(
    system,
    windows = "`target/` 下可执行 jar（含 JavaFX 依赖）或 `jpackage` 生成的应用镜像/`.exe`；未假设已有签名证书。",
    macOS = "`jpackage` 生成的 `.app`/`.dmg` 或可执行 jar；默认未签名，首次打开需右键或自备 Developer ID 证书，不假设已有证书。",
    linux = "`jpackage` 生成的 `.deb`/app-image 或可执行 jar（在目标 Linux 发行版核对依赖）。",
    cross = "同一可执行 jar 可在装有匹配 JDK/JavaFX 的系统运行；分发时在各 OS 用 `jpackage` 生成对应产物（Windows exe/app-image、macOS app/dmg、Linux deb/app-image），macOS 默认未签名、不假设已有证书。",
)

private fun dotnetArtifact(system: String): String = artifactByOs(
    system,
    windows = "`dotnet publish -c Release -r win-x64` 输出目录（exe/安装包视工程配置）；未假设已有签名证书。",
    macOS = "跨平台 .NET 项目执行 `dotnet publish -c Release -f net8.0-maccatalyst` 产出未签名应用包；首次打开可能被拦截，不假设已有证书。",
    linux = "仅跨平台 .NET UI 可构建 Linux 产物（`dotnet publish -c Release -r linux-x64`）；WinForms/WinUI 不支持。",
    cross = "在对应 OS 执行 `dotnet publish -c Release`（WinForms/WinUI 仅 Windows；MAUI 需各平台 workload），macOS 产物默认未签名，不假设已有证书。",
)

private fun swiftArtifact(system: String): String = if (system == MACOS || system == DEFAULT_SYSTEM) {
    "macOS 交付物：Xcode Release 产出的 `.app`（SwiftPM 可用 `swift build` 后自组 bundle）；默认未签名，首次打开需右键或系统设置放行；签名与公证需自备 Developer ID，不假设已有证书。"
} else {
    "$system 无法直接构建 Swift + SwiftUI（仅支持 macOS）；若改在 macOS 构建交付：`.app` 默认未签名，不假设已有证书。"
}

private fun customBuild(stack: String, system: String): String = when (stackFamily(stack)) {
    StackFamily.DOTNET ->
        "前提：.NET 8 SDK（WinForms/WinUI 需 Windows，MAUI 按目标平台安装 workload）；执行 `dotnet build -c Release`（多目标框架用 `-f` 指定）。"
    StackFamily.PYTHON ->
        "前提：Python 3.10+ 并按正文安装对应 GUI 依赖（如 `pip install` 对应库）；入口 `python main.py`，打包按所用库使用 PyInstaller：`pyinstaller --noconfirm --windowed --name App main.py`。"
    StackFamily.JVM ->
        "前提：JDK 21 + Maven（或 Gradle）；执行 `mvn -q clean package`（Gradle：`./gradlew build`）。"
    StackFamily.CPP ->
        "前提：CMake ≥3.21 与 C++17 编译器（Windows：MSVC/MinGW；macOS：Xcode CLT；Linux：gcc/clang；Qt/GTK 等按正文装开发包）；先 `cmake -S . -B build -DCMAKE_BUILD_TYPE=Release` 再 `cmake --build build --config Release`。"
    StackFamily.GO -> when {
        stack.lowercase().contains("fyne") ->
            "前提：Go 1.22+ 与 C 编译器（Windows 用 MinGW-w64，macOS/Linux 用系统 clang/gcc）；先 `go mod tidy`，再执行 `go build -o app .`。"
        stack.lowercase().contains("wails") ->
            "前提：Go 1.22+、Node.js 20 LTS 与 Wails CLI（`go install github.com/wailsapp/wails/v2/cmd/wails@latest`）；执行 `wails build`。"
        else ->
            "前提：Go 1.22+（如用 Fyne/Wails 等 GUI 库按正文补装依赖）；执行 `go build -o app .`。"
    }
    StackFamily.RUST ->
        "前提：Rust 工具链（rustup）及平台构建依赖（Linux 需 X11/Wayland 开发库等）；执行 `cargo build --release`。"
    StackFamily.FLUTTER ->
        "前提：Flutter SDK 与平台工具链（Windows：Visual Studio C++ 工具链；macOS：Xcode；Linux：clang/cmake/ninja/gtk3）；按目标 OS 执行 `flutter build windows` / `flutter build macos` / `flutter build linux`。"
    StackFamily.DART ->
        "前提：Dart SDK；执行 `dart compile exe bin/main.dart -o app`（GUI 依赖按正文安装）。"
    StackFamily.COMPOSE ->
        "前提：JDK 21 与 Gradle；本地运行 `./gradlew run`，构建 `./gradlew build`，打包当前系统 `./gradlew packageDistributionForCurrentOS`。"
    StackFamily.SWIFT -> buildForStack("Swift + SwiftUI", system)
    StackFamily.ELECTRON -> buildForStack("TypeScript + Electron", system)
    StackFamily.TAURI -> buildForStack("TypeScript + Tauri", system)
    StackFamily.GENERIC ->
        "按项目实际构建脚本执行（先按 README/工程声明安装依赖，再运行其中构建命令）；本说明不臆造命令，需在目标 OS 上核对工具链。"
}

private fun customTest(stack: String, system: String): String = when (stackFamily(stack)) {
    StackFamily.DOTNET -> testForStack("C# + Avalonia", system)
    StackFamily.ELECTRON -> testForStack("TypeScript + Electron", system)
    StackFamily.TAURI -> testForStack("TypeScript + Tauri", system)
    StackFamily.SWIFT -> testForStack("Swift + SwiftUI", system)
    StackFamily.PYTHON ->
        "前提：已安装 `pytest`；执行 `pytest -q`（GUI 测试可另装 pytest-qt，非必须）。"
    StackFamily.JVM ->
        "前提：已配置 JUnit 5；执行 `mvn test`（Gradle：`./gradlew test`）。"
    StackFamily.CPP ->
        "前提：已接入 CTest/Qt Test 或 gtest；执行 `ctest --test-dir build --output-on-failure`。"
    StackFamily.GO ->
        if (stack.lowercase().contains("wails")) {
            "执行 `go test ./...`（前端测试按项目 `npm test`）。"
        } else {
            "执行 `go test ./...`。"
        }
    StackFamily.RUST ->
        "前提：Rust 工具链可用；执行 `cargo test`。"
    StackFamily.FLUTTER ->
        "前提：Flutter SDK 可用；执行 `flutter test`。"
    StackFamily.DART ->
        "执行 `dart test`。"
    StackFamily.COMPOSE ->
        "前提：已配置 kotlin.test/JUnit；执行 `./gradlew test`。"
    StackFamily.GENERIC ->
        "按项目既有测试命令执行（如工程声明的测试脚本）；如无测试，先为核心逻辑补最小可复现测试。"
}

private fun customArtifact(stack: String, system: String): String = when (stackFamily(stack)) {
    StackFamily.DOTNET -> dotnetArtifact(system)
    StackFamily.PYTHON -> pythonArtifact(system)
    StackFamily.JVM -> artifactByOs(
        system,
        windows = "`target/` 下可执行 jar（含依赖）或 `jpackage` 生成的应用镜像/`.exe`；未假设已有签名证书。",
        macOS = "`jpackage` 生成的 `.app`/`.dmg` 或可执行 jar；默认未签名，首次打开需右键或自备 Developer ID 证书，不假设已有证书。",
        linux = "`jpackage` 生成的 `.deb`/app-image 或可执行 jar（在目标 Linux 发行版核对依赖）。",
        cross = "可执行 jar 或各 OS 用 `jpackage` 生成的对应产物；macOS 默认未签名，不假设已有证书。",
    )
    StackFamily.CPP -> artifactByOs(
        system,
        windows = "`build/Release/` 下 exe（按 MFC/GTK 运行库补齐 DLL/依赖）；未假设已有签名证书。",
        macOS = "`build/` 下可执行文件或 `.app`（自行或用脚本打包 GTK 依赖）；默认未签名，首次打开需手动放行，不假设已有证书。",
        linux = "`build/` 下可执行文件（GTK/Qt 依赖由目标系统提供或打包 AppImage/deb）。",
        cross = "在各 OS 用对应 CMake 工具链构建，产物为 Windows exe、macOS 可执行文件/`.app`、Linux 可执行文件；macOS 不假设已有签名证书。",
    )
    StackFamily.GO -> {
        val key = stack.lowercase()
        when {
            key.contains("fyne") -> artifactByOs(
                system,
                windows = "`app.exe`（可再 `fyne package -os windows` 生成安装包）；未假设已有签名证书。",
                macOS = "`fyne package -os darwin` 生成 `.app`；默认未签名，首次打开需右键或自备证书，不假设已有证书。",
                linux = "`app` 可执行文件或 `fyne package -os linux` 产物。",
                cross = "在各 OS 用 `go build` 或 `fyne package -os windows|darwin|linux` 分别产出 exe、.app、Linux 可执行文件；macOS 默认未签名，不假设已有证书。",
            )
            key.contains("wails") -> artifactByOs(
                system,
                windows = "`build/bin/*.exe`；未假设已有签名证书。",
                macOS = "`build/bin/*.app`；默认未签名，首次打开需手动放行，不假设已有证书。",
                linux = "`build/bin/` 下可执行文件。",
                cross = "在各 OS 执行 `wails build`，产物在 `build/bin/`（Windows exe、macOS app、Linux 可执行文件）；macOS 默认未签名，不假设已有证书。",
            )
            else -> artifactByOs(
                system,
                windows = "`app.exe`；未假设已有签名证书。",
                macOS = "`app` 可执行文件（GUI 应用可自行打包 `.app`）；默认未签名，首次打开需手动放行，不假设已有证书。",
                linux = "`app` 可执行文件。",
                cross = "在对应 OS 执行 `go build` 生成 exe 或可执行文件；macOS 需自行打包 `.app` 且默认未签名，不假设已有证书。",
            )
        }
    }
    StackFamily.RUST -> artifactByOs(
        system,
        windows = "`target/release/*.exe`；未假设已有签名证书。",
        macOS = "`target/release/` 下可执行文件（可自组 `.app`）；默认未签名，首次打开需手动放行，不假设已有证书。",
        linux = "`target/release/` 下可执行文件（按需打包 AppImage/deb）。",
        cross = "在对应 OS 执行 `cargo build --release` 得到 exe/可执行文件；macOS 可自组 `.app` 且默认未签名，不假设已有证书。",
    )
    StackFamily.FLUTTER -> artifactByOs(
        system,
        windows = "`build/windows/x64/runner/Release/` 下 exe 与依赖目录；未假设已有签名证书。",
        macOS = "`build/macos/Build/Products/Release/*.app`；默认未签名，首次打开需右键或系统设置放行，不假设已有证书。",
        linux = "`build/linux/x64/release/bundle/` 可执行文件与依赖库。",
        cross = "在对应 OS 执行 `flutter build windows|macos|linux`，产物分别在 `build/windows/x64/runner/Release/`、`build/macos/Build/Products/Release/*.app`、`build/linux/x64/release/bundle/`；macOS 默认未签名，不假设已有证书。",
    )
    StackFamily.DART -> artifactByOs(
        system,
        windows = "`app.exe`（`dart compile exe` 产物）；未假设已有签名证书。",
        macOS = "`app` 可执行文件（GUI 可自组 `.app`）；默认未签名需手动放行，不假设已有证书。",
        linux = "`app` 可执行文件。",
        cross = "在对应 OS 执行 `dart compile exe` 生成对应可执行文件；macOS 默认未签名，不假设已有证书。",
    )
    StackFamily.COMPOSE -> artifactByOs(
        system,
        windows = "`build/compose/binaries/main/` 下 MSI/app-image（`packageMsi` 产物）；未假设已有签名证书。",
        macOS = "`build/compose/binaries/main/` 下 DMG/app 包（`packageDmg`）；默认未签名，首次打开需手动放行，不假设已有证书。",
        linux = "`build/compose/binaries/main/` 下 DEB/app-image（`packageDeb`）。",
        cross = "在各 OS 执行 `packageMsi`/`packageDmg`/`packageDeb` 生成对应安装包；macOS 产物默认未签名，不假设已有证书。",
    )
    StackFamily.SWIFT -> swiftArtifact(system)
    StackFamily.ELECTRON -> artifactForStack("TypeScript + Electron", system)
    StackFamily.TAURI -> artifactForStack("TypeScript + Tauri", system)
    StackFamily.GENERIC -> artifactByOs(
        system,
        windows = "项目构建脚本生成的 exe 或安装包；未假设已有签名证书。",
        macOS = "项目构建脚本生成的 `.app`/`.dmg`；默认未签名，首次打开需手动放行，不假设已有证书。",
        linux = "项目构建脚本生成的可执行文件或安装包。",
        cross = "按目标 OS 分别执行项目构建脚本，生成 exe、`.app`/`.dmg` 与 Linux 可执行文件/包；macOS 默认未签名，不假设已有证书。",
    )
}

private fun customStructure(stack: String): String = when (stackFamily(stack)) {
    StackFamily.DOTNET, StackFamily.SWIFT ->
        "Views/          界面窗口与控件\nViewModels/     界面状态与命令绑定\nModels/         数据模型\nServices/       业务逻辑与输入校验\nData/           本地存储与文件读写\ntests/          单元测试"
    StackFamily.PYTHON ->
        "app/ui/         主窗口、侧栏与功能视图\napp/services/   业务逻辑与输入校验\napp/data/       本地存储与文件读写\ntests/          业务与数据层单元测试"
    StackFamily.JVM ->
        "src/main/java/  界面、控制器、服务与数据层\nsrc/main/resources/ 资源配置\nsrc/test/java/  单元测试"
    StackFamily.CPP ->
        "src/ui/         窗口、控件与交互\nsrc/core/       业务规则与校验\nsrc/data/       本地存储与文件读写\ntests/          单元测试"
    StackFamily.GO ->
        "internal/ui/        界面与窗口\ninternal/service/   业务逻辑\ninternal/data/      本地存储与文件读写\ncmd/                应用入口\ntests/              单元测试"
    StackFamily.RUST ->
        "src/ui/         界面与事件\nsrc/core/       业务逻辑与校验\nsrc/data/       本地存储与文件读写\ntests/          单元测试"
    StackFamily.FLUTTER, StackFamily.DART ->
        "lib/ui/         页面与组件\nlib/services/   业务逻辑\nlib/models/     数据模型\ntest/           单元测试"
    StackFamily.COMPOSE ->
        "src/main/kotlin/     界面、状态、服务与数据层\nsrc/main/resources/  资源配置\nsrc/test/kotlin/     单元测试"
    StackFamily.ELECTRON -> structureForStack("TypeScript + Electron")
    StackFamily.TAURI -> structureForStack("TypeScript + Tauri")
    StackFamily.GENERIC ->
        "src/            界面、业务与数据分层\ntests/          核心逻辑单元测试\ndocs/           交付与运行说明"
}

private val NEGATED_SERVER_RE = Regex(
    """(?:无需|不需|不需要|免|没有|不依赖|不用|不强制)\s*(?:联网|网络|服务器|服务端|后端|数据库|数据库服务|外部服务)""",
    RegexOption.IGNORE_CASE,
)
private val SERVER_STORAGE_HINTS = listOf(
    "服务器", "服务端", "后端", "云端", "云服务", "云存储", "远程", "接口", "rest", "api", "http",
    "mysql", "postgres", "postgresql", "mongodb", "sql server", "sqlserver", "oracle", "redis", "jdbc",
)
private val LOCAL_STORAGE_HINTS = listOf(
    "本地", "local", "文件", "file", "json", "配置", "离线", "单机", "免安装", "preferences", "appdata",
)
private val EMBEDDED_DB_RE = Regex("""数据库|database|(?<![a-z])db(?![a-z])|leveldb|realm|h2""", RegexOption.IGNORE_CASE)

private fun storageGuidance(body: String): String {
    val text = body.lowercase().replace(NEGATED_SERVER_RE, " ")
    val wantsServer = SERVER_STORAGE_HINTS.any { it in text }
    val wantsSqlite = "sqlite" in text
    val wantsDb = EMBEDDED_DB_RE.containsMatchIn(text)
    val wantsLocal = LOCAL_STORAGE_HINTS.any { it in text }
    return when {
        wantsServer && wantsSqlite ->
            "服务器存储为主：桌面端通过后端 API 读写，服务端管理主数据；SQLite 仅按需做本地缓存或离线副本。"
        wantsServer ->
            "服务器存储：桌面端通过后端 REST API/接口读写，数据由服务端（如 MySQL/PostgreSQL）管理；不强制本地数据库，仅按需缓存。"
        wantsSqlite ->
            "SQLite 本地单文件数据库（免安装服务），适合本机结构化数据与离线查询。"
        wantsDb ->
            "需求提到数据库但未指定类型：可优先轻量 SQLite 单文件；无需结构化查询时本地文件也可，不强制引入数据库。"
        wantsLocal ->
            "本地存储：使用本地文件（JSON/配置目录）保存数据，不强制引入数据库。"
        else ->
            "未明确存储要求：默认本地文件（JSON/配置目录）保存，不强制引入数据库。"
    }
}
