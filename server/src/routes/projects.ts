import { taskStats } from '../services/taskStats';
import { Router } from 'express';
import { AssigneeType, CollabMode, DurationTag, MemberRole, Platform, TaskPriority } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../lib/prisma';
import { AuthedRequest, fail, ok, requireAuth } from '../middleware/auth';
import { extractAiConfigFromHeaders, planProjectTasks } from '../services/aiService';
import { generateExportContent } from '../services/exportService';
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

  if (parsed.data.collabMode) {
    const targetType =
      parsed.data.collabMode === CollabMode.SOLO_AGENTS ? AssigneeType.AGENT : AssigneeType.HUMAN;
    const existingCount = await prisma.projectTask.count({
      where: { projectId, assigneeType: targetType },
    });
    if (existingCount === 0) {
      const current = await prisma.project.findUnique({
        where: { id: projectId },
        include: {
          members: {
            include: { user: { select: { id: true, nickname: true } } },
            orderBy: { joinedAt: 'asc' },
          },
          moodboard: { include: { uiExample: { select: { title: true } } } },
        },
      });
      if (current) {
        const maxSort = await prisma.projectTask.aggregate({
          where: { projectId },
          _max: { sortOrder: true },
        });
        let sortCursor = (maxSort._max.sortOrder ?? 0) + 1;
        const refs = current.moodboard.map((m) => m.uiExample.title).join('、') || '项目情绪板';
        const roles =
          Array.isArray(current.agentRolesJson) && current.agentRolesJson.length >= 5
            ? current.agentRolesJson.map(String)
            : DEFAULT_AGENT_ROLES;

        const seedTasks =
          parsed.data.collabMode === CollabMode.SOLO_AGENTS
            ? [
                {
                  title: 'P0 冻结 Spec 契约与目录所有权',
                  priority: TaskPriority.MVP,
                  assigneeType: AssigneeType.AGENT,
                  assigneeUserId: null,
                  assigneeLabel: roles[0],
                  agentBrief: `[模式] 主分支串行前置\n[独占目录] docs/SPEC.md, DESIGN.md, .worktreeinclude\n[执行要求] 冻结「${current.name}」接口契约与数据模型，明确 Worker-A 与 Worker-B 互斥目录。\n[验收标准] 输出 SPEC.md 与接口 DTO 定义。`,
                },
                {
                  title: 'P1 并行切片 A：数据与核心服务',
                  priority: TaskPriority.MVP,
                  assigneeType: AssigneeType.AGENT,
                  assigneeUserId: null,
                  assigneeLabel: roles[1],
                  agentBrief: `[Worktree] claude --worktree wt-core-data (分支 wt/core-data，端口 3001)\n[独占目录] server/src/ 与 core/data/\n[执行要求] 按 SPEC.md 契约实现核心业务接口、状态管理与离线兜底逻辑。\n[验收标准] 跑通编译与核心接口冒烟测试，提交至 wt/core-data。`,
                },
                {
                  title: 'P1 并行切片 B：界面与交互动效',
                  priority: TaskPriority.MVP,
                  assigneeType: AssigneeType.AGENT,
                  assigneeUserId: null,
                  assigneeLabel: roles[2],
                  agentBrief: `[Worktree] claude --worktree wt-ui-flow (分支 wt/ui-flow，端口 3002)\n[独占目录] feature/ 与 designsystem/\n[执行要求] 按 DESIGN.md 与情绪板（${refs}）在 ${current.platform} 端实现核心界面与交互。\n[验收标准] Debug 构建通过并截图自检，提交至 wt/ui-flow。`,
                },
                {
                  title: 'P2 全新上下文对抗审查与挑刺',
                  priority: TaskPriority.MVP,
                  assigneeType: AssigneeType.AGENT,
                  assigneeUserId: null,
                  assigneeLabel: roles[3],
                  agentBrief: `[模式] 开启全新无上下文只读会话（Read-Only）\n[审查范围] git diff main...wt/core-data 与 main...wt/ui-flow\n[执行要求] 对照 SPEC.md 和 DESIGN.md 核查字段错位、异常兜底与暗色对比度。\n[验收标准] 输出 P0/P1/P2 审查清单，无阻断缺陷后放行。`,
                },
                {
                  title: 'P3 Worktree 合流、收口与 E2E',
                  priority: TaskPriority.BONUS,
                  assigneeType: AssigneeType.AGENT,
                  assigneeUserId: null,
                  assigneeLabel: roles[4],
                  agentBrief: `[模式] 主仓库单点合流与依赖收口\n[执行要求] 顺序合并 wt/core-data 与 wt/ui-flow，统一收口 Lockfile，清理临时 worktree 并完成全量构建。\n[验收标准] 全量构建退出码 0，主链路实测无崩溃。`,
                },
              ]
            : [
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

  await prisma.projectTask.updateMany({
    where: { id: taskId, projectId },
    data: parsed.data,
  });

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
