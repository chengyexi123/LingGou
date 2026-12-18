import { Platform } from '@prisma/client';

export const DEFAULT_PAGE_SKILL_SLUG = 'material-design-3';
export const STRINGERS_PAGE_SKILL_SLUG = 'stringers-ios';

export interface BuiltinPageSkillSeed {
  slug: string;
  name: string;
  platform: Platform;
  sourceRef: string;
  sourceBadge: string;
  targetUrl: string;
  installCmd: string;
  isFeatured: boolean;
  summary: string;
  triggersJson: string[];
  rulesJson: string[];
  antiPatternsJson: string[];
  skillMarkdown: string;
}

export interface PageSkillRecordLike {
  id: number;
  slug: string;
  name: string;
  platform: Platform;
  sourceRef: string;
  sourceBadge: string;
  targetUrl: string;
  installCmd: string;
  isFeatured: boolean;
  summary: string;
  triggersJson: unknown;
  rulesJson: unknown;
  antiPatternsJson: unknown;
  skillMarkdown: string;
  isCustom: boolean;
}

export interface PageSkillDto {
  id: number;
  slug: string;
  name: string;
  platform: Platform;
  sourceRef: string;
  sourceBadge: string;
  targetUrl: string;
  installCmd: string;
  isFeatured: boolean;
  summary: string;
  triggers: string[];
  rules: string[];
  antiPatterns: string[];
  skillMarkdown: string;
  isCustom: boolean;
}

export interface PageSkillSeedRepo {
  findUnique(args: {
    where: { slug: string };
  }): PromiseLike<{ id: number; slug: string; isCustom: boolean } | null>;
  create(args: { data: BuiltinPageSkillSeed & { isCustom: boolean } }): PromiseLike<unknown>;
  update(args: {
    where: { id: number };
    data: Omit<BuiltinPageSkillSeed, 'slug'>;
  }): PromiseLike<unknown>;
}

export const MATERIAL_DESIGN_3_SKILL: BuiltinPageSkillSeed = {
  slug: DEFAULT_PAGE_SKILL_SLUG,
  name: 'Google Material Design 3',
  platform: Platform.ANDROID,
  sourceRef: '灵构整理 · developer.android.com',
  sourceBadge: '灵构整理',
  targetUrl: 'https://developer.android.com/develop/ui/compose/designsystems/material3',
  installCmd: '',
  isFeatured: true,
  summary:
    '灵构参考 Google Material Design 3 与 Material 3 Expressive 公开指南整理的内置设计规范（非官方发布 Skill）：覆盖语义色角色、色调表面层次、大圆角组件与色调选中底板、突出无衬线字阶、七类交互态与克制转场；支持 Android 12+ 可选动态色与静态明暗回退，不读取系统壁纸。',
  triggersJson: [
    '默认推荐',
    'Material 3 Expressive',
    'Android / Compose 通用界面',
    '表单列表与工作台',
    '自适应与无障碍',
    '无障碍对比度',
    '灵构整理',
  ],
  rulesJson: [
    '语义色分层：统一使用 primary / onPrimary / secondaryContainer / surfaceContainer / outlineVariant 等语义色角色区分画布、容器与前景，避免硬编码固定色值',
    '字阶与形状秩序：按 MaterialTheme.typography 字阶区分标题、正文与辅助标签，并通过 Shapes 阶梯保持卡片、按钮、输入框圆角比例一致',
    '完整状态反馈：为交互控件明确默认、按压、聚焦、选中与禁用五种状态，结合状态层（State Layer）透明度与轮廓变化表达反馈',
    '动态色与静态回退：支持 Android 12+ Dynamic Color 时必须同时提供完整的品牌静态浅/深色 ColorScheme，确保低版本或关闭态稳定回退',
    '触点与对比度底线：可点击目标热区不小于 48dp × 48dp，正文与背景对比度不低于 4.5:1，大号标题与关键图标不低于 3:1',
    'Expressive 色调选中底板：选中项、筛选芯片与选中行使用 secondaryContainer / onSecondaryContainer 色调选中底板区分，不整行高饱和填充，并以 surface / surfaceContainerLowest~Highest 表面层级与 outlineVariant 细描边组织内容',
    'Expressive 字阶与形状阶梯：display 约 30sp、headline 22–24sp、title 16–17sp、body 14–15sp、caption 12sp；标题 600–700 字重、正文 400、辅助 500、行高 1.4–1.5；主按钮 20–24dp、内容卡片 18–24dp、输入框 14–16dp、芯片 12–14dp、弹窗与底部抽屉 28dp 大圆角（小于 iOS 全胶囊），统一由 MaterialTheme.shapes 管理',
    '七类交互态与提交反馈：覆盖默认、按压（8%–12% 状态层叠加）、聚焦、选中、禁用、错误、加载七类状态；提交中显示进度并阻断重复点击，错误在字段下方就地中文说明',
    '有节制的转场：页面切换使用 fade-through 或共享轴 200–300ms，按压、展开与选中切换使用 150–250ms 缓动或低回弹弹簧；遵循系统「减弱动态效果」降级为即时切换或短淡入淡出，不播放夸张弹跳',
    '自适应布局：Compact < 600dp 使用底部导航栏，Medium 600–840dp 切换侧边导航轨，Expanded >= 840dp 使用常驻导航与列表-详情双栏；旋转、折叠与横竖屏切换保留滚动位置和输入状态',
  ],
  antiPatternsJson: [
    '禁止绕过 MaterialTheme.colorScheme 硬编码纯黑/纯白或高饱和色，导致深浅色切换后文字不可读',
    '禁止在同一页面混用随意字号与杂乱圆角半径，破坏信息层级与容器归属感',
    '禁止仅靠文字颜色变化表达选中或禁用状态，缺少状态层、图标或清晰边框反馈',
    '禁止省略动态色低版本静态回退色板，或将高频按钮触控热区压缩到小于 48dp',
    '禁止把 Material 2 旧组件与 Material 3 组件混排，或在同级卡片里混用多套圆角与厚重阴影',
    '禁止仅实现默认态而缺少禁用、校验错误、空态、提交中与加载反馈，导致用户反复误点',
    '禁止窄屏横向压缩多列造成文字截断与触点过小，或依赖动态色却不配置完整静态 Light/Dark 回退',
    '禁止在 Material 页面套用 iOS 液态玻璃悬浮胶囊或半透明模糊浮层，正文卡片与表单只使用实体色调表面与清晰描边',
    '禁止声称本 Skill 是 Google 官方完整插件、已读取用户系统壁纸或自动从壁纸取色',
  ],
  skillMarkdown: `---
name: material-design-3
description: 灵构基于 Google Material Design 3 与 Material 3 Expressive 公开指南整理的默认设计规范（非官方发布 Skill），适用于 Android Jetpack Compose 与通用移动端界面实现及审查。
---

# Google Material Design 3 · Expressive（灵构整理 · 默认规范）

> 来源说明：本规范由灵构依据公开文档 \`https://developer.android.com/develop/ui/compose/designsystems/material3\` 与 Material 3 Expressive 公开方向原创整理，非 Google 官方发布 Skill，不提供伪造 CLI 安装命令，也不读取系统壁纸。

## 规范定位与适用范围
- Android Jetpack Compose 常规业务页面、表单、列表、详情与工作台；作为新建作品默认的 Android 设计基线。
- 是灵构整理的内置 Skill，不是 Google 官方发布的完整插件包，也不读取系统壁纸或声称自动从壁纸取色；默认主题使用可维护的静态语义色板，并预留 Android 12+ 动态色开关。

## 1. 调色语义与表面层次
- 通过 \`MaterialTheme.colorScheme\` 的 \`primary\` / \`onPrimary\`、\`secondaryContainer\` / \`onSecondaryContainer\`、\`tertiary\`、\`surface\`、\`surfaceContainerLowest\` 至 \`surfaceContainerHighest\`、\`onSurface\` / \`onSurfaceVariant\`、\`outlineVariant\` 组织视觉层级，避免在页面组件中散落硬编码色值。
- 选中项、筛选芯片与选中行使用 \`secondaryContainer\` 色调选中底板区分，不整行高饱和填充；书架等阅读场景允许保留暖色书封插图，但界面底色与文字仍遵循 Material 语义表面，不默认套用米黄纸底或旧式衬线标题。
- 错误、删除警告与校验失败统一使用 \`error\` / \`onError\` / \`errorContainer\`，避免与品牌主色混淆；背景与卡片以明度阶梯和 \`outlineVariant\` 细描边表达层次，不依赖厚重投影。

## 2. 字阶、字重与形状阶梯
- 字号参考：\`display\` 约 30sp、\`headlineSmall\` 22–24sp、\`title\` 16–17sp、\`body\` 14–15sp、\`label\` / \`caption\` 12–14sp；标题 600–700 字重，正文 400，辅助 500，行高 1.4–1.5，通过 \`MaterialTheme.typography\` 统一注入。
- 默认使用无装饰黑体字族，不把旧预设的纸张字体强加给 Material，并保持页面主标题与分组标题的清晰尺度差。
- 形状采用 Expressive 大圆角阶梯：主按钮 20–24dp（小于 iOS 全胶囊半径）、内容卡片 18–24dp、输入框 14–16dp、芯片 12–14dp、弹窗与底部抽屉 28dp；通过 \`MaterialTheme.shapes\` 统一管理，不混用多套圆角。

## 3. 组件、交互态与职责边界
- 导航使用底部活动指示器标签栏（选中项带胶囊指示器与图标），主操作使用大圆角实心按钮，输入使用描边浮动标签输入框，列表与卡片使用实体色调表面。
- 按钮、输入框、列表项、开关与筛选芯片覆盖正常、按压（8%–12% 状态层叠加）、聚焦、选中、禁用、错误、加载七类交互态；提交中显示进度并阻断重复点击，错误在字段下方就地中文说明。
- 液态玻璃与半透明模糊仅属于 Stringers · iOS Skill；Material 页面只使用实体表面、色调选中底板与清晰描边，不混入玻璃悬浮胶囊或模糊浮层。

## 4. 有节制的转场
- 页面切换使用 fade-through 或共享轴转场 200–300ms，按压、展开与选中切换使用 150–250ms 缓动或低回弹弹簧；只动画透明度、缩放与位置，避免夸张弹跳。
- 系统开启「减弱动态效果」时降级为即时切换或 100ms 内淡入淡出，并保留完整状态反馈。

## 5. 动态色可选与静态色回退
- Android 12 及以上可按需启用 \`dynamicLightColorScheme\` / \`dynamicDarkColorScheme\` 生成动态色；低版本、用户关闭动态色、自定义品牌模式与离线预览必须回退到完整的静态 Light/Dark \`ColorScheme\`。
- 静态回退须同时定义明暗两套 \`surface\` 层级、\`onSurface\` 文字、\`primary\` 与 \`error\`，确保对比度与层级一致；不声称已读取系统壁纸，也不把动态色作为唯一配色来源。

## 6. 自适应与可访问性验收
- 依据窗口宽度分级：Compact < 600dp 使用底部导航栏，Medium 600–840dp 切换侧边导航轨，Expanded >= 840dp 使用常驻导航与列表-详情双栏；旋转与折叠时保留滚动位置与输入状态。
- 所有可点击图标、标签与列表行最小触控区达到 48dp × 48dp，相邻操作至少 8dp 间距；正文与背景对比度 >= 4.5:1，大号标题与关键状态图标 >= 3:1，支持系统字体缩放与长标题换行不遮挡。

## 反模式清单
- 禁止绕过 \`MaterialTheme.colorScheme\` 硬编码与表面色脱节的前景色或背景色，导致深浅色切换后文字不可读。
- 禁止把 Material 2 旧组件与 Material 3 组件混排，或在同级卡片里混用多套圆角与厚重阴影。
- 禁止仅靠文字颜色变化表达选中、禁用或校验错误，缺少状态层、图标或清晰边框反馈。
- 禁止依赖动态色却未配置静态回退色板，或将高频按钮触控热区压缩到 48dp 以下。
- 禁止在 Material 页面套用 iOS 液态玻璃悬浮胶囊或模糊浮层，或声称本 Skill 是 Google 官方完整插件、已读取用户系统壁纸取色。
`,
};

export const STRINGERS_IOS_SKILL: BuiltinPageSkillSeed = {
  slug: STRINGERS_PAGE_SKILL_SLUG,
  name: 'Stringers · iOS 液态玻璃',
  platform: Platform.ANDROID,
  sourceRef: '灵构整理 · stringers.io',
  sourceBadge: '灵构整理',
  targetUrl: 'https://stringers.io/',
  installCmd: '',
  isFeatured: true,
  summary:
    '灵构参考 Stringers 公开界面风格整理的 iOS 液态玻璃规范（非官方发布 Skill），限定液态玻璃仅用于导航浮层，搭配深色正文、悬浮胶囊、滑动分段、按压反馈与降低透明度降级。',
  triggersJson: [
    '液态玻璃导航',
    '深色正文信息流',
    '悬浮胶囊底栏',
    '滑动分段控件',
    '灵构整理',
  ],
  rulesJson: [
    '液态玻璃仅导航使用：半透明模糊与细高光描边只用于顶部导航、悬浮底栏、分段控制条和浮动操作胶囊，正文卡片与表单一律保持不透明实底',
    '深色正文阅读优先：主内容区采用低眩光深色画布与高对比浅色文字，突出核心信息与层次呼吸感，避免大面积刺眼亮块',
    '悬浮胶囊导航：底部导航栏与浮动工具条采用独立全圆角悬浮胶囊，保留底部安全区边距，允许滚动内容自然从胶囊下方穿过',
    '滑动分段切换：同类视图与筛选切换采用胶囊滑动分段器，选中滑块平滑位移过渡，并与外层胶囊维持同心圆角',
    '清晰按压反馈：胶囊按钮、导航项与分段标签在按下时呈现轻微缩放与高光/亮度反馈，松手后自然回弹',
    '降低透明度降级：响应系统「降低透明度」设置或低性能模式，将半透明玻璃回退为高不透明纯色胶囊并加强细边框与文字对比度',
  ],
  antiPatternsJson: [
    '禁止把正文卡片、长文本阅读区或密集输入表单做成多层透明毛玻璃，导致背景干扰文字阅读',
    '禁止在未做对比度控制的深色或复杂背景上叠加低对比半透明文字',
    '禁止悬浮胶囊贴死屏幕边缘、缺少按压反馈，或让滑动分段器滑块生硬跳变、圆角不匹配',
    '禁止在开启系统「降低透明度」设置时仍强制高透模糊，导致导航标签模糊难辨',
  ],
  skillMarkdown: `---
name: stringers-ios
description: 灵构参考 Stringers 公开设计语言整理的 iOS 液态玻璃规范（非官方发布 Skill），约定液态玻璃仅用于导航层并与深色正文清晰分离。
---

# Stringers · iOS 液态玻璃（灵构整理）

> 来源说明：本规范由灵构参考 \`https://stringers.io/\` 公开风格原创整理，非官方发布 Skill，不提供伪造 CLI 安装命令。

## 适用场景
- 以深色正文阅读、内容浏览或沉浸工作台为主，配合悬浮玻璃导航的移动端应用
- 需要悬浮胶囊底栏、滑动分段器与细腻按压手感的展示型作品

## 核心设计规则
1. **液态玻璃仅导航使用**：半透明模糊与微高光描边严格限定在顶栏、悬浮底栏与浮动操作胶囊；正文内容卡片与表单保持清晰实底。
2. **深色正文画布**：内容流使用低眩光深色底板与高对比文字排版，确保长时间阅读清晰舒适。
3. **悬浮胶囊导航**：底栏与浮层工具条采用独立悬浮胶囊，留足底部安全区边距并允许列表滚动穿过。
4. **滑动分段控件**：多视图切换优先使用胶囊滑动分段器，滑块平滑移动且与外容器保持同心圆角。
5. **按压反馈**：导航项与胶囊按钮按下时提供轻度缩放与高光响应，释放后流畅回弹。
6. **降低透明度降级**：开启系统「降低透明度」或性能降级时，自动切换为高不透明实色表面并强化边框与文字对比。

## 反模式清单
- 禁止全屏正文卡片滥用透明毛玻璃叠加模糊，破坏文本清晰度
- 禁止悬浮胶囊与滑动分段器出现圆角错位、无过渡动效或缺少按压反馈
- 禁止忽略降低透明度无障碍偏好，导致高透导航标签不可读
`,
};

export const BUILTIN_DESIGN_SYSTEM_SKILLS: readonly BuiltinPageSkillSeed[] = [
  MATERIAL_DESIGN_3_SKILL,
  STRINGERS_IOS_SKILL,
];

function builtinPriority(slug: string): number {
  if (slug === DEFAULT_PAGE_SKILL_SLUG) return 0;
  if (slug === STRINGERS_PAGE_SKILL_SLUG) return 1;
  return 2;
}

export function sortPageSkills<
  T extends { slug: string; isFeatured?: boolean; isCustom?: boolean; id: number },
>(skills: readonly T[]): T[] {
  return [...skills].sort((a, b) => {
    const rankDiff = builtinPriority(a.slug) - builtinPriority(b.slug);
    if (rankDiff !== 0) return rankDiff;

    const featuredDiff = Number(Boolean(b.isFeatured)) - Number(Boolean(a.isFeatured));
    if (featuredDiff !== 0) return featuredDiff;

    const customDiff = Number(Boolean(b.isCustom)) - Number(Boolean(a.isCustom));
    if (customDiff !== 0) return customDiff;

    return a.id - b.id;
  });
}

export function formatPageSkill(s: PageSkillRecordLike): PageSkillDto {
  return {
    id: s.id,
    slug: s.slug,
    name: s.name,
    platform: s.platform,
    sourceRef: s.sourceRef,
    sourceBadge: s.sourceBadge,
    targetUrl: s.targetUrl,
    installCmd: s.installCmd,
    isFeatured: s.isFeatured,
    summary: s.summary,
    triggers: Array.isArray(s.triggersJson) ? s.triggersJson.map(String) : [],
    rules: Array.isArray(s.rulesJson) ? s.rulesJson.map(String) : [],
    antiPatterns: Array.isArray(s.antiPatternsJson) ? s.antiPatternsJson.map(String) : [],
    skillMarkdown: s.skillMarkdown,
    isCustom: s.isCustom,
  };
}

export function resolveEffectivePageSkill<T, D = T>(
  explicitSkill: T | null | undefined,
  defaultSkill: D | null | undefined,
): T | D | null {
  return explicitSkill ?? defaultSkill ?? null;
}

export interface SyncPageSkillResult {
  created: string[];
  updated: string[];
  skippedCustom: string[];
}

export async function syncBuiltInPageSkills(
  repo: PageSkillSeedRepo,
  seeds: readonly BuiltinPageSkillSeed[],
): Promise<SyncPageSkillResult> {
  const result: SyncPageSkillResult = {
    created: [],
    updated: [],
    skippedCustom: [],
  };

  for (const sk of seeds) {
    const existing = await repo.findUnique({ where: { slug: sk.slug } });
    if (!existing) {
      await repo.create({ data: { ...sk, isCustom: false } });
      result.created.push(sk.slug);
      continue;
    }

    if (existing.isCustom) {
      result.skippedCustom.push(sk.slug);
      continue;
    }

    const { slug: _slug, ...updatable } = sk;
    await repo.update({
      where: { id: existing.id },
      data: updatable,
    });
    result.updated.push(sk.slug);
  }

  return result;
}
