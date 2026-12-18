import test from 'node:test';
import assert from 'node:assert/strict';
import {
  AGENT_WORK_MARKER,
  AgentWorkError,
  AgentWorkTaskDto,
  AgentWorkTaskSnapshot,
  MAX_AGENT_BRIEF_LENGTH,
  MAX_AGENT_WORK_TASKS,
  agentWorkRequestSchema,
  agentWorkTaskSchema,
  collectDownstreamAutoTaskIds,
  getUnfinishedPrerequisites,
  hasUnfinishedPrerequisite,
  parseAgentBrief,
  planAgentWorkSync,
} from '../src/services/agentWork';

function makeTask(
  overrides: Partial<AgentWorkTaskDto> & { id: number },
): AgentWorkTaskDto {
  return agentWorkTaskSchema.parse({
    id: overrides.id,
    title: overrides.title,
    assigneeLabel: overrides.assigneeLabel,
    priority: overrides.priority,
    isDone: overrides.isDone,
    assigneeType: overrides.assigneeType,
    agentBrief: overrides.agentBrief,
    dependsOnTaskId: overrides.dependsOnTaskId,
    sortOrder: overrides.sortOrder,
  });
}

function makeBrief(key: string, dependencies: string[] = [], summary = '拆分接口'): string {
  return `${AGENT_WORK_MARKER}${JSON.stringify({ key, dependencies })}\n${summary}`;
}

function makeSnapshot(
  id: number,
  overrides: Partial<AgentWorkTaskSnapshot> = {},
): AgentWorkTaskSnapshot {
  return {
    id,
    title: `任务${id}`,
    priority: 'MVP',
    isDone: false,
    assigneeLabel: 'UI Agent',
    agentBrief: null,
    dependsOnTaskId: null,
    sortOrder: 1,
    ...overrides,
  };
}

function snapshotToDto(snapshot: AgentWorkTaskSnapshot): AgentWorkTaskDto {
  return makeTask({
    id: snapshot.id,
    title: snapshot.title,
    priority: snapshot.priority,
    isDone: snapshot.isDone,
    assigneeLabel: snapshot.assigneeLabel,
    agentBrief: snapshot.agentBrief,
    dependsOnTaskId: snapshot.dependsOnTaskId,
    sortOrder: snapshot.sortOrder,
  });
}

function expectAgentWorkError(
  run: () => void,
  expectedStatus: number,
  expectedCode?: string,
): void {
  assert.throws(run, (error: unknown) => {
    assert.ok(error instanceof AgentWorkError);
    assert.equal(error.status, expectedStatus);
    if (expectedCode) assert.equal(error.code, expectedCode);
    return true;
  });
}

test('parseAgentBrief distinguishes manual, generated and invalid briefs', () => {
  assert.deepEqual(parseAgentBrief(null), { kind: 'manual' });
  assert.deepEqual(parseAgentBrief('手工任务'), { kind: 'manual' });

  const parsed = parseAgentBrief(makeBrief('api', ['spec'], '实现接口'));
  assert.equal(parsed.kind, 'generated');
  if (parsed.kind === 'generated') {
    assert.deepEqual(parsed.marker, { key: 'api', dependencies: ['spec'] });
    assert.equal(parsed.text, '实现接口');
  }

  assert.equal(parseAgentBrief(`${AGENT_WORK_MARKER}{bad`).kind, 'invalid');
  assert.equal(parseAgentBrief(`${AGENT_WORK_MARKER}[]`).kind, 'invalid');
  assert.equal(
    parseAgentBrief(`${AGENT_WORK_MARKER}${JSON.stringify({ key: 'a', dependencies: [1] })}`).kind,
    'invalid',
  );
});

test('request schema applies AGENT task defaults and rejects unsafe input', () => {
  const parsed = agentWorkRequestSchema.parse({
    expected: [],
    tasks: [{ id: -1, title: '新任务', assigneeLabel: 'Backend Agent' }],
  });
  const [task] = parsed.tasks;
  assert.equal(task.priority, 'MVP');
  assert.equal(task.isDone, false);
  assert.equal(task.assigneeType, 'AGENT');
  assert.equal(task.agentBrief, null);
  assert.equal(task.dependsOnTaskId, null);
  assert.equal(task.sortOrder, 0);

  assert.equal(
    agentWorkRequestSchema.safeParse({
      expected: [],
      tasks: [{ id: -1, title: 'x', assigneeLabel: 'UI', assigneeType: 'HUMAN' }],
    }).success,
    false,
  );
  assert.equal(
    agentWorkRequestSchema.safeParse({
      expected: [],
      tasks: [{ id: -1, title: 'x'.repeat(121), assigneeLabel: 'UI' }],
    }).success,
    false,
  );
  assert.equal(
    agentWorkRequestSchema.safeParse({
      expected: [],
      tasks: [{ id: -1, title: 'x', assigneeLabel: 'UI', agentBrief: 'a'.repeat(MAX_AGENT_BRIEF_LENGTH + 1) }],
    }).success,
    false,
  );
  assert.equal(
    agentWorkRequestSchema.safeParse({
      expected: [],
      tasks: Array.from({ length: MAX_AGENT_WORK_TASKS + 1 }, (_, index) => ({
        id: -(index + 1),
        title: 'x',
        assigneeLabel: 'UI',
      })),
    }).success,
    false,
  );
});

test('planAgentWorkSync creates negative id tasks in array order with defaults', () => {
  const plan = planAgentWorkSync({
    currentAgentTasks: [],
    expected: [],
    tasks: [
      makeTask({
        id: -2,
        title: '第二',
        assigneeLabel: 'Backend Agent',
        priority: 'BONUS',
        agentBrief: makeBrief('b', ['a']),
      }),
      makeTask({ id: -1, title: '第一', assigneeLabel: 'UI Agent', agentBrief: makeBrief('a') }),
    ],
  });
  assert.deepEqual(plan.deleteTaskIds, []);
  assert.deepEqual(plan.preserveManualIds, []);
  assert.deepEqual(
    plan.desired.map((task) => ({ sourceId: task.sourceId, key: task.key, sortOrder: task.sortOrder })),
    [
      { sourceId: -2, key: 'b', sortOrder: 0 },
      { sourceId: -1, key: 'a', sortOrder: 1 },
    ],
  );
  assert.equal(plan.desired[0].priority, 'BONUS');
  assert.equal(plan.desired[1].priority, 'MVP');
  assert.equal(plan.desired[0].isDone, false);
  assert.deepEqual(plan.desired[0].dependencyKeys, ['a']);
});

test('planAgentWorkSync protects manual tasks and deletes omitted generated tasks', () => {
  const manual = makeSnapshot(5, { title: '手工任务', agentBrief: '手工说明', isDone: true });
  const generated = makeSnapshot(6, { title: '自动任务', agentBrief: makeBrief('auto') });
  const current = [manual, generated];
  const expected = current.map(snapshotToDto);
  const plan = planAgentWorkSync({
    currentAgentTasks: current,
    expected,
    tasks: [makeTask({ id: 5, title: '恶意修改', isDone: false, agentBrief: null })],
  });
  assert.deepEqual(plan.deleteTaskIds, [6]);
  assert.deepEqual(plan.preserveManualIds, [5]);
  assert.deepEqual(plan.desired, []);
});

test('planAgentWorkSync keeps manual task included unchanged and allows only done-to-undone', () => {
  const manual = makeSnapshot(5, { agentBrief: '手工说明', isDone: true });
  const generatedDone = makeSnapshot(6, {
    title: '已完成自动任务',
    agentBrief: makeBrief('a'),
    isDone: true,
  });
  const generatedTodo = makeSnapshot(7, {
    title: '未完成自动任务',
    agentBrief: makeBrief('b'),
    isDone: false,
  });
  const current = [manual, generatedDone, generatedTodo];
  const expected = current.map(snapshotToDto);
  const plan = planAgentWorkSync({
    currentAgentTasks: current,
    expected,
    tasks: [
      makeTask({ id: 5, title: '想手改', isDone: false, agentBrief: '想改说明' }),
      makeTask({
        id: 6,
        title: '已完成自动任务',
        assigneeLabel: 'UI Agent',
        isDone: false,
        agentBrief: makeBrief('a'),
      }),
      makeTask({
        id: 7,
        title: '未完成自动任务',
        assigneeLabel: 'UI Agent',
        isDone: false,
        agentBrief: makeBrief('b'),
      }),
    ],
  });
  assert.deepEqual(plan.preserveManualIds, [5]);
  assert.equal(plan.desired.length, 2);
  assert.equal(plan.desired[0].sourceId, 6);
  assert.equal(plan.desired[0].isDone, false);
  assert.equal(plan.desired[1].isDone, false);
  assert.deepEqual(plan.deleteTaskIds, []);

  const completedAgain = planAgentWorkSync({
    currentAgentTasks: current,
    expected,
    tasks: [
      makeTask({
        id: 6,
        title: '已完成自动任务',
        assigneeLabel: 'UI Agent',
        isDone: true,
        agentBrief: makeBrief('a'),
      }),
    ],
  });
  assert.equal(completedAgain.desired[0].isDone, true);
});

test('planAgentWorkSync rejects auto-completing new or unfinished tasks', () => {
  const existing = makeSnapshot(1, { agentBrief: makeBrief('a'), isDone: false });
  const expected = [snapshotToDto(existing)];
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [
          makeTask({
            id: -1,
            title: '新任务',
            assigneeLabel: 'UI Agent',
            isDone: true,
            agentBrief: makeBrief('new'),
          }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [existing],
        expected,
        tasks: [
          makeTask({
            id: 1,
            title: existing.title,
            assigneeLabel: existing.assigneeLabel,
            isDone: true,
            agentBrief: existing.agentBrief,
          }),
        ],
      }),
    400,
  );
});

test('assigneeLabel defaults to UI Agent when omitted but rejects blank and overly long values', () => {
  const parsed = agentWorkTaskSchema.parse({ id: -1, title: '缺省执行者' });
  assert.equal(parsed.assigneeLabel, 'UI Agent');
  assert.equal(
    agentWorkTaskSchema.safeParse({ id: -1, title: '空白', assigneeLabel: '   ' }).success,
    false,
  );
  assert.equal(
    agentWorkTaskSchema.safeParse({
      id: -1,
      title: '过长',
      assigneeLabel: 'x'.repeat(51),
    }).success,
    false,
  );
});

test('planAgentWorkSync rejects stale expected snapshots with 409', () => {
  const current = [
    makeSnapshot(1, { title: '原标题', agentBrief: makeBrief('a'), isDone: true }),
    makeSnapshot(2, { title: '手工', agentBrief: null, priority: 'BONUS' }),
  ];
  const expected = current.map(snapshotToDto);
  const fields: Array<Partial<AgentWorkTaskDto>> = [
    { title: '被改标题' },
    { priority: 'BONUS' },
    { assigneeLabel: '别人' },
    { isDone: false },
    { agentBrief: '被改说明' },
  ];
  for (const field of fields) {
    const stale = expected.map((entry) => ({ ...entry }));
    stale[0] = makeTask({ ...stale[0], ...field });
    expectAgentWorkError(
      () =>
        planAgentWorkSync({
          currentAgentTasks: current,
          expected: [stale[0], stale[1]],
          tasks: [],
        }),
      409,
      'AGENT_WORK_CONFLICT',
    );
  }
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: current,
        expected: [expected[0]],
        tasks: [],
      }),
    409,
    'AGENT_WORK_CONFLICT',
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: current,
        expected: [...expected, makeTask({ id: 99, title: '额外', assigneeLabel: 'UI' })],
        tasks: [],
      }),
    409,
    'AGENT_WORK_CONFLICT',
  );
});

test('planAgentWorkSync upgrades legacy five-role templates but preserves ordinary manual tasks', () => {
  const legacy = [
    makeSnapshot(11, {
      title: 'P0 冻结 Spec 与验收标准',
      assigneeLabel: 'Architect',
      agentBrief: '[模式] 冻结规范',
    }),
    makeSnapshot(12, {
      title: 'P1 并行切片 实现 A',
      assigneeLabel: 'Worker-A',
      agentBrief: '[独占目录] 切片 A',
    }),
    makeSnapshot(13, {
      title: 'P1 并行切片 实现 B',
      assigneeLabel: 'Worker-B',
      agentBrief: '[执行要求] 切片 B',
    }),
    makeSnapshot(14, {
      title: 'P2 全新上下文 评审',
      assigneeLabel: 'Reviewer',
      agentBrief: '[模式] 独立评审',
    }),
    makeSnapshot(15, {
      title: 'P3 Worktree 集成',
      assigneeLabel: 'Integrator',
      agentBrief: '[Worktree] 合并集成',
    }),
  ];
  const wrongRole = makeSnapshot(16, {
    title: 'P0 冻结 Spec 手工',
    assigneeLabel: 'Worker-A',
    agentBrief: '[模式] 手写内容',
  });
  const noMarker = makeSnapshot(17, {
    title: 'P1 并行切片 手工',
    assigneeLabel: 'Worker-B',
    agentBrief: '普通手工说明',
  });
  const manualOmitted = makeSnapshot(18, {
    title: '普通手工任务',
    assigneeLabel: 'UI Agent',
    agentBrief: '手工备注',
  });
  const manualIncluded = makeSnapshot(19, {
    title: '另一个手工任务',
    assigneeLabel: 'Backend Agent',
    agentBrief: null,
  });
  const current = [...legacy, wrongRole, noMarker, manualOmitted, manualIncluded];
  const expected = current.map(snapshotToDto);
  const plan = planAgentWorkSync({
    currentAgentTasks: current,
    expected,
    tasks: [
      makeTask({ id: 19, title: '想修改', assigneeLabel: '改角色', agentBrief: '想改说明' }),
      makeTask({ id: -1, title: '新自动任务', assigneeLabel: 'UI Agent', agentBrief: makeBrief('new') }),
    ],
  });
  assert.deepEqual(plan.deleteTaskIds, [11, 12, 13, 14, 15]);
  assert.deepEqual(plan.preserveManualIds, [16, 17, 18, 19]);
  assert.deepEqual(
    plan.desired.map((task) => ({ sourceId: task.sourceId, key: task.key, sortOrder: task.sortOrder })),
    [{ sourceId: -1, key: 'new', sortOrder: 0 }],
  );
});

test('collectDownstreamAutoTaskIds reverts completed generated downstream tasks only', () => {
  const tasks = [
    { id: 10, isDone: true, assigneeType: 'HUMAN', agentBrief: null, dependsOnTaskId: null },
    { id: 11, isDone: true, assigneeType: 'AGENT', agentBrief: makeBrief('a'), dependsOnTaskId: 10 },
    { id: 12, isDone: true, assigneeType: 'AGENT', agentBrief: makeBrief('b', ['a']), dependsOnTaskId: null },
    { id: 13, isDone: false, assigneeType: 'AGENT', agentBrief: makeBrief('c', ['b']), dependsOnTaskId: 11 },
    { id: 14, isDone: true, assigneeType: 'HUMAN', agentBrief: null, dependsOnTaskId: 11 },
    { id: 15, isDone: true, assigneeType: 'AGENT', agentBrief: '手工自动角色', dependsOnTaskId: 11 },
    { id: 16, isDone: true, assigneeType: 'AGENT', agentBrief: makeBrief('d'), dependsOnTaskId: null },
  ];
  assert.deepEqual(collectDownstreamAutoTaskIds(10, tasks), [11, 12]);
});

test('planAgentWorkSync validates ids, markers and dependencies', () => {
  const existing = makeSnapshot(1, { agentBrief: makeBrief('a') });
  const expected = [snapshotToDto(existing)];

  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [existing],
        expected,
        tasks: [makeTask({ id: 99, title: '外部', assigneeLabel: 'UI', agentBrief: makeBrief('x') })],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [
          makeTask({ id: -1, title: 'a', assigneeLabel: 'UI', agentBrief: makeBrief('dup') }),
          makeTask({ id: -1, title: 'b', assigneeLabel: 'UI', agentBrief: makeBrief('dup2') }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [
          makeTask({ id: -1, title: 'a', assigneeLabel: 'UI', agentBrief: makeBrief('a') }),
          makeTask({ id: -2, title: 'b', assigneeLabel: 'UI', agentBrief: makeBrief('a') }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [
          makeTask({ id: -1, title: 'a', assigneeLabel: 'UI', agentBrief: makeBrief('a', ['missing']) }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [
          makeTask({ id: -1, title: 'a', assigneeLabel: 'UI', agentBrief: makeBrief('a', ['a']) }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [
          makeTask({ id: -1, title: 'a', assigneeLabel: 'UI', agentBrief: makeBrief('a', ['b']) }),
          makeTask({ id: -2, title: 'b', assigneeLabel: 'UI', agentBrief: makeBrief('b', ['a']) }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [existing],
        expected,
        tasks: [
          makeTask({ id: 1, title: existing.title, assigneeLabel: existing.assigneeLabel, agentBrief: '手工化' }),
        ],
      }),
    400,
  );
  expectAgentWorkError(
    () =>
      planAgentWorkSync({
        currentAgentTasks: [],
        expected: [],
        tasks: [makeTask({ id: -1, title: 'a', assigneeLabel: 'UI', agentBrief: null })],
      }),
    400,
  );
});

test('hasUnfinishedPrerequisite checks DB dependency and marker dependency keys', () => {
  const taskA = {
    id: 1,
    isDone: false,
    agentBrief: makeBrief('a'),
    dependsOnTaskId: null,
  };
  const taskB = {
    id: 2,
    isDone: false,
    agentBrief: makeBrief('b', ['a']),
    dependsOnTaskId: 1,
  };
  const tasks = [taskA, taskB];

  assert.equal(hasUnfinishedPrerequisite(taskB, tasks), true);
  const result = getUnfinishedPrerequisites(taskB, tasks);
  assert.equal(result.hasUnfinished, true);
  assert.deepEqual(result.blockers.map((task) => task.id), [1]);

  assert.equal(hasUnfinishedPrerequisite(taskA, tasks), false);
  assert.equal(
    hasUnfinishedPrerequisite(taskB, [{ ...taskA, isDone: true }, taskB]),
    false,
  );

  const taskC = {
    id: 3,
    isDone: false,
    agentBrief: makeBrief('c'),
    dependsOnTaskId: 1,
  };
  assert.equal(hasUnfinishedPrerequisite(taskC, [taskA, taskC]), true);

  const taskWithMissingKey = {
    id: 4,
    isDone: false,
    agentBrief: makeBrief('d', ['missing']),
    dependsOnTaskId: null,
  };
  assert.equal(hasUnfinishedPrerequisite(taskWithMissingKey, [taskWithMissingKey]), true);
});
