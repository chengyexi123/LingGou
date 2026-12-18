import { test } from 'node:test';
import { deepEqual, equal, match, ok } from 'node:assert/strict';
import { planProjectTasks, remixThemes } from '../src/services/aiService';

test('reverse mode and project constraints survive malformed model output', async t => {
  const request = { platform: 'ANDROID', durationTag: 'COURSE_2W', keywords: '反向：自习 × 像素风' } as const;
  const config = { baseUrl: 'http://localhost', apiKey: 'test' };
  let prompt = '';
  const proposal = { title: '自习岛', subtitle: '完成学习计划解锁地图', highlights: ['地图'], pitfalls: '先做单人模式', platform: 'WEB' };
  let proposals: unknown[] = [proposal];
  t.mock.method(globalThis, 'fetch', async (_url: string, options: RequestInit) => {
    prompt = JSON.parse(String(options.body)).messages[1].content;
    return Response.json({ choices: [{ message: { content: JSON.stringify({ proposals }) } }] });
  });
  const first = await remixThemes(request, config);
  equal(first.mode, 'live');
  match(prompt, /反向：自习 × 像素风/);
  equal(first.proposals[0].platform, 'ANDROID');
  equal(first.proposals[0].durationTag, 'COURSE_2W');
  proposals = [{}];
  const fallback = await remixThemes(request, config);
  equal(fallback.mode, 'fallback');
  equal(fallback.proposals.length, 3);
  match(fallback.proposals[0].title, /不用打卡/);
});

test('remixThemes requests comparison and handles missing or invalid values', async t => {
  const request = { platform: 'ANDROID', durationTag: 'COURSE_2W', keywords: '自习 × 像素风' } as const;
  const config = { baseUrl: 'http://localhost', apiKey: 'test' };
  let prompt = '';
  let proposals: unknown[] = [
    {
      title: '个人自习房',
      subtitle: '番茄钟驱动像素房间成长',
      highlights: ['番茄钟'],
      pitfalls: '先做单机存档',
      comparison: '  比同伴互动版实现更轻量，两周内易闭环，但社交粘性较弱  ',
    },
    {
      title: '同伴自习室',
      subtitle: '好友同屏专注点亮灯塔',
      highlights: ['同屏专注'],
      pitfalls: '限制房间人数',
      comparison: ` ${'比'.repeat(130)} `,
    },
    {
      title: '自习热力图',
      subtitle: '自动汇总每周专注分布',
      highlights: ['热力图'],
      pitfalls: '控制图表数量',
    },
  ];
  t.mock.method(globalThis, 'fetch', async (_url: string, options: RequestInit) => {
    prompt = JSON.parse(String(options.body)).messages[1].content;
    return Response.json({ choices: [{ message: { content: JSON.stringify({ proposals }) } }] });
  });

  const live = await remixThemes(request, config);
  equal(live.mode, 'live');
  match(prompt, /comparison/);
  equal(live.proposals[0].comparison, '比同伴互动版实现更轻量，两周内易闭环，但社交粘性较弱');
  equal(live.proposals[1].comparison, '比'.repeat(120));
  equal(live.proposals[2].comparison, '');

  proposals = [
    {
      title: '异常数字对比',
      subtitle: '非字符串 comparison 应安全降级',
      highlights: ['入口'],
      pitfalls: '避坑',
      comparison: 123,
    },
    {
      title: '异常对象对比',
      subtitle: '对象 comparison 应安全降级',
      highlights: ['入口'],
      pitfalls: '避坑',
      comparison: { note: 'invalid' },
    },
  ];
  const malformed = await remixThemes(request, config);
  equal(malformed.mode, 'live');
  equal(malformed.proposals[0].comparison, '');
  equal(malformed.proposals[1].comparison, '');

  proposals = [{}];
  const fallback = await remixThemes(request, config);
  equal(fallback.mode, 'fallback');
  ok(fallback.proposals.every(p => p.comparison === undefined));
});

test('planProjectTasks fallback extracts up to 3 initial features for HUMAN_TEAM and SOLO_AGENTS', async t => {
  const config = { baseUrl: 'http://localhost', apiKey: 'test' };
  t.mock.method(globalThis, 'fetch', async () =>
    Response.json({ choices: [{ message: { content: JSON.stringify({ tasks: [] }) } }] }),
  );

  const descriptionWithFeatures = [
    '把判断装进时间胶囊，到期再回看当时的想法。',
    '首版功能　写下此刻的判断、 、写下此刻的判断、选择解锁日期、到期对比两次想法、多余第四项',
    '补充：课设展示版本',
  ].join('\n');

  const baseInput = {
    projectName: '时间判断胶囊',
    description: descriptionWithFeatures,
    platform: 'ANDROID' as const,
    durationTag: 'COURSE_2W' as const,
    moodboardTitles: ['纸感时间轴'],
    agentRoles: [],
    memberNicknames: ['林同学', '陈同学'],
  };

  const humanWithMembers = await planProjectTasks(
    { ...baseInput, collabMode: 'HUMAN_TEAM' as const },
    config,
  );
  equal(humanWithMembers.mode, 'fallback');
  equal(humanWithMembers.tasks.length, 3);
  match(humanWithMembers.tasks[0].title, /写下此刻的判断/);
  match(humanWithMembers.tasks[1].title, /选择解锁日期/);
  match(humanWithMembers.tasks[2].title, /到期对比两次想法/);
  deepEqual(
    humanWithMembers.tasks.map((task) => task.assigneeLabel),
    ['林同学', '陈同学', '林同学'],
  );

  const humanUnassigned = await planProjectTasks(
    { ...baseInput, collabMode: 'HUMAN_TEAM' as const, memberNicknames: [] },
    config,
  );
  equal(humanUnassigned.mode, 'fallback');
  equal(humanUnassigned.tasks.length, 3);
  deepEqual(
    humanUnassigned.tasks.map((task) => task.assigneeLabel),
    ['待认领', '待认领', '待认领'],
  );

  const solo = await planProjectTasks(
    { ...baseInput, collabMode: 'SOLO_AGENTS' as const },
    config,
  );
  equal(solo.mode, 'fallback');
  equal(solo.tasks.length, 5);
  deepEqual(
    solo.tasks.map((task) => task.assigneeLabel),
    ['Architect', 'Worker-A', 'Worker-B', 'Reviewer', 'Integrator'],
  );
  for (const task of solo.tasks) {
    ok(task.title.length < 120);
  }
  const dataTask = solo.tasks[1];
  const uiTask = solo.tasks[2];
  for (const feature of ['写下此刻的判断', '选择解锁日期', '到期对比两次想法']) {
    match(dataTask.title, new RegExp(feature));
    match(uiTask.title, new RegExp(feature));
    match(dataTask.agentBrief ?? '', new RegExp(feature));
    match(uiTask.agentBrief ?? '', new RegExp(feature));
  }
  match(dataTask.agentBrief ?? '', /验收标准/);
  match(uiTask.agentBrief ?? '', /验收标准/);

  const humanLegacy = await planProjectTasks(
    { ...baseInput, description: '没有首版功能独立行的普通项目说明', collabMode: 'HUMAN_TEAM' as const },
    config,
  );
  equal(humanLegacy.mode, 'fallback');
  equal(humanLegacy.tasks.length, 4);
  match(humanLegacy.tasks[0].title, /数据库与 API/);

  const soloLegacy = await planProjectTasks(
    { ...baseInput, description: '没有首版功能独立行的普通项目说明', collabMode: 'SOLO_AGENTS' as const },
    config,
  );
  equal(soloLegacy.mode, 'fallback');
  equal(soloLegacy.tasks.length, 5);
  equal(soloLegacy.tasks[1].title, 'P1 并行切片 A：数据与核心服务');
  equal(soloLegacy.tasks[2].title, 'P1 并行切片 B：界面与交互动效');
});
