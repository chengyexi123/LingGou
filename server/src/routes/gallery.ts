import { Router } from 'express';
import path from 'node:path';
import fs from 'node:fs';
import multer from 'multer';
import { Platform, SourceType, UiCategory } from '@prisma/client';
import { prisma } from '../lib/prisma';
import { env } from '../config/env';
import { AuthedRequest, fail, ok, requireAuth } from '../middleware/auth';
import { analyzeUiExample, distillUiSkill, extractAiConfigFromHeaders } from '../services/aiService';

const router = Router();

const userUploadsDir = path.join(env.uploadsRoot, 'user');
fs.mkdirSync(userUploadsDir, { recursive: true });

const storage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, userUploadsDir),
  filename: (_req, file, cb) => {
    const ext = path.extname(file.originalname || '.png').toLowerCase() || '.png';
    cb(null, `ui_${Date.now()}_${Math.random().toString(36).slice(2, 8)}${ext}`);
  },
});

const upload = multer({
  storage,
  limits: { fileSize: 10 * 1024 * 1024 },
  fileFilter: (_req, file, cb) => {
    const allowed = ['.png', '.jpg', '.jpeg', '.webp'];
    const ext = path.extname(file.originalname || '').toLowerCase();
    if (allowed.includes(ext) || file.mimetype.startsWith('image/')) {
      cb(null, true);
    } else {
      cb(new Error('仅支持 PNG/JPG/WEBP 格式图片'));
    }
  },
});

router.get('/', async (req, res) => {
  const platformParam = String(req.query.platform || '').toUpperCase();
  const categoryParam = String(req.query.category || '').toUpperCase();
  const q = String(req.query.q || '').trim();

  const where: Record<string, unknown> = {};
  if (platformParam && Object.values(Platform).includes(platformParam as Platform)) {
    where.platform = platformParam as Platform;
  }
  if (categoryParam && Object.values(UiCategory).includes(categoryParam as UiCategory)) {
    where.category = categoryParam as UiCategory;
  }
  if (q) {
    where.OR = [{ title: { contains: q } }, { techStack: { contains: q } }];
  }

  const items = await prisma.uiExample.findMany({
    where,
    orderBy: [{ sourceType: 'desc' }, { id: 'asc' }],
    include: {
      _count: { select: { screens: true } },
    },
  });

  return ok(
    res,
    items.map((item) => ({
      id: item.id,
      title: item.title,
      platform: item.platform,
      category: item.category,
      techStack: item.techStack,
      difficulty: item.difficulty,
      coverImageUrl: item.coverImageUrl,
      aspectRatio: item.aspectRatio,
      palette: Array.isArray(item.paletteJson) ? item.paletteJson : [],
      sourceType: item.sourceType,
      screenCount: item._count.screens,
    })),
  );
});

router.get('/:id', async (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return fail(res, 400, '无效图例 ID');

  const item = await prisma.uiExample.findUnique({
    where: { id },
    include: {
      screens: { orderBy: { sortOrder: 'asc' } },
      uploader: { select: { id: true, nickname: true } },
    },
  });

  if (!item) return fail(res, 404, '未找到该 UI 图例');

  return ok(res, {
    id: item.id,
    title: item.title,
    platform: item.platform,
    category: item.category,
    techStack: item.techStack,
    difficulty: item.difficulty,
    coverImageUrl: item.coverImageUrl,
    aspectRatio: item.aspectRatio,
    palette: Array.isArray(item.paletteJson) ? item.paletteJson : [],
    aiBreakdown: item.aiBreakdownJson,
    sourceType: item.sourceType,
    uploader: item.uploader,
    screens:
      item.screens.length > 0
        ? item.screens
        : [{ id: 0, exampleId: item.id, imageUrl: item.coverImageUrl, caption: item.title, sortOrder: 1 }],
  });
});

router.post('/upload', requireAuth, upload.single('image'), async (req: AuthedRequest, res) => {
  if (!req.file) {
    return fail(res, 400, '请选择要上传的 UI 截图文件');
  }

  const title = String(req.body.title || '').trim() || '我的 UI 参考截图';
  const platformRaw = String(req.body.platform || 'ANDROID').toUpperCase();
  const categoryRaw = String(req.body.category || 'MOBILE_HOME').toUpperCase();
  const techStack = String(req.body.techStack || '').trim() || '自定义截图';
  const difficulty = Math.min(3, Math.max(1, Number(req.body.difficulty || 2)));
  const aspectRatio = Number(req.body.aspectRatio || 0.72) || 0.72;

  const platform = Object.values(Platform).includes(platformRaw as Platform)
    ? (platformRaw as Platform)
    : Platform.ANDROID;
  const category = Object.values(UiCategory).includes(categoryRaw as UiCategory)
    ? (categoryRaw as UiCategory)
    : UiCategory.MOBILE_HOME;

  const imageUrl = `/uploads/user/${req.file.filename}`;
  const defaultPalette = ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'];

  const created = await prisma.uiExample.create({
    data: {
      title,
      platform,
      category,
      techStack,
      difficulty,
      coverImageUrl: imageUrl,
      aspectRatio,
      paletteJson: defaultPalette,
      sourceType: SourceType.USER_UPLOAD,
      uploaderId: req.user!.userId,
      screens: {
        create: [{ imageUrl, caption: title, sortOrder: 1 }],
      },
    },
  });

  return ok(res, {
    id: created.id,
    title: created.title,
    platform: created.platform,
    category: created.category,
    techStack: created.techStack,
    difficulty: created.difficulty,
    coverImageUrl: created.coverImageUrl,
    aspectRatio: created.aspectRatio,
    palette: defaultPalette,
    sourceType: created.sourceType,
    screenCount: 1,
  });
});

router.post('/:id/ai-analyze', requireAuth, async (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return fail(res, 400, '无效图例 ID');

  const item = await prisma.uiExample.findUnique({ where: { id } });
  if (!item) return fail(res, 404, '未找到该 UI 图例');

  const aiConfig = extractAiConfigFromHeaders(req.headers);
  const { mode, result } = await analyzeUiExample(item, aiConfig);

  await prisma.uiExample.update({
    where: { id },
    data: {
      aiBreakdownJson: result as object,
      paletteJson: result.extractedPalette.length >= 4 ? result.extractedPalette : (item.paletteJson as object),
    },
  });

  return ok(res, { mode, aiBreakdown: result });
});

router.post('/:id/ai-skill', requireAuth, async (req: AuthedRequest, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id)) return fail(res, 400, '无效图例 ID');

  const item = await prisma.uiExample.findUnique({ where: { id } });
  if (!item) return fail(res, 404, '未找到该 UI 图例');

  const aiConfig = extractAiConfigFromHeaders(req.headers);
  const { mode, result } = await distillUiSkill(item, aiConfig);

  const uniqueSlug = `${result.slug.replace(/[^a-z0-9-]/gi, '-').toLowerCase().slice(0, 48)}-${Date.now().toString(36).slice(-4)}`;
  const created = await prisma.pageSkill.create({
    data: {
      slug: uniqueSlug,
      name: result.name.slice(0, 100),
      platform: item.platform,
      sourceRef: `AI 图例提炼 · ${item.title}`.slice(0, 120),
      summary: result.summary.slice(0, 220),
      triggersJson: result.triggers,
      rulesJson: result.rules,
      antiPatternsJson: result.antiPatterns,
      skillMarkdown: result.skillMarkdown,
      isCustom: true,
      createdByUserId: req.user!.userId,
    },
  });

  return ok(res, {
    mode,
    skill: {
      id: created.id,
      slug: created.slug,
      name: created.name,
      platform: created.platform,
      sourceRef: created.sourceRef,
      summary: created.summary,
      triggers: Array.isArray(created.triggersJson) ? created.triggersJson.map(String) : [],
      rules: Array.isArray(created.rulesJson) ? created.rulesJson.map(String) : [],
      antiPatterns: Array.isArray(created.antiPatternsJson) ? created.antiPatternsJson.map(String) : [],
      skillMarkdown: created.skillMarkdown,
      isCustom: created.isCustom,
    },
  });
});

export default router;
