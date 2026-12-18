import { Router } from 'express';
import bcrypt from 'bcryptjs';
import { z } from 'zod';
import { prisma } from '../lib/prisma';
import { AuthedRequest, fail, ok, requireAuth, signToken } from '../middleware/auth';

const router = Router();

const registerSchema = z.object({
  account: z.string().trim().min(3, '账号至少 3 个字符').max(100),
  password: z.string().min(6, '密码至少 6 位').max(64),
  nickname: z.string().trim().min(1, '请填写昵称').max(50),
});

const loginSchema = z.object({
  account: z.string().trim().min(1),
  password: z.string().min(1),
});

router.post('/register', async (req, res) => {
  const parsed = registerSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, parsed.error.issues[0]?.message || '参数格式有误');
  }
  const { account, password, nickname } = parsed.data;

  const exists = await prisma.user.findUnique({ where: { account } });
  if (exists) {
    return fail(res, 409, '该学号或邮箱已注册');
  }

  const passwordHash = await bcrypt.hash(password, 10);
  const user = await prisma.user.create({
    data: { account, passwordHash, nickname },
    select: { id: true, account: true, nickname: true, avatarColor: true, createdAt: true },
  });

  const token = signToken({ userId: user.id, account: user.account, nickname: user.nickname });
  return ok(res, { token, user });
});

router.post('/login', async (req, res) => {
  const parsed = loginSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, '请输入账号和密码');
  }
  const { account, password } = parsed.data;

  const user = await prisma.user.findUnique({ where: { account } });
  if (!user) {
    return fail(res, 401, '账号或密码不正确');
  }

  const valid = await bcrypt.compare(password, user.passwordHash);
  if (!valid) {
    return fail(res, 401, '账号或密码不正确');
  }

  const token = signToken({ userId: user.id, account: user.account, nickname: user.nickname });
  return ok(res, {
    token,
    user: {
      id: user.id,
      account: user.account,
      nickname: user.nickname,
      avatarColor: user.avatarColor,
    },
  });
});

router.get('/me', requireAuth, async (req: AuthedRequest, res) => {
  const userId = req.user!.userId;
  const user = await prisma.user.findUnique({
    where: { id: userId },
    select: {
      id: true,
      account: true,
      nickname: true,
      avatarColor: true,
      createdAt: true,
      _count: {
        select: {
          uploadedUis: true,
          memberships: true,
        },
      },
    },
  });

  if (!user) {
    return fail(res, 404, '用户不存在');
  }

  return ok(res, {
    id: user.id,
    account: user.account,
    nickname: user.nickname,
    avatarColor: user.avatarColor,
    uploadedCount: user._count.uploadedUis,
    projectCount: user._count.memberships,
  });
});

export default router;
