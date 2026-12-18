import { z } from 'zod';

export const AGENT_WORK_MARKER = 'LGWORK1:';
export const MAX_AGENT_WORK_TASKS = 100;
export const MAX_TASK_TITLE_LENGTH = 120;
export const MAX_ASSIGNEE_LABEL_LENGTH = 50;
export const MAX_AGENT_BRIEF_LENGTH = 12000;
export const MAX_AGENT_WORK_REQUEST_BRIEF_TOTAL =
  MAX_AGENT_WORK_TASKS * MAX_AGENT_BRIEF_LENGTH * 2;
export const MAX_AGENT_KEY_LENGTH = 64;

export type AgentPriority = 'MVP' | 'BONUS';

export class AgentWorkError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(message: string, status = 400, code = 'AGENT_WORK_INVALID') {
    super(message);
    this.name = 'AgentWorkError';
    this.status = status;
    this.code = code;
  }
}

const prioritySchema = z.union([z.literal('MVP'), z.literal('BONUS')]);

export const agentWorkTaskSchema = z.object({
  id: z.number().int().refine((value) => value !== 0, '任务 ID 无效'),
  title: z
    .string()
    .trim()
    .min(1, '请填写任务标题')
    .max(MAX_TASK_TITLE_LENGTH, `任务标题不能超过 ${MAX_TASK_TITLE_LENGTH} 字`),
  priority: prioritySchema.default('MVP'),
  isDone: z.boolean().default(false),
  assigneeType: z
    .string()
    .optional()
    .default('AGENT')
    .refine((value) => value === 'AGENT', '仅支持 AGENT 类型任务'),
  assigneeLabel: z
    .string()
    .trim()
    .min(1, '请填写执行者标签')
    .max(MAX_ASSIGNEE_LABEL_LENGTH, `执行者标签不能超过 ${MAX_ASSIGNEE_LABEL_LENGTH} 字`)
    .default('UI Agent'),
  agentBrief: z
    .string()
    .max(MAX_AGENT_BRIEF_LENGTH, `任务简述不能超过 ${MAX_AGENT_BRIEF_LENGTH} 字`)
    .nullable()
    .optional()
    .default(null),
  dependsOnTaskId: z.number().int().nullable().optional().default(null),
  sortOrder: z.number().int().optional().default(0),
});

export const agentWorkRequestSchema = z
  .object({
    expected: z
      .array(agentWorkTaskSchema)
      .max(MAX_AGENT_WORK_TASKS, `expected 任务数量不能超过 ${MAX_AGENT_WORK_TASKS}`),
    tasks: z
      .array(agentWorkTaskSchema)
      .max(MAX_AGENT_WORK_TASKS, `任务数量不能超过 ${MAX_AGENT_WORK_TASKS}`),
  })
  .superRefine((value, ctx) => {
    const totalBriefLength = [...value.expected, ...value.tasks].reduce(
      (sum, task) => sum + (task.agentBrief?.length ?? 0),
      0,
    );
    if (totalBriefLength > MAX_AGENT_WORK_REQUEST_BRIEF_TOTAL) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: `任务简述总长度不能超过 ${MAX_AGENT_WORK_REQUEST_BRIEF_TOTAL} 字`,
      });
    }
  });

export type AgentWorkTaskDto = z.infer<typeof agentWorkTaskSchema>;
export type AgentWorkRequestDto = z.infer<typeof agentWorkRequestSchema>;

export interface AgentBriefMarker {
  key: string;
  dependencies: string[];
}

export type ParsedAgentBrief =
  | { kind: 'manual' }
  | { kind: 'generated'; marker: AgentBriefMarker; text: string }
  | { kind: 'invalid'; reason: string };

/**
 * agentBrief 首行必须是 LGWORK1:{"key":"...","dependencies":[...]}。
 * 非 LGWORK1: 开头视为手工任务；LGWORK1: 开头但格式错误视为 invalid。
 */
export function parseAgentBrief(brief: string | null | undefined): ParsedAgentBrief {
  if (brief === null || brief === undefined || !brief.startsWith(AGENT_WORK_MARKER)) {
    return { kind: 'manual' };
  }
  const firstBreak = brief.indexOf('\n');
  const rawFirstLine = firstBreak === -1 ? brief : brief.slice(0, firstBreak);
  const firstLine = rawFirstLine.endsWith('\r') ? rawFirstLine.slice(0, -1) : rawFirstLine;
  const text = firstBreak === -1 ? '' : brief.slice(firstBreak + 1);
  const jsonText = firstLine.slice(AGENT_WORK_MARKER.length);
  if (!jsonText) return { kind: 'invalid', reason: 'agentBrief 缺少 LGWORK1 JSON' };

  let decoded: unknown;
  try {
    decoded = JSON.parse(jsonText);
  } catch {
    return { kind: 'invalid', reason: 'agentBrief 首行 JSON 无效' };
  }
  if (typeof decoded !== 'object' || decoded === null || Array.isArray(decoded)) {
    return { kind: 'invalid', reason: 'agentBrief 标记必须是 JSON 对象' };
  }
  const record = decoded as Record<string, unknown>;
  const key = record.key;
  const dependencies = record.dependencies;
  if (typeof key !== 'string' || !key.trim() || key.length > MAX_AGENT_KEY_LENGTH) {
    return { kind: 'invalid', reason: '任务 key 无效' };
  }
  if (!Array.isArray(dependencies)) {
    return { kind: 'invalid', reason: '任务 dependencies 必须是字符串数组' };
  }
  const normalizedDependencies: string[] = [];
  for (const dependency of dependencies) {
    if (
      typeof dependency !== 'string' ||
      !dependency.trim() ||
      dependency.length > MAX_AGENT_KEY_LENGTH
    ) {
      return { kind: 'invalid', reason: '任务 dependencies 含无效 key' };
    }
    normalizedDependencies.push(dependency);
  }
  return {
    kind: 'generated',
    marker: { key, dependencies: normalizedDependencies },
    text,
  };
}

export function isGeneratedAgentBrief(brief: string | null | undefined): boolean {
  return parseAgentBrief(brief).kind === 'generated';
}

export interface AgentWorkTaskSnapshot {
  id: number;
  title: string;
  priority: AgentPriority;
  isDone: boolean;
  assigneeLabel: string;
  agentBrief: string | null;
  dependsOnTaskId: number | null;
  sortOrder: number;
}

export interface AgentWorkPlanTask {
  sourceId: number;
  key: string;
  title: string;
  priority: AgentPriority;
  isDone: boolean;
  assigneeLabel: string;
  agentBrief: string;
  sortOrder: number;
  dependencyKeys: string[];
}

export interface AgentWorkSyncPlan {
  deleteTaskIds: number[];
  desired: AgentWorkPlanTask[];
  preserveManualIds: number[];
}

const LEGACY_TEMPLATE_RULES: ReadonlyArray<{ prefix: string; roles: ReadonlyArray<string> }> = [
  { prefix: 'P0 冻结 Spec', roles: ['Architect'] },
  { prefix: 'P1 并行切片', roles: ['Worker-A', 'Worker-B'] },
  { prefix: 'P2 全新上下文', roles: ['Reviewer'] },
  { prefix: 'P3 Worktree', roles: ['Integrator'] },
];

const LEGACY_TEMPLATE_MARKERS = ['[模式]', '[Worktree]', '[独占目录]', '[执行要求]'];

export function isLegacyFiveRoleTemplateTask(
  task: Pick<AgentWorkTaskSnapshot, 'title' | 'assigneeLabel' | 'agentBrief'>,
): boolean {
  if (parseAgentBrief(task.agentBrief).kind !== 'manual') return false;
  const brief = task.agentBrief ?? '';
  const hasMarker = LEGACY_TEMPLATE_MARKERS.some(
    (marker) => brief.includes(marker) || task.title.includes(marker),
  );
  if (!hasMarker) return false;
  const rule = LEGACY_TEMPLATE_RULES.find((entry) => task.title.startsWith(entry.prefix));
  if (!rule) return false;
  return rule.roles.includes(task.assigneeLabel.trim());
}

function conflictError(): AgentWorkError {
  return new AgentWorkError('任务已被修改，请刷新后重试', 409, 'AGENT_WORK_CONFLICT');
}

function assertExpectedSnapshot(
  current: ReadonlyArray<AgentWorkTaskSnapshot>,
  expected: ReadonlyArray<AgentWorkTaskDto>,
): void {
  if (expected.length > MAX_AGENT_WORK_TASKS) {
    throw new AgentWorkError(`expected 任务数量不能超过 ${MAX_AGENT_WORK_TASKS}`, 400);
  }
  const expectedById = new Map<number, AgentWorkTaskDto>();
  for (const entry of expected) {
    if (entry.id <= 0) throw new AgentWorkError('expected 任务 ID 无效', 400);
    if (expectedById.has(entry.id)) throw new AgentWorkError('expected 任务 ID 重复', 400);
    expectedById.set(entry.id, entry);
  }
  if (current.length !== expected.length) throw conflictError();
  for (const existing of current) {
    const snapshot = expectedById.get(existing.id);
    if (!snapshot) throw conflictError();
    const hasChanged =
      existing.title !== snapshot.title ||
      existing.priority !== snapshot.priority ||
      existing.assigneeLabel !== snapshot.assigneeLabel ||
      existing.isDone !== snapshot.isDone ||
      (existing.agentBrief ?? null) !== (snapshot.agentBrief ?? null);
    if (hasChanged) throw conflictError();
  }
}

function assertDependenciesValid(desired: ReadonlyArray<AgentWorkPlanTask>): void {
  const keyToTask = new Map<string, AgentWorkPlanTask>();
  for (const task of desired) {
    if (keyToTask.has(task.key)) throw new AgentWorkError('任务 key 不能重复', 400);
    keyToTask.set(task.key, task);
  }
  for (const task of desired) {
    for (const dependencyKey of task.dependencyKeys) {
      if (!keyToTask.has(dependencyKey)) {
        throw new AgentWorkError(`任务依赖不存在: ${dependencyKey}`, 400);
      }
    }
  }
  const visitState = new Map<string, 1 | 2>();
  const visit = (key: string): void => {
    const state = visitState.get(key);
    if (state === 1) throw new AgentWorkError('任务依赖存在环', 400);
    if (state === 2) return;
    visitState.set(key, 1);
    const task = keyToTask.get(key);
    if (task) {
      for (const dependencyKey of task.dependencyKeys) visit(dependencyKey);
    }
    visitState.set(key, 2);
  };
  for (const key of keyToTask.keys()) visit(key);
}

function buildDesiredPlanTask(
  sourceId: number,
  item: AgentWorkTaskDto,
  index: number,
  computedIsDone: boolean,
  marker: AgentBriefMarker,
): AgentWorkPlanTask {
  return {
    sourceId,
    key: marker.key,
    title: item.title,
    priority: item.priority,
    isDone: computedIsDone,
    assigneeLabel: item.assigneeLabel,
    agentBrief: item.agentBrief ?? '',
    sortOrder: index,
    dependencyKeys: marker.dependencies,
  };
}

export function planAgentWorkSync(input: {
  currentAgentTasks: ReadonlyArray<AgentWorkTaskSnapshot>;
  expected: ReadonlyArray<AgentWorkTaskDto>;
  tasks: ReadonlyArray<AgentWorkTaskDto>;
}): AgentWorkSyncPlan {
  const { currentAgentTasks, expected, tasks } = input;
  if (tasks.length > MAX_AGENT_WORK_TASKS) {
    throw new AgentWorkError(`任务数量不能超过 ${MAX_AGENT_WORK_TASKS}`, 400);
  }
  assertExpectedSnapshot(currentAgentTasks, expected);

  const currentById = new Map(currentAgentTasks.map((task) => [task.id, task]));
  const generatedCurrentIds = new Set<number>();
  const legacyCurrentIds = new Set<number>();
  const manualIds = new Set<number>();
  for (const task of currentAgentTasks) {
    if (parseAgentBrief(task.agentBrief).kind === 'generated') {
      generatedCurrentIds.add(task.id);
    } else if (isLegacyFiveRoleTemplateTask(task)) {
      legacyCurrentIds.add(task.id);
    } else {
      manualIds.add(task.id);
    }
  }

  const proposedIds = new Set<number>();
  const desired: AgentWorkPlanTask[] = [];
  const keptGeneratedIds = new Set<number>();
  const keptLegacyIds = new Set<number>();

  for (let index = 0; index < tasks.length; index += 1) {
    const item = tasks[index];
    if (item.id === 0) throw new AgentWorkError('任务 ID 无效', 400);
    if (proposedIds.has(item.id)) throw new AgentWorkError('任务 ID 重复', 400);
    proposedIds.add(item.id);
    if (item.id > 0) {
      const existing = currentById.get(item.id);
      if (!existing) {
        throw new AgentWorkError('任务 ID 不属于当前项目 AGENT 任务', 400);
      }
      if (!generatedCurrentIds.has(item.id)) {
        if (legacyCurrentIds.has(item.id)) {
          keptLegacyIds.add(item.id);
          continue;
        }
        // 非 LGWORK1 手工任务：无论是否出现在 tasks 中，都保持原样。
        manualIds.add(item.id);
        continue;
      }
      if (typeof item.agentBrief !== 'string') {
        throw new AgentWorkError('既有自动任务必须保留 LGWORK1 标记', 400);
      }
      const parsed = parseAgentBrief(item.agentBrief);
      if (parsed.kind !== 'generated') {
        throw new AgentWorkError(
          parsed.kind === 'invalid' ? parsed.reason : '既有自动任务必须保留 LGWORK1 标记',
          400,
        );
      }
      if (item.isDone && !existing.isDone) {
        throw new AgentWorkError('不能自动完成任务', 400);
      }
      const computedIsDone = existing.isDone ? item.isDone : false;
      desired.push(buildDesiredPlanTask(item.id, item, desired.length, computedIsDone, parsed.marker));
      keptGeneratedIds.add(item.id);
      continue;
    }
    if (item.isDone) throw new AgentWorkError('新增任务默认未完成，不能自动完成', 400);
    if (typeof item.agentBrief !== 'string') {
      throw new AgentWorkError('新增自动任务必须包含 LGWORK1 标记', 400);
    }
    const parsed = parseAgentBrief(item.agentBrief);
    if (parsed.kind !== 'generated') {
      throw new AgentWorkError(
        parsed.kind === 'invalid' ? parsed.reason : '新增自动任务必须包含 LGWORK1 标记',
        400,
      );
    }
    desired.push(buildDesiredPlanTask(item.id, item, desired.length, false, parsed.marker));
  }

  assertDependenciesValid(desired);
  if (manualIds.size + keptLegacyIds.size + desired.length > MAX_AGENT_WORK_TASKS) {
    throw new AgentWorkError(`任务数量不能超过 ${MAX_AGENT_WORK_TASKS}`, 400);
  }

  const deleteTaskIds = currentAgentTasks
    .filter(
      (task) =>
        (generatedCurrentIds.has(task.id) && !keptGeneratedIds.has(task.id)) ||
        (legacyCurrentIds.has(task.id) && !keptLegacyIds.has(task.id)),
    )
    .map((task) => task.id);
  return {
    deleteTaskIds,
    desired,
    preserveManualIds: Array.from(manualIds),
  };
}

export interface AutoTaskDependencyLike {
  id: number;
  isDone: boolean;
  assigneeType: string;
  agentBrief: string | null;
  dependsOnTaskId: number | null;
}

/**
 * 撤销上游完成状态时，找出需要联动还原为未完成的已完成下游自动任务。
 * 仅处理 AGENT 类型且带 LGWORK1 标记的任务，避免影响真人或手工任务。
 */
export function collectDownstreamAutoTaskIds(
  revokedTaskId: number,
  tasks: ReadonlyArray<AutoTaskDependencyLike>,
): number[] {
  const byId = new Map(tasks.map((task) => [task.id, task]));
  if (!byId.has(revokedTaskId)) return [];
  const revokedIds = new Set<number>([revokedTaskId]);
  const revokedKeys = new Set<string>();
  const rememberKey = (task: AutoTaskDependencyLike): string | null => {
    const parsed = parseAgentBrief(task.agentBrief);
    if (parsed.kind !== 'generated') return null;
    revokedKeys.add(parsed.marker.key);
    return parsed.marker.key;
  };
  rememberKey(byId.get(revokedTaskId)!);

  const revertedIds: number[] = [];
  let progressed = true;
  while (progressed) {
    progressed = false;
    for (const task of tasks) {
      if (revokedIds.has(task.id)) continue;
      if (!task.isDone || task.assigneeType !== 'AGENT') continue;
      const parsed = parseAgentBrief(task.agentBrief);
      if (parsed.kind !== 'generated') continue;
      const dependsByForeignKey =
        task.dependsOnTaskId !== null && revokedIds.has(task.dependsOnTaskId);
      const dependsByKey = parsed.marker.dependencies.some((key) => revokedKeys.has(key));
      if (!dependsByForeignKey && !dependsByKey) continue;
      revokedIds.add(task.id);
      rememberKey(task);
      revertedIds.push(task.id);
      progressed = true;
    }
  }
  return revertedIds;
}

export interface DependencyTaskLike {
  id: number;
  isDone: boolean;
  agentBrief: string | null;
  dependsOnTaskId: number | null;
}

export interface UnfinishedPrerequisites {
  blockers: DependencyTaskLike[];
  missingDependencyIds: number[];
  missingDependencyKeys: string[];
  hasUnfinished: boolean;
}

export function getUnfinishedPrerequisites(
  target: DependencyTaskLike,
  projectTasks: ReadonlyArray<DependencyTaskLike>,
): UnfinishedPrerequisites {
  const byId = new Map(projectTasks.map((task) => [task.id, task]));
  const blockers = new Map<number, DependencyTaskLike>();
  const missingDependencyIds: number[] = [];
  const missingDependencyKeys: string[] = [];

  if (target.dependsOnTaskId !== null) {
    const dependency = byId.get(target.dependsOnTaskId);
    if (!dependency) {
      missingDependencyIds.push(target.dependsOnTaskId);
    } else if (!dependency.isDone) {
      blockers.set(dependency.id, dependency);
    }
  }

  const parsedTarget = parseAgentBrief(target.agentBrief);
  if (parsedTarget.kind === 'generated') {
    const keyToTask = new Map<string, DependencyTaskLike>();
    for (const task of projectTasks) {
      const parsed = parseAgentBrief(task.agentBrief);
      if (parsed.kind === 'generated' && !keyToTask.has(parsed.marker.key)) {
        keyToTask.set(parsed.marker.key, task);
      }
    }
    for (const dependencyKey of parsedTarget.marker.dependencies) {
      const dependency = keyToTask.get(dependencyKey);
      if (!dependency) {
        missingDependencyKeys.push(dependencyKey);
      } else if (!dependency.isDone) {
        blockers.set(dependency.id, dependency);
      }
    }
  }

  const blockerList = Array.from(blockers.values());
  return {
    blockers: blockerList,
    missingDependencyIds,
    missingDependencyKeys,
    hasUnfinished:
      blockerList.length > 0 ||
      missingDependencyIds.length > 0 ||
      missingDependencyKeys.length > 0,
  };
}

export function hasUnfinishedPrerequisite(
  target: DependencyTaskLike,
  projectTasks: ReadonlyArray<DependencyTaskLike>,
): boolean {
  return getUnfinishedPrerequisites(target, projectTasks).hasUnfinished;
}
