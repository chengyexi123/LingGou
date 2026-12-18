import { taskStats } from '../services/taskStats';
import { Router } from 'express';
import { AssigneeType, CollabMode, DurationTag, MemberRole, Platform, Prisma, TaskPriority } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../lib/prisma';
import { AuthedRequest, fail, ok, requireAuth } from '../middleware/auth';
import { extractAiConfigFromHeaders, planProjectTasks } from '../services/aiService';
import { generateExportContent } from '../services/exportService';
import {
  AgentWorkError,
  agentWorkRequestSchema,
  collectDownstreamAutoTaskIds,
  hasUnfinishedPrerequisite,
  planAgentWorkSync,
} from '../services/agentWork';
import {
  DEFAULT_PAGE_SKILL_SLUG,
  formatPageSkill,
  resolveEffectivePageSkill,
} from '../services/pageSkillService';

const DEFAULT_AGENT_ROLES = ['Architect', 'Worker-A', 'Worker-B', 'Reviewer', 'Integrator'];
const router = Router();
router.use(requireAuth);

function generateInviteCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) {
    out += chars[Math.floor(Math.random() * chars.length)];
  }
  return out;
}

async function assertMembership(projectId: number, userId: number) {
  return prisma.projectMember.findUnique({
    where: { projectId_userId: { projectId, userId } },
  });
}

async function findDefaultPageSkill() {
  return prisma.pageSkill.findUnique({
    where: { slug: DEFAULT_PAGE_SKILL_SLUG },
  });
}

async function fetchFullProject(projectId: number) {
  const project = await prisma.project.findUnique({
    where: { id: projectId },
    include: {
      theme: true,
      layoutTemplate: true,
      pageSkill: true,
      members: {
        include: {
          user: { select: { id: true, nickname: true, account: true, avatarColor: true } },
        },
        orderBy: { joinedAt: 'asc' },
      },
      moodboard: {
        include: {
          uiExample: true,
          addedBy: { select: { id: true, nickname: true } },
        },
        orderBy: { createdAt: 'desc' },
      },
      tasks: {
        orderBy: [{ sortOrder: 'asc' }, { id: 'asc' }],
      },
    },
  });

  if (!project) return null;

  const effectivePageSkill = resolveEffectivePageSkill(
    project.pageSkill,
    project.pageSkill ? null : await findDefaultPageSkill(),
  );
  const { progress } = taskStats(project);

  return {
    id: project.id,
    name: project.name,
    description: project.description,
    platform: project.platform,
    durationTag: project.durationTag,
    collabMode: project.collabMode,
    inviteCode: project.inviteCode,
    ownerId: project.ownerId,
    themeId: project.themeId,
    paletteName: project.paletteName,
    layoutTemplate: project.layoutTemplate
      ? {
          id: project.layoutTemplate.id,
          name: project.layoutTemplate.name,
          platform: project.layoutTemplate.platform,
          structureCode: project.layoutTemplate.structureCode,
          summary: project.layoutTemplate.summary,
          bestFor: project.layoutTemplate.bestFor,
          difficulty: project.layoutTemplate.difficulty,
          recommendedComponents: Array.isArray(project.layoutTemplate.recommendedComponentsJson)
            ? project.layoutTemplate.recommendedComponentsJson.map(String)
            : [],
        }
      : null,
    pageSkill: effectivePageSkill ? formatPageSkill(effectivePageSkill) : null,
    agentRoles: Array.isArray(project.agentRolesJson)
      ? project.agentRolesJson.map(String)
      : DEFAULT_AGENT_ROLES,
    palette:
      Array.isArray(project.paletteOverrideJson) && project.paletteOverrideJson.length >= 4
        ? project.paletteOverrideJson.map(String)
        : ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
    progress,
    members: project.members.map((m) => ({
      userId: m.user.id,
      nickname: m.user.nickname,
      account: m.user.account,
      avatarColor: m.user.avatarColor,
      role: m.role,
    })),
    moodboard: project.moodboard.map((m) => ({
      id: m.id,
      uiExampleId: m.uiExampleId,
      title: m.uiExample.title,
      techStack: m.uiExample.techStack,
      coverImageUrl: m.uiExample.coverImageUrl,
      palette: Array.isArray(m.uiExample.paletteJson) ? m.uiExample.paletteJson : [],
      note: m.note,
      addedBy: m.addedBy.nickname,
    })),
    tasks: project.tasks.map((t) => ({
      id: t.id,
      title: t.title,
      priority: t.priority,
      isDone: t.isDone,
      assigneeType: t.assigneeType,
      assigneeUserId: t.assigneeUserId,
      assigneeLabel: t.assigneeLabel,
      agentBrief: t.agentBrief,
      dependsOnTaskId: t.dependsOnTaskId,
      sortOrder: t.sortOrder,
    })),
    updatedAt: project.updatedAt,
  };
}

router.get('/', async (req: AuthedRequest, res) => {
  const userId = req.user!.userId;
  const memberships = await prisma.projectMember.findMany({
    where: { userId },
    include: {
      project: {
        include: {
          tasks: { select: { isDone: true, assigneeType: true } },
          _count: { select: { members: true, moodboard: true } },
        },
      },
    },
    orderBy: { project: { updatedAt: 'desc' } },
  });

  return ok(
    res,
    memberships.map(({ project }) => {
      return {
        id: project.id,
        name: project.name,
        platform: project.platform,
        durationTag: project.durationTag,
        collabMode: project.collabMode,
        inviteCode: project.inviteCode,
        ...taskStats(project),
        memberCount: project._count.members,
        moodboardCount: project._count.moodboard,
      };
    }),
  );
});

const createProjectSchema = z.object({
  name: z.string().trim().min(1, '请填写项目名称').max(100),
  description: z.string().trim().max(300).default(''),
  platform: z.nativeEnum(Platform).default(Platform.ANDROID),
  durationTag: z.nativeEnum(DurationTag).default(DurationTag.COURSE_2W),
  collabMode: z.nativeEnum(CollabMode).default(CollabMode.SOLO_AGENTS),
  themeId: z.number().int().optional(),
  pageSkillId: z.number().int().nullable().optional(),
});

router.post('/', async (req: AuthedRequest, res) => {
  const parsed = createProjectSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, parsed.error.issues[0]?.message || '创建参数无效');
  }

  const userId = req.user!.userId;
  const data = parsed.data;
  let resolvedPageSkillId: number | null;
  if (typeof data.pageSkillId === 'number') {
    const targetSkill = await prisma.pageSkill.findUnique({ where: { id: data.pageSkillId } });
    if (!targetSkill) return fail(res, 404, '指定的设计规范不存在');
    resolvedPageSkillId = targetSkill.id;
  } else if (data.pageSkillId === null) {
    resolvedPageSkillId = null;
  } else {
    const defaultSkill = await findDefaultPageSkill();
    resolvedPageSkillId = defaultSkill?.id ?? null;
  }

  let desktopLayoutId: number | null | undefined;
  if (data.platform === Platform.DESKTOP) {
    const preferredLayout = await prisma.layoutTemplate.findUnique({
      where: { structureCode: 'DESKTOP_3PANE' },
      select: { id: true },
    });
    desktopLayoutId = preferredLayout?.id ?? null;
  }

  const created = await prisma.project.create({
    data: {
      name: data.name,
      description: data.description,
      platform: data.platform,
      durationTag: data.durationTag,
      collabMode: data.collabMode,
      inviteCode: generateInviteCode(),
      ownerId: userId,
      themeId: data.themeId,
      ...(desktopLayoutId !== undefined ? { layoutTemplateId: desktopLayoutId } : {}),
      pageSkillId: resolvedPageSkillId,
      agentRolesJson: DEFAULT_AGENT_ROLES,
      paletteOverrideJson: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
      members: {
        create: [{ userId, role: MemberRole.OWNER }],
      },
    },
  });

  const full = await fetchFullProject(created.id);
  return ok(res, full);
});

router.post('/join', async (req: AuthedRequest, res) => {
  const inviteCode = String(req.body?.inviteCode || '').trim().toUpperCase();
  if (!inviteCode) return fail(res, 400, '请输入邀请码');

  const project = await prisma.project.findUnique({ where: { inviteCode } });
  if (!project) return fail(res, 404, '未找到该邀请码对应的项目');

  const userId = req.user!.userId;
  const exists = await assertMembership(project.id, userId);
  if (!exists) {
    await prisma.projectMember.create({
      data: { projectId: project.id, userId, role: MemberRole.MEMBER },
    });
  }

  const full = await fetchFullProject(project.id);
  return ok(res, full);
});

router.get('/:id', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  if (!Number.isInteger(projectId)) return fail(res, 400, '无效项目 ID');

  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权访问该项目');

  const full = await fetchFullProject(projectId);
  if (!full) return fail(res, 404, '项目不存在');
  return ok(res, full);
});

const patchProjectSchema = z.object({
  name: z.string().trim().min(1).max(100).optional(),
  collabMode: z.nativeEnum(CollabMode).optional(),
  agentRoles: z.array(z.string().trim().min(1).max(32)).min(1).max(8).optional(),
  palette: z.array(z.string().trim().min(4).max(12)).length(4).optional(),
  paletteName: z.string().trim().max(80).optional(),
  layoutTemplateId: z.number().int().nullable().optional(),
  pageSkillId: z.number().int().nullable().optional(),
});

router.patch('/:id', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  if (!Number.isInteger(projectId)) return fail(res, 400, '无效项目 ID');

  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权修改该项目');

  const parsed = patchProjectSchema.safeParse(req.body);
  if (!parsed.success) return fail(res, 400, '更新参数有误');

  if (typeof parsed.data.pageSkillId === 'number') {
    const targetSkill = await prisma.pageSkill.findUnique({
      where: { id: parsed.data.pageSkillId },
    });
    if (!targetSkill) return fail(res, 404, '指定的设计规范不存在');
  }

  await prisma.project.update({
    where: { id: projectId },
    data: {
      ...(parsed.data.name ? { name: parsed.data.name } : {}),
      ...(parsed.data.collabMode ? { collabMode: parsed.data.collabMode } : {}),
      ...(parsed.data.agentRoles ? { agentRolesJson: parsed.data.agentRoles } : {}),
      ...(parsed.data.palette ? { paletteOverrideJson: parsed.data.palette } : {}),
      ...(parsed.data.paletteName !== undefined ? { paletteName: parsed.data.paletteName } : {}),
      ...(parsed.data.layoutTemplateId !== undefined
        ? { layoutTemplateId: parsed.data.layoutTemplateId }
        : {}),
      ...(parsed.data.pageSkillId !== undefined
        ? { pageSkillId: parsed.data.pageSkillId }
        : {}),
    },
  });

  if (parsed.data.collabMode === CollabMode.HUMAN_TEAM) {
    const existingHumanCount = await prisma.projectTask.count({
      where: { projectId, assigneeType: AssigneeType.HUMAN },
    });
    if (existingHumanCount === 0) {
      const current = await prisma.project.findUnique({
        where: { id: projectId },
        include: {
          members: {
            include: { user: { select: { id: true, nickname: true } } },
            orderBy: { joinedAt: 'asc' },
          },
        },
      });
      if (current) {
        const maxSort = await prisma.projectTask.aggregate({
          where: { projectId },
          _max: { sortOrder: true },
        });
        let sortCursor = (maxSort._max.sortOrder ?? 0) + 1;
        const seedTasks = [
          {
            title: `设计「${current.name}」数据结构与模块`,
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.HUMAN,
            assigneeUserId: current.members[0]?.user.id ?? null,
            assigneeLabel: current.members[0]?.user.nickname ?? '组长',
            agentBrief: null,
          },
          {
            title: `复刻情绪板核心 UI 页面 (${current.platform})`,
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.HUMAN,
            assigneeUserId: current.members[1]?.user.id ?? null,
            assigneeLabel: current.members[1]?.user.nickname ?? '待认领',
            agentBrief: null,
          },
          {
            title: '完成核心交互与前后端数据联调',
            priority: TaskPriority.MVP,
            assigneeType: AssigneeType.HUMAN,
            assigneeUserId: current.members[0]?.user.id ?? null,
            assigneeLabel: current.members[0]?.user.nickname ?? '组长',
            agentBrief: null,
          },
          {
            title: '整理答辩 PPT 截图与演示文档',
            priority: TaskPriority.BONUS,
            assigneeType: AssigneeType.HUMAN,
            assigneeUserId: current.members[1]?.user.id ?? null,
            assigneeLabel: current.members[1]?.user.nickname ?? '待认领',
            agentBrief: null,
          },
        ];

        for (const t of seedTasks) {
          await prisma.projectTask.create({
            data: {
              projectId,
              title: t.title,
              priority: t.priority,
              assigneeType: t.assigneeType,
              assigneeUserId: t.assigneeUserId,
              assigneeLabel: t.assigneeLabel,
              agentBrief: t.agentBrief,
              sortOrder: sortCursor++,
            },
          });
        }
      }
    }
  }

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

router.post('/:id/agent-work', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  if (!Number.isInteger(projectId)) return fail(res, 400, '无效项目 ID');

  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  const parsed = agentWorkRequestSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, parsed.error.issues[0]?.message || '同步参数无效');
  }

  try {
    await prisma.$transaction(
      async (tx) => {
        const project = await tx.project.findUnique({
          where: { id: projectId },
          select: { collabMode: true },
        });
        if (!project) throw new AgentWorkError('项目不存在', 404, 'AGENT_WORK_NOT_FOUND');
        if (project.collabMode !== CollabMode.SOLO_AGENTS) {
          throw new AgentWorkError('仅 SOLO_AGENTS 模式支持多 Agent 同步', 400, 'AGENT_WORK_MODE');
        }

        const current = await tx.projectTask.findMany({
          where: { projectId, assigneeType: AssigneeType.AGENT },
          orderBy: [{ sortOrder: 'asc' }, { id: 'asc' }],
        });
        const plan = planAgentWorkSync({
          currentAgentTasks: current.map((task) => ({
            id: task.id,
            title: task.title,
            priority: task.priority === TaskPriority.BONUS ? 'BONUS' : 'MVP',
            isDone: task.isDone,
            assigneeLabel: task.assigneeLabel,
            agentBrief: task.agentBrief,
            dependsOnTaskId: task.dependsOnTaskId,
            sortOrder: task.sortOrder,
          })),
          expected: parsed.data.expected,
          tasks: parsed.data.tasks,
        });

        if (plan.deleteTaskIds.length > 0) {
          await tx.projectTask.deleteMany({
            where: {
              projectId,
              assigneeType: AssigneeType.AGENT,
              id: { in: plan.deleteTaskIds },
            },
          });
        }

        const keyToFinalId = new Map<string, number>();
        for (const item of plan.desired) {
          if (item.sourceId > 0) keyToFinalId.set(item.key, item.sourceId);
        }
        const createdIdBySourceId = new Map<number, number>();
        for (const item of plan.desired) {
          if (item.sourceId > 0) continue;
          const created = await tx.projectTask.create({
            data: {
              projectId,
              title: item.title,
              priority: item.priority === 'BONUS' ? TaskPriority.BONUS : TaskPriority.MVP,
              isDone: item.isDone,
              assigneeType: AssigneeType.AGENT,
              assigneeUserId: null,
              assigneeLabel: item.assigneeLabel,
              agentBrief: item.agentBrief,
              dependsOnTaskId: null,
              sortOrder: item.sortOrder,
            },
            select: { id: true },
          });
          createdIdBySourceId.set(item.sourceId, created.id);
          keyToFinalId.set(item.key, created.id);
        }

        for (const item of plan.desired) {
          const firstDependencyKey = item.dependencyKeys[0];
          const dependencyId = firstDependencyKey
            ? keyToFinalId.get(firstDependencyKey)
            : undefined;
          if (firstDependencyKey && dependencyId === undefined) {
            throw new AgentWorkError('任务依赖无效', 400, 'AGENT_WORK_DEPENDENCY');
          }
          const data = {
            title: item.title,
            priority: item.priority === 'BONUS' ? TaskPriority.BONUS : TaskPriority.MVP,
            isDone: item.isDone,
            assigneeType: AssigneeType.AGENT,
            assigneeUserId: null,
            assigneeLabel: item.assigneeLabel,
            agentBrief: item.agentBrief,
            dependsOnTaskId: dependencyId ?? null,
            sortOrder: item.sortOrder,
          };
          if (item.sourceId > 0) {
            await tx.projectTask.updateMany({
              where: { id: item.sourceId, projectId, assigneeType: AssigneeType.AGENT },
              data,
            });
          } else {
            const createdId = createdIdBySourceId.get(item.sourceId);
            if (createdId === undefined) {
              throw new AgentWorkError('任务创建失败', 500, 'AGENT_WORK_SAVE');
            }
            await tx.projectTask.updateMany({
              where: { id: createdId, projectId, assigneeType: AssigneeType.AGENT },
              data: { dependsOnTaskId: dependencyId ?? null },
            });
          }
        }
      },
      { isolationLevel: Prisma.TransactionIsolationLevel.Serializable },
    );
  } catch (error) {
    if (error instanceof AgentWorkError) return fail(res, error.status, error.message);
    console.error('Agent work sync failed', error);
    return fail(res, 500, '同步任务失败，请刷新后重试');
  }

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

router.post('/:id/moodboard', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  const uiExampleId = Number(req.body?.uiExampleId);
  const note = String(req.body?.note || '').trim().slice(0, 200);

  if (!Number.isInteger(projectId) || !Number.isInteger(uiExampleId)) {
    return fail(res, 400, '参数无效');
  }
  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  const uiExample = await prisma.uiExample.findUnique({ where: { id: uiExampleId } });
  if (!uiExample) return fail(res, 404, 'UI 图例不存在');

  await prisma.projectMoodboardItem.upsert({
    where: { projectId_uiExampleId: { projectId, uiExampleId } },
    create: { projectId, uiExampleId, addedByUserId: req.user!.userId, note },
    update: { note },
  });

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

router.delete('/:id/moodboard/:uiExampleId', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  const uiExampleId = Number(req.params.uiExampleId);
  if (!Number.isInteger(projectId) || !Number.isInteger(uiExampleId)) {
    return fail(res, 400, '参数无效');
  }
  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  await prisma.projectMoodboardItem.deleteMany({
    where: { projectId, uiExampleId },
  });

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

const createTaskSchema = z.object({
  title: z.string().trim().min(1, '请填写任务标题').max(120),
  priority: z.nativeEnum(TaskPriority).default(TaskPriority.MVP),
  assigneeType: z.nativeEnum(AssigneeType).default(AssigneeType.AGENT),
  assigneeUserId: z.number().int().optional(),
  assigneeLabel: z.string().trim().min(1).max(50).default('Worker-A'),
  agentBrief: z.string().trim().max(2000).optional(),
});

router.post('/:id/tasks', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  if (!Number.isInteger(projectId)) return fail(res, 400, '无效项目 ID');

  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  const parsed = createTaskSchema.safeParse(req.body);
  if (!parsed.success) return fail(res, 400, parsed.error.issues[0]?.message || '任务参数有误');

  const maxSort = await prisma.projectTask.aggregate({
    where: { projectId },
    _max: { sortOrder: true },
  });

  await prisma.projectTask.create({
    data: {
      projectId,
      title: parsed.data.title,
      priority: parsed.data.priority,
      assigneeType: parsed.data.assigneeType,
      assigneeUserId: parsed.data.assigneeUserId ?? null,
      assigneeLabel: parsed.data.assigneeLabel,
      agentBrief: parsed.data.agentBrief ?? null,
      sortOrder: (maxSort._max.sortOrder ?? 0) + 1,
    },
  });

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

const patchTaskSchema = z.object({
  isDone: z.boolean().optional(),
  title: z.string().trim().min(1).max(120).optional(),
  assigneeType: z.nativeEnum(AssigneeType).optional(),
  assigneeLabel: z.string().trim().min(1).max(50).optional(),
  agentBrief: z.string().trim().max(2000).nullable().optional(),
});

router.patch('/:id/tasks/:taskId', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  const taskId = Number(req.params.taskId);
  if (!Number.isInteger(projectId) || !Number.isInteger(taskId)) {
    return fail(res, 400, '参数无效');
  }
  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  const parsed = patchTaskSchema.safeParse(req.body);
  if (!parsed.success) return fail(res, 400, '更新参数无效');

  const outcome = await prisma.$transaction(
    async (tx) => {
      const projectTasks = await tx.projectTask.findMany({
        where: { projectId },
        select: {
          id: true,
          title: true,
          priority: true,
          isDone: true,
          assigneeType: true,
          assigneeLabel: true,
          agentBrief: true,
          dependsOnTaskId: true,
          sortOrder: true,
        },
      });
      const target = projectTasks.find((task) => task.id === taskId);
      if (!target) return { missing: true, blocked: false };
      if (parsed.data.isDone === true && hasUnfinishedPrerequisite(target, projectTasks)) {
        return { missing: false, blocked: true };
      }

      const revertIds =
        parsed.data.isDone === false && target.isDone
          ? collectDownstreamAutoTaskIds(target.id, projectTasks)
          : [];

      await tx.projectTask.updateMany({
        where: { id: taskId, projectId },
        data: parsed.data,
      });
      if (revertIds.length > 0) {
        await tx.projectTask.updateMany({
          where: {
            projectId,
            assigneeType: AssigneeType.AGENT,
            id: { in: revertIds },
          },
          data: { isDone: false },
        });
      }
      return { missing: false, blocked: false };
    },
    { isolationLevel: Prisma.TransactionIsolationLevel.Serializable },
  );

  if (outcome.missing) return fail(res, 404, '任务不存在');
  if (outcome.blocked) return fail(res, 400, '存在未完成的前置任务，不能标记为已完成');

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

router.delete('/:id/tasks/:taskId', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  const taskId = Number(req.params.taskId);
  if (!Number.isInteger(projectId) || !Number.isInteger(taskId)) {
    return fail(res, 400, '参数无效');
  }
  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  await prisma.projectTask.deleteMany({
    where: { id: taskId, projectId },
  });

  const full = await fetchFullProject(projectId);
  return ok(res, full);
});

router.post('/:id/ai-plan', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  if (!Number.isInteger(projectId)) return fail(res, 400, '无效项目 ID');

  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权操作该项目');

  const project = await prisma.project.findUnique({
    where: { id: projectId },
    include: {
      pageSkill: true,
      members: { include: { user: { select: { nickname: true } } } },
      moodboard: { include: { uiExample: { select: { title: true } } } },
    },
  });
  if (!project) return fail(res, 404, '项目不存在');

  const effectivePageSkill = resolveEffectivePageSkill(
    project.pageSkill,
    project.pageSkill ? null : await findDefaultPageSkill(),
  );

  const aiConfig = extractAiConfigFromHeaders(req.headers);
  const { mode, tasks } = await planProjectTasks(
    {
      projectName: project.name,
      description: project.description,
      platform: project.platform,
      durationTag: project.durationTag,
      collabMode: project.collabMode,
      moodboardTitles: project.moodboard.map((m) => m.uiExample.title),
      agentRoles: Array.isArray(project.agentRolesJson)
        ? project.agentRolesJson.map(String)
        : DEFAULT_AGENT_ROLES,
      memberNicknames: project.members.map((m) => m.user.nickname),
      pageSkillName: effectivePageSkill?.name,
      pageSkillSlug: effectivePageSkill?.slug,
    },
    aiConfig,
  );

  if (!tasks.length) return fail(res, 422, '未生成有效任务，已保留原任务');
  try {
    await prisma.$transaction(async (tx) => {
      if (req.body?.replace === true) {
        await tx.projectTask.deleteMany({ where: { projectId } });
      }
      const maxSort = await tx.projectTask.aggregate({
        where: { projectId },
        _max: { sortOrder: true },
      });
      const first = (maxSort._max.sortOrder ?? 0) + 1;
      await tx.projectTask.createMany({
        data: tasks.map((t, i) => ({
          projectId,
          title: t.title,
          priority: t.priority,
          assigneeType: t.assigneeType,
          assigneeLabel: t.assigneeLabel,
          agentBrief: t.agentBrief ?? null,
          sortOrder: first + i,
        })),
      });
    });
  } catch (error) {
    console.error('Task planning failed', error);
    return fail(res, 500, '保存任务失败，请刷新后重试');
  }

  const full = await fetchFullProject(projectId);
  return ok(res, { mode, project: full });
});

router.get('/:id/export', async (req: AuthedRequest, res) => {
  const projectId = Number(req.params.id);
  if (!Number.isInteger(projectId)) return fail(res, 400, '无效项目 ID');

  const member = await assertMembership(projectId, req.user!.userId);
  if (!member) return fail(res, 403, '无权导出该项目');

  const typeRaw = String(req.query.type || 'agents_md').toLowerCase();
  const allowedTypes = ['agents_md', 'design_md', 'skill_md', 'color_kt', 'css', 'readme_md'] as const;
  const exportType = allowedTypes.includes(typeRaw as (typeof allowedTypes)[number])
    ? (typeRaw as (typeof allowedTypes)[number])
    : 'agents_md';

  const project = await prisma.project.findUnique({
    where: { id: projectId },
    include: {
      layoutTemplate: true,
      pageSkill: true,
      members: { include: { user: { select: { nickname: true, account: true } } } },
      moodboard: { include: { uiExample: true } },
      tasks: { orderBy: [{ sortOrder: 'asc' }, { id: 'asc' }] },
    },
  });

  if (!project) return fail(res, 404, '项目不存在');

  const effectivePageSkill = resolveEffectivePageSkill(
    project.pageSkill,
    project.pageSkill ? null : await findDefaultPageSkill(),
  );
  const generated = generateExportContent(
    { ...project, pageSkill: effectivePageSkill },
    exportType,
  );
  return ok(res, { type: exportType, ...generated });
});

export default router;
