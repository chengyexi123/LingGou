import { CollabMode, DurationTag, Platform } from '@prisma/client';
import { MATERIAL_DESIGN_3_SKILL, resolveEffectivePageSkill } from './pageSkillService';

export interface ExportableProject {
  id: number;
  name: string;
  description: string;
  platform: Platform;
  durationTag: DurationTag;
  collabMode: CollabMode;
  inviteCode: string;
  paletteName?: string | null;
  layoutTemplate?: {
    name: string;
    structureCode: string;
    summary: string;
    recommendedComponentsJson: unknown;
  } | null;
  pageSkill?: {
    slug: string;
    name: string;
    sourceRef: string;
    sourceBadge?: string;
    targetUrl?: string;
    summary: string;
    triggersJson?: unknown;
    rulesJson: unknown;
    antiPatternsJson: unknown;
    skillMarkdown: string;
  } | null;
  agentRolesJson: unknown;
  paletteOverrideJson: unknown;
  members: Array<{ role: string; user: { nickname: string; account: string } }>;
  moodboard: Array<{
    note: string;
    uiExample: { title: string; techStack: string; paletteJson: unknown; coverImageUrl: string };
  }>;
  tasks: Array<{
    id: number;
    title: string;
    priority: string;
    isDone: boolean;
    assigneeType: string;
    assigneeLabel: string;
    agentBrief: string | null;
    dependsOnTaskId: number | null;
  }>;
}

function toStringArray(value: unknown): string[] {
  return Array.isArray(value) ? value.map(String).filter((item) => item.trim().length > 0) : [];
}

function resolvePalette(project: ExportableProject): string[] {
  if (Array.isArray(project.paletteOverrideJson) && project.paletteOverrideJson.length >= 4) {
    return project.paletteOverrideJson.map(String);
  }
  const first = project.moodboard[0]?.uiExample.paletteJson;
  if (Array.isArray(first) && first.length >= 4) {
    return first.map(String);
  }
  return ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'];
}

const LG_WORK_BRIEF_PREFIX = 'LGWORK1:';

interface ParsedWorkBrief {
  isLgwork: boolean;
  key?: string;
  dependencies: string[];
  scope?: string;
  acceptance?: string;
  instruction?: string;
}

function parseWorkBrief(brief: string | null): ParsedWorkBrief | null {
  if (!brief || brief.trim().length === 0) {
    return null;
  }
  const text = brief.trimStart();
  if (!text.startsWith(LG_WORK_BRIEF_PREFIX)) {
    return { isLgwork: false, dependencies: [] };
  }
  const firstLineEnd = text.indexOf('\n');
  const firstLine = firstLineEnd >= 0 ? text.slice(0, firstLineEnd) : text;
  for (const candidate of [firstLine, text]) {
    const payload = candidate.slice(LG_WORK_BRIEF_PREFIX.length).trim();
    if (!payload.startsWith('{')) continue;
    try {
      const parsed: unknown = JSON.parse(payload);
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) continue;
      const record = parsed as Record<string, unknown>;
      return {
        isLgwork: true,
        key: typeof record.key === 'string' && record.key.trim() ? record.key.trim() : undefined,
        dependencies: toStringArray(record.dependencies),
        scope: typeof record.scope === 'string' ? record.scope.trim() : undefined,
        acceptance: typeof record.acceptance === 'string' ? record.acceptance.trim() : undefined,
        instruction: typeof record.instruction === 'string' ? record.instruction.trim() : undefined,
      };
    } catch {
      continue;
    }
  }
  // 无法解析时也不回退输出原始 LGWORK1 元数据
  return { isLgwork: true, dependencies: [] };
}

function renderAgentTaskLines(tasks: ExportableProject['tasks']): string {
  const agentTasks = tasks.filter((t) => t.assigneeType === 'AGENT');
  const parsedBriefs = agentTasks.map((t) => parseWorkBrief(t.agentBrief));
  const taskNoById = new Map<number, string>();
  const taskNoByKey = new Map<string, string>();
  agentTasks.forEach((task, index) => {
    const no = `T${String(index + 1).padStart(2, '0')}`;
    taskNoById.set(task.id, no);
    const key = parsedBriefs[index]?.key;
    if (key) taskNoByKey.set(key, no);
  });

  const resolveDependency = (dep: string): string => {
    const trimmed = dep.trim();
    if (!trimmed) return '';
    const byKey = taskNoByKey.get(trimmed);
    if (byKey) return byKey;
    if (/^\d+$/.test(trimmed)) {
      const byId = taskNoById.get(Number(trimmed));
      if (byId) return byId;
    }
    return trimmed;
  };

  return agentTasks
    .map((task, index) => {
      const no = `T${String(index + 1).padStart(2, '0')}`;
      const parsed = parsedBriefs[index];
      const status = task.isDone ? '[x]' : '[ ]';
      const assignee = task.assigneeLabel?.trim() || '未分配';
      const header = `- ${status} **${no} ${task.title}** — 负责人：\`${assignee}\` · 优先级：\`${task.priority}\``;

      if (parsed?.isLgwork) {
        const deps = parsed.dependencies.map(resolveDependency).filter((item) => item.length > 0);
        const details = [`  - 前置：${deps.length > 0 ? deps.join('、') : '无'}`];
        if (parsed.scope) details.push(`  - 范围：${parsed.scope}`);
        if (parsed.acceptance) details.push(`  - 验收：${parsed.acceptance}`);
        if (parsed.instruction) details.push(`  - 指令：${parsed.instruction}`);
        return [header, ...details].join('\n');
      }

      const manualDep = task.dependsOnTaskId
        ? ` · 前置：${taskNoById.get(task.dependsOnTaskId) ?? `Task #${task.dependsOnTaskId}`}`
        : '';
      const brief = task.agentBrief
        ? `\n${task.agentBrief
            .split('\n')
            .map((line) => `  > ${line}`)
            .join('\n')}`
        : '';
      return `${header}${manualDep}${brief}`;
    })
    .join('\n\n');
}

export function generateExportContent(
  project: ExportableProject,
  type: 'agents_md' | 'design_md' | 'skill_md' | 'color_kt' | 'css' | 'readme_md',
): { filename: string; content: string } {
  const palette = resolvePalette(project);
  const [accent, bg, ink, surfaceAlt] = palette;
  const paletteSourceText = project.paletteName || '落日炽橙 · 默认';
  const layoutText = project.layoutTemplate
    ? `${project.layoutTemplate.name} (${project.layoutTemplate.structureCode})`
    : '默认双层卡片流';
  const layoutComponents =
    project.layoutTemplate && Array.isArray(project.layoutTemplate.recommendedComponentsJson)
      ? project.layoutTemplate.recommendedComponentsJson.map(String).join(' · ')
      : '';
  const effectiveSkill =
    resolveEffectivePageSkill(project.pageSkill, MATERIAL_DESIGN_3_SKILL) ?? MATERIAL_DESIGN_3_SKILL;
  const parsedRules = toStringArray(effectiveSkill.rulesJson);
  const parsedAntiPatterns = toStringArray(effectiveSkill.antiPatternsJson);
  const parsedTriggers = toStringArray(effectiveSkill.triggersJson);
  const resolvedRules =
    parsedRules.length > 0
      ? parsedRules
      : [
          '每个视口只允许 1 个视觉主角与 1 个高对比主行动按钮',
          '严格遵循同心圆角公式与明确留白层级',
        ];
  const resolvedAntiPatterns =
    parsedAntiPatterns.length > 0
      ? parsedAntiPatterns
      : ['禁止使用廉价彩虹渐变与重阴影嵌套', '禁止硬编码与底色冲突的文字颜色'];

  if (type === 'color_kt') {
    return {
      filename: 'Color.kt',
      content: `package com.linggou.app.ui.theme

import androidx.compose.ui.graphics.Color

// Generated by 灵构 (LingGou) for: ${project.name}
// 配色灵感来源: ${paletteSourceText}
// 布局骨架: ${layoutText}
val BrandAccent = Color(0xFF${accent.replace('#', '')})
val PorcelainBackground = Color(0xFF${bg.replace('#', '')})
val PrimaryInk = Color(0xFF${ink.replace('#', '')})
val RecessedTile = Color(0xFF${surfaceAlt.replace('#', '')})
val CardSurface = Color(0xF2FFFFFF)
val TitaniumSecondary = Color(0xFF73665C)
`,
    };
  }

  if (type === 'css') {
    return {
      filename: 'tokens.css',
      content: `/* Generated by 灵构 (LingGou) for: ${project.name}
 * 配色灵感来源: ${paletteSourceText}
 * 布局骨架: ${layoutText}
 */
:root {
  --lg-accent: ${accent};
  --lg-bg: ${bg};
  --lg-ink: ${ink};
  --lg-tile: ${surfaceAlt};
  --lg-card: rgba(255, 255, 255, 0.94);
  --lg-muted: #73665C;
  --lg-radius-card: 26px;
  --lg-radius-tile: 12px;
}
`,
    };
  }

  if (type === 'design_md') {
    const refs =
      project.moodboard.length > 0
        ? project.moodboard
            .map((m, idx) => `${idx + 1}. **${m.uiExample.title}** (${m.uiExample.techStack}) — ${m.note || '核心参考'}`)
            .join('\n')
        : `- 暂未收藏参考图（当前沿用 ${effectiveSkill.name} 规范）`;
    const skillSourceLine = effectiveSkill.targetUrl
      ? `${effectiveSkill.name} (${effectiveSkill.sourceRef} · ${effectiveSkill.targetUrl})`
      : `${effectiveSkill.name} (${effectiveSkill.sourceRef})`;

    return {
      filename: 'DESIGN.md',
      content: `# DESIGN.md — ${project.name}

> 由「灵构 (LingGou)」项目画板自动生成 · 目标平台：${project.platform}
> **页面设计规范**：${skillSourceLine}
> **配色灵感来源**：${paletteSourceText}
> **选定布局骨架**：${layoutText}${layoutComponents ? `（推荐组件：${layoutComponents}）` : ''}

## 1. 色彩体系 (Design Tokens)

| 角色 | HEX | 使用约定 |
| :--- | :--- | :--- |
| 空气底色 (Background) | \`${bg}\` | 全屏底色，确保正文与背景对比清晰 |
| 内容卡片 (Card) | \`#FFFFFF @ 95%\` | 主内容区保持清晰实底与统一圆角阶梯 |
| 平嵌内槽 (Tile) | \`${surfaceAlt}\` | 次级容器与同心内嵌区域 |
| 主墨黑 (Ink) | \`${ink}\` | 主标题、核心数字、关键图标 |
| 高光强调 (Accent) | \`${accent}\` | 仅用于主行动按钮、激活状态与关键数据信号 |

## 2. 情绪板参考 UI 案例

${refs}

## 3. 设计规范与执行约束 (${effectiveSkill.name})

${parsedTriggers.length > 0 ? `- **适用场景**：${parsedTriggers.join(' / ')}\n` : ''}${resolvedRules.map((r) => `- ${r}`).join('\n')}

## 4. 避坑红线 (Anti-Patterns)

${resolvedAntiPatterns.map((a) => `- ${a}`).join('\n')}
`,
    };
  }

  if (type === 'skill_md') {
    const skillSlug = effectiveSkill.slug;
    const skillName = effectiveSkill.name;
    const refs =
      project.moodboard.length > 0
        ? project.moodboard.map((m) => `- **${m.uiExample.title}** (${m.uiExample.techStack})`).join('\n')
        : '- 暂未添加情绪板参考';

    return {
      filename: 'SKILL.md',
      content: `---
name: ${skillSlug}
description: Compiled UI & layout page skill for "${project.name}" (${project.platform}) based on "${skillName}". Load before implementing or reviewing any frontend/mobile screen.
---

# ${skillName} — ${project.name}

> 由「灵构 (LingGou)」工作台编译生成 · 目标平台：${project.platform}
> 推荐放置路径：\`.agents/skills/${skillSlug}/SKILL.md\` 或 \`.claude/skills/${skillSlug}/SKILL.md\`

## 1. 绑定设计输入
- **页面 Skill 基底**：${skillName} (${effectiveSkill.sourceRef})
${effectiveSkill.targetUrl ? `- **参考来源**：${effectiveSkill.targetUrl}\n` : ''}${parsedTriggers.length > 0 ? `- **适用场景**：${parsedTriggers.join(' / ')}\n` : ''}- **配色来源**：${paletteSourceText}（Accent \`${accent}\` / Canvas \`${bg}\` / Ink \`${ink}\` / Tile \`${surfaceAlt}\`）
- **布局骨架**：${layoutText}${layoutComponents ? `（组件：${layoutComponents}）` : ''}

## 2. 强制执行规范 (Must Follow)
${resolvedRules.map((r) => `- ${r}`).join('\n')}

## 3. 严禁踩坑红线 (Anti-Patterns)
${resolvedAntiPatterns.map((a) => `- ${a}`).join('\n')}

## 4. 情绪板视觉锚点
${refs}
`,
    };
  }

  if (type === 'agents_md') {
    const taskLines = renderAgentTaskLines(project.tasks);

    return {
      filename: 'AGENTS.md',
      content: `# AGENTS.md — ${project.name}

> 由「灵构 (LingGou)」工作台生成
> 协作模式：${project.collabMode === CollabMode.SOLO_AGENTS ? '单人多 Agent 协作' : '真人小组协作'} · 平台：${project.platform} · 工期：${project.durationTag}

${project.description || ''}

## 1. 协作方式

- **默认单会话**：按任务队列顺序在同一会话中推进。
- **条件并行**：仅当工具支持、前置任务已满足且各任务修改范围不交叉时，才并行执行。
- **主 Agent 负责**：整合各任务改动、执行实际验收并复测，确认通过后再推进后续任务。

## 2. 视觉与参考约束

- **页面设计规范**：${effectiveSkill.name}（\`${effectiveSkill.slug}\`，${effectiveSkill.sourceRef}）
- **配色灵感来源**：${paletteSourceText}（\`${accent}\` / \`${bg}\` / \`${ink}\` / \`${surfaceAlt}\`）
- **布局骨架约束**：${layoutText}${project.layoutTemplate ? ` — ${project.layoutTemplate.summary}` : ''}
- **情绪板参考**：${project.moodboard.map((m) => m.uiExample.title).join('、') || '默认规范'}
- 执行要求：编码与验收前必须先读取 \`DESIGN.md\` 与 \`SKILL.md\`，严禁自由发挥破坏视觉层级。

## 3. 任务队列（可执行指令）

${taskLines || '暂无分工提示，请前往工作台生成。'}
`,
    };
  }

  // readme_md
  const humanTasks = project.tasks.filter((t) => t.assigneeType === 'HUMAN');
  const scopedHumanTasks = humanTasks.length > 0 ? humanTasks : project.tasks;
  const doneCount = scopedHumanTasks.filter((t) => t.isDone).length;
  const pct = scopedHumanTasks.length ? Math.round((doneCount / scopedHumanTasks.length) * 100) : 0;
  return {
    filename: 'README.md',
    content: `# ${project.name}

${project.description || '基于灵构工作流规划的学生课程项目。'}

- **目标平台**：${project.platform}
- **当前进度**：${doneCount}/${scopedHumanTasks.length} (${pct}%)
- **协作邀请码**：\`${project.inviteCode}\`
- **团队成员**：${project.members.map((m) => m.user.nickname).join('、')}

## 视觉参考情绪板

${project.moodboard.map((m) => `- ${m.uiExample.title} (${m.uiExample.techStack})`).join('\n') || '- 暂无'}

## 任务分工清单

${scopedHumanTasks.map((t) => `- [${t.isDone ? 'x' : ' '}] ${t.title} (@${t.assigneeLabel})`).join('\n') || '- 暂无'}
`,
  };
}
