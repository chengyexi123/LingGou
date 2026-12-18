import fs from 'node:fs';
import path from 'node:path';
import { CollabMode, DurationTag, Platform, TaskPriority, AssigneeType } from '@prisma/client';
import { env } from '../config/env';

export interface AiBreakdownResult {
  layoutSkeleton: string;
  recommendedComponents: string[];
  courseAdaptation: string;
  extractedPalette: string[];
}

export interface AiThemeProposal {
  title: string;
  subtitle: string;
  platform: Platform;
  durationTag: DurationTag;
  highlights: string[];
  pitfalls: string;
  comparison?: string;
}

export interface AiPlannedTask {
  title: string;
  priority: TaskPriority;
  assigneeType: AssigneeType;
  assigneeLabel: string;
  agentBrief?: string;
}

export interface AiDistilledSkill {
  name: string;
  slug: string;
  summary: string;
  triggers: string[];
  rules: string[];
  antiPatterns: string[];
  skillMarkdown: string;
}

export interface AiRuntimeConfig {
  baseUrl?: string;
  apiKey?: string;
  textModel?: string;
  visionModel?: string;
}

export function normalizeAiBaseUrl(raw: string): string {
  return raw
    .trim()
    .replace(/\/+$/, '')
    .replace(/\/chat\/completions$/i, '')
    .replace(/\/models$/i, '')
    .replace(/\/+$/, '');
}

function readHeader(
  headers: Record<string, string | string[] | undefined>,
  name: string,
): string | undefined {
  const val = headers[name] ?? headers[name.toLowerCase()];
  if (Array.isArray(val)) return val[0]?.trim() || undefined;
  return typeof val === 'string' && val.trim() ? val.trim() : undefined;
}

export function extractAiConfigFromHeaders(
  headers: Record<string, string | string[] | undefined>,
): AiRuntimeConfig {
  return {
    baseUrl: readHeader(headers, 'x-ai-base-url'),
    apiKey: readHeader(headers, 'x-ai-api-key'),
    textModel: readHeader(headers, 'x-ai-model'),
    visionModel: readHeader(headers, 'x-ai-vision-model'),
  };
}

function isLocalAiEndpoint(baseUrl: string): boolean {
  return /^https?:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:\d+)?/i.test(baseUrl);
}

async function callOpenAiJson<T>(
  model: string,
  messages: Array<{ role: 'system' | 'user'; content: unknown }>,
  override?: AiRuntimeConfig,
): Promise<T | null> {
  const cleanBase = normalizeAiBaseUrl(override?.baseUrl?.trim() || env.aiBaseUrl);
  const apiKey = override?.apiKey?.trim() || env.aiApiKey;
  if (!cleanBase || (!apiKey && !isLocalAiEndpoint(cleanBase))) return null;

  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 25000);
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (apiKey) {
      headers.Authorization = `Bearer ${apiKey}`;
    }
    const resp = await fetch(`${cleanBase}/chat/completions`, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        model,
        temperature: 0.4,
        response_format: { type: 'json_object' },
        messages,
      }),
      signal: controller.signal,
    });
    clearTimeout(timer);

    if (!resp.ok) {
      console.warn('AI API non-200:', resp.status, await resp.text());
      return null;
    }

    const data = (await resp.json()) as {
      choices?: Array<{ message?: { content?: string } }>;
    };
    const raw = data.choices?.[0]?.message?.content?.trim();
    if (!raw) return null;

    const cleaned = raw.replace(/^```json\s*/i, '').replace(/```$/i, '').trim();
    return JSON.parse(cleaned) as T;
  } catch (err) {
    console.warn('AI API fallback triggered:', (err as Error).message);
    return null;
  }
}

function readRasterBase64IfPossible(imageUrl: string): { mime: string; b64: string } | null {
  try {
    const rel = imageUrl.replace(/^\/+/, '');
    const full = path.resolve(process.cwd(), rel);
    if (!fs.existsSync(full)) return null;
    const ext = path.extname(full).toLowerCase();
    const mimeMap: Record<string, string> = {
      '.png': 'image/png',
      '.jpg': 'image/jpeg',
      '.jpeg': 'image/jpeg',
      '.webp': 'image/webp',
    };
    const mime = mimeMap[ext];
    if (!mime) return null; // SVGs are passed via metadata fallback/text prompt
    const b64 = fs.readFileSync(full).toString('base64');
    return { mime, b64 };
  } catch {
    return null;
  }
}

export async function testAiConnection(config: AiRuntimeConfig): Promise<{
  ok: boolean;
  latencyMs: number;
  models: string[];
  message: string;
  endpoint: string;
}> {
  const cleanBase = normalizeAiBaseUrl(config.baseUrl?.trim() || env.aiBaseUrl);
  const apiKey = config.apiKey?.trim() || env.aiApiKey;
  const fallbackModel = config.textModel?.trim() || env.aiTextModel;

  if (!cleanBase) {
    return { ok: false, latencyMs: 0, models: [], message: '请填写有效的 API Base URL', endpoint: '' };
  }
  if (!apiKey && !isLocalAiEndpoint(cleanBase)) {
    return {
      ok: false,
      latencyMs: 0,
      models: [],
      message: '请填写 API Key（仅 localhost / 10.0.2.2 本地服务可留空）',
      endpoint: cleanBase,
    };
  }

  const start = Date.now();
  const headers: Record<string, string> = {};
  if (apiKey) headers.Authorization = `Bearer ${apiKey}`;

  try {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 12000);
    const resp = await fetch(`${cleanBase}/models`, { headers, signal: controller.signal });
    clearTimeout(timer);
    const latencyMs = Date.now() - start;

    if (resp.ok) {
      const json = (await resp.json().catch(() => ({}))) as {
        data?: Array<{ id?: string }>;
      };
      const models = Array.isArray(json.data)
        ? json.data.map((m) => String(m.id || '')).filter(Boolean).slice(0, 60)
        : [];
      return {
        ok: true,
        latencyMs,
        models,
        message: models.length > 0 ? `连接成功，已拉取 ${models.length} 个模型` : '连接成功，接口鉴权通过',
        endpoint: cleanBase,
      };
    }

    if (resp.status === 404 || resp.status === 405 || resp.status === 501) {
      const chatCtrl = new AbortController();
      const chatTimer = setTimeout(() => chatCtrl.abort(), 12000);
      const chatResp = await fetch(`${cleanBase}/chat/completions`, {
        method: 'POST',
        headers: { ...headers, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          model: fallbackModel,
          max_tokens: 8,
          messages: [{ role: 'user', content: 'ping' }],
        }),
        signal: chatCtrl.signal,
      });
      clearTimeout(chatTimer);
      const chatLatency = Date.now() - start;
      if (chatResp.ok) {
        return {
          ok: true,
          latencyMs: chatLatency,
          models: [fallbackModel],
          message: '接口连通正常（该中转不支持拉取列表，已通过对话探活）',
          endpoint: cleanBase,
        };
      }
      const errText = (await chatResp.text().catch(() => '')).slice(0, 140);
      return {
        ok: false,
        latencyMs: chatLatency,
        models: [],
        message: `HTTP ${chatResp.status}: ${errText || '探活请求失败'}`,
        endpoint: cleanBase,
      };
    }

    const errText = (await resp.text().catch(() => '')).slice(0, 140);
    return {
      ok: false,
      latencyMs,
      models: [],
      message: `HTTP ${resp.status}: ${errText || '鉴权或地址异常'}`,
      endpoint: cleanBase,
    };
  } catch (err) {
    return {
      ok: false,
      latencyMs: Date.now() - start,
      models: [],
      message: `网络异常：${(err as Error).message}`,
      endpoint: cleanBase,
    };
  }
}

export async function analyzeUiExample(
  example: {
    title: string;
    platform: Platform;
    techStack: string;
    coverImageUrl: string;
    paletteJson: unknown;
  },
  aiConfig?: AiRuntimeConfig,
): Promise<{ mode: 'live' | 'fallback'; result: AiBreakdownResult }> {
  const palette = Array.isArray(example.paletteJson)
    ? example.paletteJson.map(String)
    : ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'];

  const raster = readRasterBase64IfPossible(example.coverImageUrl);
  const promptText = `你是一位资深移动端与前端 UI 架构师。请分析这份学生项目 UI 参考图（标题：${example.title}，平台：${example.platform}，技术栈：${example.techStack}，已知色板：${palette.join(',')}）。
严格返回 JSON 对象：
{
  "layoutSkeleton": "一句话说明页面分层与布局骨架",
  "recommendedComponents": ["组件1", "组件2", "组件3", "组件4"],
  "courseAdaptation": "针对高校课程设计的精简与落地建议（不超过60字）",
  "extractedPalette": ["#HEX1", "#HEX2", "#HEX3", "#HEX4"]
}`;

  const userContent = raster
    ? [
        { type: 'text', text: promptText },
        { type: 'image_url', image_url: { url: `data:${raster.mime};base64,${raster.b64}` } },
      ]
    : promptText;

  const model = raster
    ? aiConfig?.visionModel?.trim() || aiConfig?.textModel?.trim() || env.aiVisionModel
    : aiConfig?.textModel?.trim() || env.aiTextModel;

  const live = await callOpenAiJson<AiBreakdownResult>(
    model,
    [
      { role: 'system', content: 'Always output strict valid JSON only.' },
      { role: 'user', content: userContent },
    ],
    aiConfig,
  );

  if (live && live.layoutSkeleton && Array.isArray(live.recommendedComponents)) {
    return { mode: 'live', result: live };
  }

  const stackComponents =
    example.platform === Platform.ANDROID
      ? ['Jetpack Compose', 'Haze Liquid Glass', 'LazyVerticalStaggeredGrid', 'Navigation Compose']
      : example.platform === Platform.WEB
        ? ['Vue 3 / React', 'Tailwind CSS', 'ECharts / Chart.js', 'REST API 响应式看板']
        : ['JavaFX 21', 'FlatLaf 现代皮肤', 'Spring Boot 后端', 'SQLite / MySQL 持久化'];

  return {
    mode: 'fallback',
    result: {
      layoutSkeleton: `顶部轻量筛选栏 + ${example.platform === Platform.ANDROID ? '26dp 暖白卡片流 + 悬浮液态玻璃底栏' : '侧边导航 + 响应式指标卡片栅格'}`,
      recommendedComponents: stackComponents,
      courseAdaptation: `建议优先复刻「${example.title}」的视觉骨架与 4 色系统，后台数据先用清晰 JSON 模拟，确保 1 周内稳妥演示。`,
      extractedPalette: palette.slice(0, 4),
    },
  };
}

export async function remixThemes(
  input: {
    baseTitle?: string;
    platform: Platform;
    durationTag: DurationTag;
    keywords: string;
    alternate?: boolean;
  },
  aiConfig?: AiRuntimeConfig,
): Promise<{ mode: 'live' | 'fallback'; proposals: AiThemeProposal[] }> {
  const prompt = `你是帮助大学生做软件课设的产品设计师。把关键词中用 × 分开的素材融合为 3 个产品构想，分别围绕个人习惯、同伴互动和数据发现。每个构想都要说明谁、在什么场景、完成什么操作、得到什么反馈。明确每种素材影响的功能或视觉设计，避免只拼接标题。若关键词以“反向：”开头，三个方案分别尝试删除默认步骤、反转目标、交换角色，并在简介中写清被改变的假设。每个方向只保留工期内可演示的功能，禁止编造用户调研数据。同时为每个方案补充 comparison，用中文短句具体对比同组其他方案，指出当前工期下的独有收益与代价，避免杜撰调研数字。
${input.alternate ? '这一轮从时间限制、角色互换、叙事体验三个角度重新构思。' : ''}
输入约束：平台=${input.platform}，工期=${input.durationTag}，关键词=${input.keywords || '校园效率与可视化'}，参考原题=${input.baseTitle || '无'}。
严格返回 JSON：
{
  "proposals": [
    {
      "title": "项目标题（12字以内）",
      "subtitle": "一句话场景与核心操作",
      "platform": "${input.platform}",
      "durationTag": "${input.durationTag}",
      "highlights": ["入口功能", "核心交互", "可见结果"],
      "pitfalls": "一句话防写崩避坑建议",
      "comparison": "对比同组其他方案，当前工期下的独有收益与代价"
    }
  ]
}`;

  const live = await callOpenAiJson<{ proposals: AiThemeProposal[] }>(
    aiConfig?.textModel?.trim() || env.aiTextModel,
    [
      { role: 'system', content: 'Output strict JSON only.' },
      { role: 'user', content: prompt },
    ],
    aiConfig,
  );

  if (Array.isArray(live?.proposals)) {
    const proposals = live.proposals.filter(p =>
      typeof p?.title === 'string' && p.title.trim() && typeof p.subtitle === 'string' && p.subtitle.trim()
      && Array.isArray(p.highlights) && p.highlights.every(h => typeof h === 'string')
      && typeof p.pitfalls === 'string'
    ).slice(0, 3).map(p => ({
      ...p,
      title: p.title.slice(0, 100),
      platform: input.platform,
      durationTag: input.durationTag,
      comparison: typeof p.comparison === 'string' ? p.comparison.trim().slice(0, 120) : '',
    }));
    if (proposals.length) return { mode: 'live', proposals };
  }

  const reverse = input.keywords.startsWith('反向：');
  const [topic = '校园生活', ...parts] = input.keywords.replace(/^反向：/, '').split(' × ').filter(Boolean);
  const style = parts.join('、') || '手绘贴纸';
  const proposal = (name: string, subtitle: string, ...highlights: string[]): AiThemeProposal => ({
    title: Array.from(topic).slice(0, 9).join('') + ' · ' + name,
    subtitle, highlights, platform: input.platform, durationTag: input.durationTag,
    pitfalls: '先用示例数据验证一条完整操作路径，暂不接入第三方服务。',
  });
  const proposals = input.alternate && reverse ? [
    proposal('延时胶囊', `把「${topic}」的即时反馈变成以${style}为灵感的未来回信。`, '写下判断', '选择日期', '对比想法'),
    proposal('失误博物馆', `只收录「${topic}」中的失败，用${style}设计展签。`, '记录失误', '补充办法', '生成避坑卡'),
    proposal('留白日历', `围绕「${topic}」奖励休息，把留白日变成${style}主题插画。`, '设定节奏', '标记休息日', '回顾感受'),
  ] : input.alternate ? [
    proposal('灵感剧场', `把「${topic}」变成情境卡，用${style}讲述小故事。`, '抽取情境', '撰写开场', '整理故事集'),
    proposal('时光标本', `收集「${topic}」的日常细节，用${style}拼成时间轴。`, '拍照留档', '标记瞬间', '对比变化'),
    proposal('交换手册', `把「${topic}」小技巧做成${style}风格的手册。`, '填写步骤', '卡片排版', '导出分享'),
  ] : reverse ? [
    proposal('不用打卡', `取消填表。学生每完成一次「${topic}」相关活动就点亮一格，以${style}为灵感生成画面。`, '选图案', '轻触点亮', '回看成长过程'),
    proposal('少做清单', `把多做变成少做。围绕「${topic}」记录省去的麻烦，用${style}设计减负卡。`, '记录麻烦事', '选择替代方法', '统计节约时间'),
    proposal('新手教练', `让新手用${style}为「${topic}」出题，熟练者作答，再复盘盲点。`, '新手出题', '轮流作答', '整理易错点'),
  ] : [
    proposal('成长岛', `学生完成「${topic}」小挑战，解锁以${style}为主题的岛屿拼图。`, '设置挑战', '解锁拼图', '回放变化'),
    proposal('接力卡', `同学轮流补充「${topic}」点子，以${style}为灵感设计卡片。`, '抽取问题', '轮流补充', '生成小组提案'),
    proposal('发现地图', `学生为「${topic}」记录时间地点，将${style}转为地图标记。`, '点选位置', '记录事件', '按时段筛选分布'),
  ];
  return { mode: 'fallback', proposals };
}

export async function distillUiSkill(
  example: {
    title: string;
    platform: Platform;
    techStack: string;
    coverImageUrl: string;
    paletteJson: unknown;
  },
  aiConfig?: AiRuntimeConfig,
): Promise<{ mode: 'live' | 'fallback'; result: AiDistilledSkill }> {
  const palette = Array.isArray(example.paletteJson)
    ? example.paletteJson.map(String)
    : ['#2ED39A', '#0E1013', '#F3F5F8', '#20242C'];
  const raster = readRasterBase64IfPossible(example.coverImageUrl);

  const promptText = `你是一位资深 UI 系统设计师，擅长把优秀界面反向提炼成 Claude Code / Codex / Cursor 通用的页面 Skill（SKILL.md）。
请根据这份 UI 参考图（标题：${example.title}，平台：${example.platform}，技术栈：${example.techStack}，色板：${palette.join(', ')}）提炼一份可直接复用给编程 Agent 的页面 Skill。
严格返回 JSON：
{
  "name": "简短专业 Skill 名称（20字内）",
  "slug": "kebab-case-slug",
  "summary": "一句话说明核心美学风格与适用场景（不超过60字）",
  "triggers": ["触发词1", "触发词2", "触发词3"],
  "rules": ["硬性视觉/布局规范1", "规范2", "规范3"],
  "antiPatterns": ["严禁踩坑红线1", "红线2"],
  "skillMarkdown": "完整标准 SKILL.md 正文（含 --- name/description --- YAML Frontmatter）"
}`;

  const userContent = raster
    ? [
        { type: 'text', text: promptText },
        { type: 'image_url', image_url: { url: `data:${raster.mime};base64,${raster.b64}` } },
      ]
    : promptText;

  const model = raster
    ? aiConfig?.visionModel?.trim() || aiConfig?.textModel?.trim() || env.aiVisionModel
    : aiConfig?.textModel?.trim() || env.aiTextModel;

  const live = await callOpenAiJson<AiDistilledSkill>(
    model,
    [
      { role: 'system', content: 'Always output strict valid JSON only.' },
      { role: 'user', content: userContent },
    ],
    aiConfig,
  );

  if (live && live.name && live.skillMarkdown && Array.isArray(live.rules)) {
    return { mode: 'live', result: live };
  }

  const slug = `ui-skill-${Date.now().toString(36).slice(-4)}`;
  const rules = [
    `严格沿用 4 色体系：主强调 ${palette[0] || '#2ED39A'}、底色 ${palette[1] || '#0E1013'}、主文字 ${palette[2] || '#F3F5F8'}、次级内槽 ${palette[3] || '#20242C'}`,
    `基于 ${example.techStack} 实现页面骨架，外层卡片与内嵌容器保持同心圆角与明确留白层级`,
    `每个视口仅保留 1 个高对比主行动按钮，次级操作收束为低饱和胶囊或细描边按钮`,
  ];
  const antiPatterns = [
    '禁止在卡片内部嵌套重阴影卡片导致视觉脏乱',
    '禁止把高饱和强调色大面积铺满整个背景',
  ];
  const skillMarkdown = `---\nname: ${slug}\ndescription: Distilled UI page skill from "${example.title}" (${example.techStack}) with locked color tokens, layout hierarchy, and anti-patterns.\n---\n\n# ${example.title} · 页面 Skill\n\n## Core Visual & Layout Rules\n${rules.map((r) => `- ${r}`).join('\n')}\n\n## Color Tokens\n- Accent: \`${palette[0] || '#2ED39A'}\`\n- Canvas: \`${palette[1] || '#0E1013'}\`\n- Ink: \`${palette[2] || '#F3F5F8'}\`\n- Surface Tile: \`${palette[3] || '#20242C'}\`\n\n## Anti-Patterns\n${antiPatterns.map((a) => `- ${a}`).join('\n')}\n`;

  return {
    mode: 'fallback',
    result: {
      name: `${example.title} · Skill`,
      slug,
      summary: `从「${example.title}」反向提炼的 ${example.techStack} 页面规范 Skill`,
      triggers: [example.platform, example.techStack.split('·')[0].trim(), 'AI 提炼 Skill'],
      rules,
      antiPatterns,
      skillMarkdown,
    },
  };
}

function extractInitialFeatures(description: string): string[] {
  for (const rawLine of (description || '').split(/\r?\n/)) {
    const match = rawLine.trim().match(/^首版功能[\s　:：]+(.+)$/);
    if (!match) continue;
    const unique = Array.from(
      new Set(
        match[1]
          .split(/[、,，;；]+/)
          .map((item) => item.trim())
          .filter(Boolean),
      ),
    );
    if (unique.length > 0) {
      return unique.slice(0, 3);
    }
  }
  return [];
}

function buildBoundedTitle(prefix: string, detail: string, suffix = '', maxLength = 119): string {
  const full = `${prefix}${detail}${suffix}`;
  if (full.length <= maxLength) return full;
  const available = Math.max(1, maxLength - prefix.length - suffix.length - 1);
  return `${prefix}${detail.slice(0, available)}…${suffix}`;
}

export async function planProjectTasks(
  input: {
    projectName: string;
    description: string;
    platform: Platform;
    durationTag: DurationTag;
    collabMode: CollabMode;
    moodboardTitles: string[];
    agentRoles: string[];
    memberNicknames: string[];
    pageSkillName?: string;
    pageSkillSlug?: string;
  },
  aiConfig?: AiRuntimeConfig,
): Promise<{ mode: 'live' | 'fallback'; tasks: AiPlannedTask[] }> {
  const isSolo = input.collabMode === CollabMode.SOLO_AGENTS;
  const defaultRoles = ['Architect', 'Worker-A', 'Worker-B', 'Reviewer', 'Integrator'];
  const assignees = isSolo
    ? (input.agentRoles.length >= 3 && !input.agentRoles.includes('UI Agent') ? input.agentRoles : defaultRoles)
    : input.memberNicknames;

  const prompt = isSolo
    ? `你是精通 Claude Code Agent Teams、Codex + Git Worktree 与 Spec-Driven Development 的多 Agent 架构统筹官。
请为学生单人多 Agent 项目「${input.projectName}」（平台：${input.platform}，工期：${input.durationTag}，已选 UI 参考：${input.moodboardTitles.join('、') || '暂无'}，角色池：${assignees.join('、')}）按社区实战标准拆分 5 条端到端协作任务。

严格遵守以下真实多 Agent 工程规范（严禁按传统瀑布“UI Agent/后端Agent/测试Agent”瞎分）：
1. Phase 0 (Architect)：先冻结 SPEC/API 契约、数据 Schema 与文件所有权边界，不直接乱改业务文件。
2. Phase 1 (Worker-A / Worker-B 并行)：必须按互斥目录 + 独立 git worktree 分支并行切片，明确各自 Owned Paths、独立端口、禁碰全局 Lockfile。
3. Phase 2 (Reviewer)：全新干净上下文、只读对抗审查（对照 DESIGN.md + 契约找边界 bug、硬编码和未验证假设）。
4. Phase 3 (Integrator)：顺序 Merge 各 worktree 分支、统一收口依赖锁文件、跑全量构建/冒烟测试并生成答辩文档。

每条任务的 agentBrief 必须包含：[Worktree/分支]、[独占目录]、[具体执行要求]、[Done 验收命令]。
严格返回 JSON：
{
  "tasks": [
    {
      "title": "精炼任务标题（含阶段标识，20字内）",
      "priority": "MVP" | "BONUS",
      "assigneeType": "AGENT",
      "assigneeLabel": "Architect" | "Worker-A" | "Worker-B" | "Reviewer" | "Integrator",
      "agentBrief": "可直接复制给 Claude Code / Codex 执行的完整工程指令"
    }
  ]
}`
    : `你是软件工程项目统筹官。请为真人小组学生项目「${input.projectName}」（平台：${input.platform}，工期：${input.durationTag}，已选 UI 参考：${input.moodboardTitles.join('、') || '暂无'}，可用组员：${assignees.join('、')}）拆分 4~5 个 MVP 任务并均匀分配给组员。
严格返回 JSON：
{
  "tasks": [
    {
      "title": "精炼任务标题（不超过18字）",
      "priority": "MVP" | "BONUS",
      "assigneeType": "HUMAN",
      "assigneeLabel": "从可用组员中选择一个",
      "agentBrief": ""
    }
  ]
}`;

  const live = await callOpenAiJson<{ tasks: AiPlannedTask[] }>(
    aiConfig?.textModel?.trim() || env.aiTextModel,
    [
      { role: 'system', content: 'Output strict JSON only.' },
      { role: 'user', content: prompt + '\n按下列项目构想分配首版功能并写明验收条件：\n' + input.description },
    ],
    aiConfig,
  );

  if (live && Array.isArray(live.tasks) && live.tasks.length > 0) {
    return { mode: 'live', tasks: live.tasks };
  }

  const features = extractInitialFeatures(input.description);
  const featureList = features.join('、');

  if (isSolo) {
    if (features.length > 0) {
      return {
        mode: 'fallback',
        tasks: [
          {
            title: 'P0 冻结 Spec 契约与目录所有权',
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.AGENT,
            assigneeLabel: 'Architect',
            agentBrief: `项目构想：${input.description}\n[模式] 主分支串行前置（先定契约再派发并行 Worker）\n[独占目录] docs/SPEC.md, DESIGN.md, .worktreeinclude\n[执行要求] 围绕「${input.projectName}」首版功能（${featureList}）冻结数据 Schema、REST/本地接口契约、错误码格式，并将 .env 写入 .worktreeinclude，明确 Worker-A 与 Worker-B 的互斥目录，严禁越界修改公共 Lockfile。\n[验收标准] 输出覆盖「${featureList}」的完整 SPEC.md 与接口 DTO 定义，确认无字段歧义后再启动 Phase 1。`,
          },
          {
            title: buildBoundedTitle('P1 并行切片 A（数据）：', featureList),
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.AGENT,
            assigneeLabel: 'Worker-A',
            agentBrief: `[Worktree] claude --worktree wt-core-data (分支 wt/core-data，独立端口 3001)\n[独占目录] server/src/ 或 core/data/（严禁修改 UI 层与全局 lockfile）\n[执行要求] 严格按 SPEC.md 契约实现「${input.projectName}」首版核心数据与服务功能：${featureList}，补齐数据模型、核心业务逻辑与离线/异常兜底，并编写接口单测。\n[验收标准] 逐项验证「${featureList}」对应的数据存储、接口读写与异常边界全部通过单测；跑通 TypeScript/Kotlin 编译与核心接口冒烟校验，提交到 wt/core-data 分支并汇报改动文件列表。`,
          },
          {
            title: buildBoundedTitle('P1 并行切片 B（界面）：', featureList),
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.AGENT,
            assigneeLabel: 'Worker-B',
            agentBrief: `[Worktree] claude --worktree wt-ui-flow (分支 wt/ui-flow，独立预览端口 3002)\n[独占目录] feature/ 与 designsystem/（严禁修改后端 Schema 与共享锁文件）\n[执行要求] 严格按 DESIGN.md 与情绪板（${input.moodboardTitles.join('、') || '项目情绪板'}）在 ${input.platform} 端实现首版核心界面与交互功能：${featureList}，覆盖空态、加载态与错误态。\n[验收标准] 逐项跑通「${featureList}」的页面操作路径、状态反馈与空态/错误态展示；完成 Debug 构建与界面截图自检，提交到 wt/ui-flow 分支，不直接 push 远端。`,
          },
          {
            title: 'P2 全新上下文对抗审查与挑刺',
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.AGENT,
            assigneeLabel: 'Reviewer',
            agentBrief: `[模式] 开启全新无历史上下文的只读会话（Read-Only，不直接改代码）\n[审查范围] git diff main...wt/core-data 与 main...wt/ui-flow\n[执行要求] 逐条对照 SPEC.md、DESIGN.md 与首版功能（${featureList}）做对抗式 Code Review：核查字段命名是否错位、暗色对比度是否达标、是否漏掉空态/异常兜底。\n[验收标准] 输出按 P0/P1/P2 分级的缺陷清单及精确文件行号，确认无阻断项后放行合流。`,
          },
          {
            title: 'P3 Worktree 合流、收口与 E2E',
            priority: TaskPriority.BONUS,
            assigneeType: AssigneeType.AGENT,
            assigneeLabel: 'Integrator',
            agentBrief: `[模式] 主仓库统一收口（单点管理依赖与合并）\n[执行要求] 依次合并 wt/core-data 与 wt/ui-flow 分支，统一处理 package-lock/gradle 依赖冲突，清理临时 .claude/worktrees/；跑完整端到端构建与「${featureList}」核心链路测试，并更新答辩 README.md。\n[验收标准] 全量构建退出码为 0，「${featureList}」端到端主流程实测无崩溃。`,
          },
        ],
      };
    }

    return {
      mode: 'fallback',
      tasks: [
        {
          title: 'P0 冻结 Spec 契约与目录所有权',
          priority: TaskPriority.MVP,
          assigneeType: AssigneeType.AGENT,
          assigneeLabel: 'Architect',
          agentBrief: `项目构想：${input.description}\n[模式] 主分支串行前置（先定契约再派发并行 Worker）\n[独占目录] docs/SPEC.md, DESIGN.md, .worktreeinclude\n[执行要求] 围绕「${input.projectName}」冻结数据 Schema、REST/本地接口契约、错误码格式，并将 .env 写入 .worktreeinclude，明确 Worker-A 与 Worker-B 的互斥目录，严禁越界修改公共 Lockfile。\n[验收标准] 输出完整 SPEC.md 与接口 DTO 定义，确认无字段歧义后再启动 Phase 1。`,
        },
        {
          title: 'P1 并行切片 A：数据与核心服务',
          priority: TaskPriority.MVP,
          assigneeType: AssigneeType.AGENT,
          assigneeLabel: 'Worker-A',
          agentBrief: `[Worktree] claude --worktree wt-core-data (分支 wt/core-data，独立端口 3001)\n[独占目录] server/src/ 或 core/data/（严禁修改 UI 层与全局 lockfile）\n[执行要求] 严格按 SPEC.md 契约实现「${input.projectName}」的数据模型、核心业务逻辑与离线/异常兜底，编写接口单测。\n[验收标准] 跑通 TypeScript/Kotlin 编译与核心接口冒烟校验，提交到 wt/core-data 分支并汇报改动文件列表。`,
        },
        {
          title: 'P1 并行切片 B：界面与交互动效',
          priority: TaskPriority.MVP,
          assigneeType: AssigneeType.AGENT,
          assigneeLabel: 'Worker-B',
          agentBrief: `[Worktree] claude --worktree wt-ui-flow (分支 wt/ui-flow，独立预览端口 3002)\n[独占目录] feature/ 与 designsystem/（严禁修改后端 Schema 与共享锁文件）\n[执行要求] 严格按 DESIGN.md 与情绪板（${input.moodboardTitles.join('、') || '项目情绪板'}）在 ${input.platform} 端实现主界面、交互与空态/错误态。\n[验收标准] 完成 Debug 构建与界面截图自检，提交到 wt/ui-flow 分支，不直接 push 远端。`,
        },
        {
          title: 'P2 全新上下文对抗审查与挑刺',
          priority: TaskPriority.MVP,
          assigneeType: AssigneeType.AGENT,
          assigneeLabel: 'Reviewer',
          agentBrief: `[模式] 开启全新无历史上下文的只读会话（Read-Only，不直接改代码）\n[审查范围] git diff main...wt/core-data 与 main...wt/ui-flow\n[执行要求] 逐条对照 SPEC.md 与 DESIGN.md 做对抗式 Code Review：核查字段命名是否错位、暗色对比度是否达标、是否漏掉空态/异常兜底。\n[验收标准] 输出按 P0/P1/P2 分级的缺陷清单及精确文件行号，确认无阻断项后放行合流。`,
        },
        {
          title: 'P3 Worktree 合流、收口与 E2E',
          priority: TaskPriority.BONUS,
          assigneeType: AssigneeType.AGENT,
          assigneeLabel: 'Integrator',
          agentBrief: `[模式] 主仓库统一收口（单点管理依赖与合并）\n[执行要求] 依次合并 wt/core-data 与 wt/ui-flow 分支，统一处理 package-lock/gradle 依赖冲突，清理临时 .claude/worktrees/；跑完整端到端构建与核心链路测试，并更新答辩 README.md。\n[验收标准] 全量构建退出码为 0，端到端主流程实测无崩溃。`,
        },
      ],
    };
  }

  if (features.length > 0) {
    const assignedMembers = input.memberNicknames.map((name) => name.trim()).filter(Boolean);
    return {
      mode: 'fallback',
      tasks: features.map((feature, index) => ({
        title: buildBoundedTitle('实现「', feature, '」'),
        priority: TaskPriority.MVP,
        assigneeType: AssigneeType.HUMAN,
        assigneeLabel: assignedMembers.length > 0 ? assignedMembers[index % assignedMembers.length] : '待认领',
        agentBrief: `围绕「${input.projectName}」（${input.platform}）完成「${feature}」的设计、实现与自测验收。`,
      })),
    };
  }

  const members = input.memberNicknames.length > 0 ? input.memberNicknames : ['林同学', '陈同学'];
  const pick = (i: number) => members[i % members.length];
  return {
    mode: 'fallback',
    tasks: [
      {
        title: `设计「${input.projectName}」数据库与 API`,
        agentBrief: input.description,
        priority: TaskPriority.MVP,
        assigneeType: AssigneeType.HUMAN,
        assigneeLabel: pick(0),
      },
      {
        title: `复刻情绪板核心 UI 页面 (${input.platform})`,
        priority: TaskPriority.MVP,
        assigneeType: AssigneeType.HUMAN,
        assigneeLabel: pick(1),
      },
      {
        title: '完成前后端数据联调与表单校验',
        priority: TaskPriority.MVP,
        assigneeType: AssigneeType.HUMAN,
        assigneeLabel: pick(0),
      },
      {
        title: '整理答辩 PPT 截图与演示数据',
        priority: TaskPriority.BONUS,
        assigneeType: AssigneeType.HUMAN,
        assigneeLabel: pick(1),
      },
    ],
  };
}
