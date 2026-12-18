import { test } from 'node:test';
import { deepEqual, equal, match, ok } from 'node:assert/strict';
import { CollabMode, DurationTag, Platform } from '@prisma/client';
import {
  BUILTIN_DESIGN_SYSTEM_SKILLS,
  DEFAULT_PAGE_SKILL_SLUG,
  MATERIAL_DESIGN_3_SKILL,
  STRINGERS_IOS_SKILL,
  STRINGERS_PAGE_SKILL_SLUG,
  PageSkillSeedRepo,
  resolveEffectivePageSkill,
  sortPageSkills,
  syncBuiltInPageSkills,
} from '../src/services/pageSkillService';
import { ExportableProject, generateExportContent } from '../src/services/exportService';

test('built-in Material Design 3 and Stringers specs satisfy metadata, attribution, and content rules', () => {
  equal(BUILTIN_DESIGN_SYSTEM_SKILLS.length, 2);

  equal(MATERIAL_DESIGN_3_SKILL.slug, 'material-design-3');
  equal(MATERIAL_DESIGN_3_SKILL.name, 'Google Material Design 3');
  equal(MATERIAL_DESIGN_3_SKILL.platform, Platform.ANDROID);
  equal(
    MATERIAL_DESIGN_3_SKILL.targetUrl,
    'https://developer.android.com/develop/ui/compose/designsystems/material3',
  );
  equal(MATERIAL_DESIGN_3_SKILL.installCmd, '');
  equal(MATERIAL_DESIGN_3_SKILL.isFeatured, true);
  match(MATERIAL_DESIGN_3_SKILL.sourceRef, /灵构整理/);
  match(MATERIAL_DESIGN_3_SKILL.summary, /灵构/);
  match(MATERIAL_DESIGN_3_SKILL.skillMarkdown, /非.*官方/);

  const materialBody = [
    ...MATERIAL_DESIGN_3_SKILL.rulesJson,
    ...MATERIAL_DESIGN_3_SKILL.antiPatternsJson,
    MATERIAL_DESIGN_3_SKILL.skillMarkdown,
  ].join('\n');
  match(materialBody, /语义色/);
  match(materialBody, /字阶/);
  match(materialBody, /形状|圆角/);
  match(materialBody, /状态/);
  match(materialBody, /动态色/);
  match(materialBody, /回退/);
  match(materialBody, /48dp/);
  match(materialBody, /对比度/);

  equal(STRINGERS_IOS_SKILL.slug, 'stringers-ios');
  equal(STRINGERS_IOS_SKILL.name, 'Stringers · iOS 液态玻璃');
  equal(STRINGERS_IOS_SKILL.platform, Platform.ANDROID);
  equal(STRINGERS_IOS_SKILL.targetUrl, 'https://stringers.io/');
  equal(STRINGERS_IOS_SKILL.installCmd, '');
  match(STRINGERS_IOS_SKILL.sourceRef, /灵构整理/);
  match(STRINGERS_IOS_SKILL.summary, /灵构/);
  match(STRINGERS_IOS_SKILL.skillMarkdown, /非官方/);

  const stringersBody = [
    ...STRINGERS_IOS_SKILL.rulesJson,
    ...STRINGERS_IOS_SKILL.antiPatternsJson,
    STRINGERS_IOS_SKILL.skillMarkdown,
  ].join('\n');
  match(stringersBody, /液态玻璃仅.*导航/);
  match(stringersBody, /深色正文/);
  match(stringersBody, /悬浮胶囊/);
  match(stringersBody, /滑动分段/);
  match(stringersBody, /按压反馈/);
  match(stringersBody, /降低透明度/);

  for (const skill of BUILTIN_DESIGN_SYSTEM_SKILLS) {
    ok(skill.slug.length <= 80);
    ok(skill.name.length <= 100);
    ok(skill.sourceRef.length <= 120);
    ok(skill.sourceBadge.length <= 40);
    ok(skill.targetUrl.length <= 500);
    ok(skill.summary.length > 0 && skill.summary.length <= 220);
    ok(skill.triggersJson.length > 0);
    ok(skill.rulesJson.length > 0);
    ok(skill.antiPatternsJson.length > 0);
    ok(skill.skillMarkdown.trim().length > 0);
  }
});

test('sortPageSkills pins Material Design 3 first and Stringers second even with larger legacy IDs', () => {
  const input = [
    { id: 1, slug: 'skills-sh-directory', isFeatured: true, isCustom: false },
    { id: 2, slug: 'anthropic-frontend-design', isFeatured: false, isCustom: false },
    { id: 8, slug: 'custom-campus-ui', isFeatured: false, isCustom: true },
    { id: 10, slug: STRINGERS_PAGE_SKILL_SLUG, isFeatured: true, isCustom: false },
    { id: 9, slug: DEFAULT_PAGE_SKILL_SLUG, isFeatured: true, isCustom: false },
  ];
  const snapshot = input.map((item) => item.slug);

  const sorted = sortPageSkills(input);
  deepEqual(
    sorted.map((item) => item.slug),
    [
      DEFAULT_PAGE_SKILL_SLUG,
      STRINGERS_PAGE_SKILL_SLUG,
      'skills-sh-directory',
      'custom-campus-ui',
      'anthropic-frontend-design',
    ],
  );
  deepEqual(
    input.map((item) => item.slug),
    snapshot,
  );
});

test('syncBuiltInPageSkills preserves custom same-slug entries and existing bindings without deleting data', async () => {
  type StoredRow = {
    id: number;
    slug: string;
    name: string;
    isCustom: boolean;
    summary: string;
  };

  const rows: StoredRow[] = [
    {
      id: 1,
      slug: 'skills-sh-directory',
      name: '旧标题',
      isCustom: false,
      summary: '旧简介',
    },
    {
      id: 5,
      slug: DEFAULT_PAGE_SKILL_SLUG,
      name: '用户自建 Material',
      isCustom: true,
      summary: '保留自定义',
    },
    {
      id: 7,
      slug: 'legacy-bound-skill',
      name: '老库已有绑定规范',
      isCustom: false,
      summary: '老项目仍在引用',
    },
  ];
  let nextId = 8;

  const repo: PageSkillSeedRepo = {
    async findUnique({ where }) {
      return rows.find((r) => r.slug === where.slug) ?? null;
    },
    async create({ data }) {
      rows.push({
        id: nextId++,
        slug: data.slug,
        name: data.name,
        isCustom: data.isCustom,
        summary: data.summary,
      });
    },
    async update({ where, data }) {
      const target = rows.find((r) => r.id === where.id);
      if (target) {
        target.name = data.name;
        target.summary = data.summary;
      }
    },
  };

  const result = await syncBuiltInPageSkills(repo, [
    MATERIAL_DESIGN_3_SKILL,
    STRINGERS_IOS_SKILL,
    {
      ...MATERIAL_DESIGN_3_SKILL,
      slug: 'skills-sh-directory',
      name: 'skills.sh — 更新后的内置标题',
      summary: '更新后的简介',
    },
  ]);

  deepEqual(result.skippedCustom, [DEFAULT_PAGE_SKILL_SLUG]);
  deepEqual(result.created, [STRINGERS_PAGE_SKILL_SLUG]);
  deepEqual(result.updated, ['skills-sh-directory']);

  const customRow = rows.find((r) => r.slug === DEFAULT_PAGE_SKILL_SLUG);
  equal(customRow?.id, 5);
  equal(customRow?.name, '用户自建 Material');
  equal(customRow?.isCustom, true);

  const updatedBuiltIn = rows.find((r) => r.slug === 'skills-sh-directory');
  equal(updatedBuiltIn?.id, 1);
  equal(updatedBuiltIn?.name, 'skills.sh — 更新后的内置标题');

  const legacyBound = rows.find((r) => r.slug === 'legacy-bound-skill');
  ok(legacyBound);
  equal(legacyBound.id, 7);

  const createdStringers = rows.find((r) => r.slug === STRINGERS_PAGE_SKILL_SLUG);
  ok(createdStringers);
  equal(createdStringers.isCustom, false);
});

test('resolveEffectivePageSkill falls back to Material for unset projects and preserves explicit switches', () => {
  equal(resolveEffectivePageSkill(null, MATERIAL_DESIGN_3_SKILL), MATERIAL_DESIGN_3_SKILL);
  equal(resolveEffectivePageSkill(undefined, MATERIAL_DESIGN_3_SKILL), MATERIAL_DESIGN_3_SKILL);
  equal(
    resolveEffectivePageSkill(STRINGERS_IOS_SKILL, MATERIAL_DESIGN_3_SKILL),
    STRINGERS_IOS_SKILL,
  );
});

test('generateExportContent falls back to Material Design 3 and reflects manual switch to Stringers', () => {
  const baseProject: ExportableProject = {
    id: 42,
    name: '校园自习室助手',
    description: '测试导出设计规范适配',
    platform: Platform.ANDROID,
    durationTag: DurationTag.COURSE_2W,
    collabMode: CollabMode.SOLO_AGENTS,
    inviteCode: 'LG2026',
    paletteName: '貂蝉 · 遇见胡旋',
    layoutTemplate: null,
    pageSkill: null,
    agentRolesJson: ['Architect', 'Worker-A', 'Worker-B', 'Reviewer', 'Integrator'],
    paletteOverrideJson: ['#C84B24', '#F7F1E5', '#1F6E7A', '#E5B567'],
    members: [{ role: 'OWNER', user: { nickname: '林同学', account: '2024001@campus.edu' } }],
    moodboard: [],
    tasks: [],
  };

  const fallbackSkillMd = generateExportContent(baseProject, 'skill_md');
  equal(fallbackSkillMd.filename, 'SKILL.md');
  match(fallbackSkillMd.content, /name: material-design-3/);
  match(fallbackSkillMd.content, /Google Material Design 3/);
  match(fallbackSkillMd.content, /https:\/\/developer\.android\.com\/develop\/ui\/compose\/designsystems\/material3/);
  match(fallbackSkillMd.content, /灵构整理/);
  match(fallbackSkillMd.content, /48dp/);

  const fallbackDesignMd = generateExportContent(baseProject, 'design_md');
  match(fallbackDesignMd.content, /Google Material Design 3/);
  match(fallbackDesignMd.content, /语义色/);

  const fallbackAgentsMd = generateExportContent(baseProject, 'agents_md');
  match(fallbackAgentsMd.content, /material-design-3/);

  const switchedProject: ExportableProject = {
    ...baseProject,
    pageSkill: STRINGERS_IOS_SKILL,
  };
  const switchedSkillMd = generateExportContent(switchedProject, 'skill_md');
  match(switchedSkillMd.content, /name: stringers-ios/);
  match(switchedSkillMd.content, /Stringers · iOS 液态玻璃/);
  match(switchedSkillMd.content, /https:\/\/stringers\.io\//);
  match(switchedSkillMd.content, /液态玻璃仅导航使用/);
  match(switchedSkillMd.content, /降低透明度/);

  const switchedDesignMd = generateExportContent(switchedProject, 'design_md');
  match(switchedDesignMd.content, /Stringers · iOS 液态玻璃/);
  match(switchedDesignMd.content, /悬浮胶囊/);
});

test('Material Design 3 built-in skill carries phone-grade Material 3 Expressive guidance without changing identity', () => {
  equal(MATERIAL_DESIGN_3_SKILL.name, 'Google Material Design 3');
  equal(MATERIAL_DESIGN_3_SKILL.slug, 'material-design-3');
  equal(MATERIAL_DESIGN_3_SKILL.platform, Platform.ANDROID);
  equal(MATERIAL_DESIGN_3_SKILL.installCmd, '');
  match(MATERIAL_DESIGN_3_SKILL.summary, /Material 3 Expressive/);
  ok(MATERIAL_DESIGN_3_SKILL.triggersJson.includes('Material 3 Expressive'));
  ok(MATERIAL_DESIGN_3_SKILL.rulesJson.length >= 8);

  const materialBody = [
    ...MATERIAL_DESIGN_3_SKILL.rulesJson,
    ...MATERIAL_DESIGN_3_SKILL.antiPatternsJson,
    MATERIAL_DESIGN_3_SKILL.skillMarkdown,
  ].join('\n');

  match(materialBody, /secondaryContainer/);
  match(materialBody, /onSecondaryContainer/);
  match(materialBody, /色调选中底板/);
  match(materialBody, /surfaceContainerLowest/);
  match(materialBody, /outlineVariant/);
  match(materialBody, /Expressive 大圆角|Expressive 字阶与形状/);
  match(materialBody, /20–24dp/);
  match(materialBody, /28dp/);
  match(materialBody, /display.{0,6}30sp/);
  match(materialBody, /600–700/);
  match(materialBody, /1\.4–1\.5/);
  match(materialBody, /七类/);
  match(materialBody, /8%–12%/);
  match(materialBody, /fade-through/);
  match(materialBody, /200–300ms/);
  match(materialBody, /150–250ms/);
  match(materialBody, /减弱动态效果/);
  match(materialBody, /dynamicLightColorScheme/);
  match(materialBody, /Compact < 600dp/);
  match(materialBody, /Medium 600–840dp/);
  match(materialBody, /Expanded >= 840dp/);
  match(materialBody, /48dp × 48dp/);
  match(materialBody, /8dp/);
  match(materialBody, /4\.5:1/);
  match(materialBody, /3:1/);
  match(materialBody, /非 Google 官方|非官方发布 Skill/);
  match(materialBody, /不读取系统壁纸|不声称已读取系统壁纸/);
  match(MATERIAL_DESIGN_3_SKILL.skillMarkdown, /^---\nname: material-design-3\n/);
});

test('Material and Stringers skills keep liquid-glass and Material responsibility boundaries intact', () => {
  const materialBody = [
    ...MATERIAL_DESIGN_3_SKILL.rulesJson,
    ...MATERIAL_DESIGN_3_SKILL.antiPatternsJson,
    MATERIAL_DESIGN_3_SKILL.skillMarkdown,
  ].join('\n');
  const stringersBody = [
    ...STRINGERS_IOS_SKILL.rulesJson,
    ...STRINGERS_IOS_SKILL.antiPatternsJson,
    STRINGERS_IOS_SKILL.skillMarkdown,
  ].join('\n');

  match(materialBody, /液态玻璃与半透明模糊仅属于 Stringers/);
  match(materialBody, /不混入玻璃悬浮胶囊/);
  match(MATERIAL_DESIGN_3_SKILL.antiPatternsJson.join('\n'), /禁止在 Material 页面套用 iOS 液态玻璃/);
  ok(!MATERIAL_DESIGN_3_SKILL.triggersJson.some((trigger) => trigger.includes('液态玻璃')));

  match(stringersBody, /液态玻璃仅.*导航/);
  ok(!stringersBody.includes('Material 3 Expressive'));
  ok(!STRINGERS_IOS_SKILL.rulesJson.join('\n').includes('secondaryContainer'));
  ok(!STRINGERS_IOS_SKILL.triggersJson.some((trigger) => trigger.includes('Material')));
  equal(STRINGERS_IOS_SKILL.installCmd, '');

  match(materialBody, /不提供伪造 CLI 安装命令/);
  match(MATERIAL_DESIGN_3_SKILL.skillMarkdown, /^---\nname: material-design-3\n/);
  match(STRINGERS_IOS_SKILL.skillMarkdown, /^---\nname: stringers-ios\n/);
});
