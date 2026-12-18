import { Router } from 'express';
import path from 'node:path';
import fs from 'node:fs';
import multer from 'multer';
import { PaletteSource, Platform } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../lib/prisma';
import { env } from '../config/env';
import { AuthedRequest, fail, ok, requireAuth } from '../middleware/auth';
import { formatPageSkill, sortPageSkills } from '../services/pageSkillService';

const router = Router();

const userPaletteDir = path.join(env.uploadsRoot, 'palettes', 'user');
fs.mkdirSync(userPaletteDir, { recursive: true });

const storage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, userPaletteDir),
  filename: (_req, file, cb) => {
    const ext = path.extname(file.originalname || '.png').toLowerCase() || '.png';
    cb(null, `pal_${Date.now()}_${Math.random().toString(36).slice(2, 8)}${ext}`);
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

router.get('/palettes', async (req, res) => {
  const sourceParam = String(req.query.source || '').toUpperCase();
  const q = String(req.query.q || '').trim();

  const where: Record<string, unknown> = {};
  if (sourceParam && Object.values(PaletteSource).includes(sourceParam as PaletteSource)) {
    where.sourceCategory = sourceParam as PaletteSource;
  }
  if (q) {
    where.OR = [
      { name: { contains: q } },
      { artistOrHero: { contains: q } },
      { artworkTitle: { contains: q } },
      { subtitle: { contains: q } },
    ];
  }

  const palettes = await prisma.colorPalette.findMany({
    where,
    orderBy: [{ sourceCategory: 'asc' }, { id: 'asc' }],
  });

  return ok(
    res,
    palettes.map((p) => ({
      id: p.id,
      name: p.name,
      subtitle: p.subtitle,
      sourceCategory: p.sourceCategory,
      artistOrHero: p.artistOrHero,
      artworkTitle: p.artworkTitle,
      coverImageUrl: p.coverImageUrl,
      colors: Array.isArray(p.colorsJson) ? p.colorsJson.map(String) : [],
      ratios: Array.isArray(p.ratiosJson) ? p.ratiosJson.map(Number) : [40, 25, 20, 15],
      moodTags: Array.isArray(p.moodTagsJson) ? p.moodTagsJson.map(String) : [],
    })),
  );
});

router.post('/palettes/upload', requireAuth, upload.single('image'), async (req: AuthedRequest, res) => {
  if (!req.file) {
    return fail(res, 400, '请选择海报或画作图片');
  }

  const name = String(req.body.name || '').trim() || '自定义灵感取色';
  const subtitle = String(req.body.subtitle || '').trim() || '从相册海报/画作自动提取';
  const sourceRaw = String(req.body.sourceCategory || 'USER_UPLOAD').toUpperCase();
  const sourceCategory = Object.values(PaletteSource).includes(sourceRaw as PaletteSource)
    ? (sourceRaw as PaletteSource)
    : PaletteSource.USER_UPLOAD;
  const artistOrHero = String(req.body.artistOrHero || '').trim() || '个人收藏';
  const artworkTitle = String(req.body.artworkTitle || '').trim() || name;

  let colors: string[] = ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'];
  try {
    const parsedColors = JSON.parse(String(req.body.colorsJson || '[]'));
    if (Array.isArray(parsedColors) && parsedColors.length >= 4) {
      colors = parsedColors.slice(0, 4).map(String);
    }
  } catch {
    // keep default palette
  }

  let ratios: number[] = [40, 25, 20, 15];
  try {
    const parsedRatios = JSON.parse(String(req.body.ratiosJson || '[]'));
    if (Array.isArray(parsedRatios) && parsedRatios.length >= 4) {
      ratios = parsedRatios.slice(0, 4).map((n) => Math.max(5, Number(n) || 25));
    }
  } catch {
    // keep default ratios
  }

  const imageUrl = `/uploads/palettes/user/${req.file.filename}`;
  const created = await prisma.colorPalette.create({
    data: {
      name,
      subtitle,
      sourceCategory,
      artistOrHero,
      artworkTitle,
      coverImageUrl: imageUrl,
      colorsJson: colors,
      ratiosJson: ratios,
      moodTagsJson: [
        sourceCategory === PaletteSource.HOK_POSTER
          ? '王者海报'
          : sourceCategory === PaletteSource.MASTER_PAINTING
            ? '名画取色'
            : sourceCategory === PaletteSource.UI_TREND
              ? '潮流色卡'
              : '相册提取',
      ],
      uploaderId: req.user!.userId,
    },
  });

  return ok(res, {
    id: created.id,
    name: created.name,
    subtitle: created.subtitle,
    sourceCategory: created.sourceCategory,
    artistOrHero: created.artistOrHero,
    artworkTitle: created.artworkTitle,
    coverImageUrl: created.coverImageUrl,
    colors,
    ratios,
    moodTags: Array.isArray(created.moodTagsJson) ? created.moodTagsJson.map(String) : [],
  });
});

router.get('/layouts', async (req, res) => {
  const platformParam = String(req.query.platform || '').toUpperCase();
  const where: Record<string, unknown> = {};
  if (platformParam && Object.values(Platform).includes(platformParam as Platform)) {
    where.platform = platformParam as Platform;
  }

  const layouts = await prisma.layoutTemplate.findMany({
    where,
    orderBy: { id: 'asc' },
  });

  return ok(
    res,
    layouts.map((l) => ({
      id: l.id,
      name: l.name,
      platform: l.platform,
      structureCode: l.structureCode,
      summary: l.summary,
      bestFor: l.bestFor,
      difficulty: l.difficulty,
      recommendedComponents: Array.isArray(l.recommendedComponentsJson)
        ? l.recommendedComponentsJson.map(String)
        : [],
    })),
  );
});

router.get('/skills', async (req, res) => {
  const platformParam = String(req.query.platform || '').toUpperCase();
  const q = String(req.query.q || '').trim();

  const where: Record<string, unknown> = {};
  if (platformParam && Object.values(Platform).includes(platformParam as Platform)) {
    where.platform = platformParam as Platform;
  }
  if (q) {
    where.OR = [
      { slug: { contains: q } },
      { name: { contains: q } },
      { summary: { contains: q } },
      { sourceRef: { contains: q } },
      { targetUrl: { contains: q } },
    ];
  }

  const skills = await prisma.pageSkill.findMany({
    where,
    orderBy: [{ isFeatured: 'desc' }, { isCustom: 'desc' }, { id: 'asc' }],
  });

  return ok(res, sortPageSkills(skills).map(formatPageSkill));
});

const createSkillSchema = z.object({
  name: z.string().trim().min(1, '请填写标题或 Skill 名称').max(100),
  platform: z.nativeEnum(Platform).default(Platform.WEB),
  sourceRef: z.string().trim().max(120).default('自定义投稿'),
  sourceBadge: z.string().trim().max(40).default('自建收录'),
  targetUrl: z.string().trim().url('请填写有效的 https:// 原站链接').max(500),
  installCmd: z.string().trim().max(300).default(''),
  summary: z.string().trim().max(220).default(''),
  triggers: z.array(z.string().trim().min(1).max(32)).max(8).default([]),
  rules: z.array(z.string().trim().min(1).max(160)).max(10).default([]),
  antiPatterns: z.array(z.string().trim().min(1).max(160)).max(8).default([]),
  skillMarkdown: z.string().trim().max(12000).default(''),
});

router.post('/skills', requireAuth, async (req: AuthedRequest, res) => {
  const parsed = createSkillSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, parsed.error.issues[0]?.message || '中转条目参数格式错误');
  }

  const baseSlug = parsed.data.name
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 40) || 'skill-relay';
  const slug = `${baseSlug}-${Date.now().toString(36).slice(-4)}`;

  let hostLabel = parsed.data.sourceRef;
  if (!hostLabel || hostLabel === '自定义投稿') {
    try {
      hostLabel = new URL(parsed.data.targetUrl).host.replace(/^www\./, '');
    } catch {
      hostLabel = '外部站点';
    }
  }

  const created = await prisma.pageSkill.create({
    data: {
      slug,
      name: parsed.data.name,
      platform: parsed.data.platform,
      sourceRef: hostLabel,
      sourceBadge: parsed.data.sourceBadge || '自建收录',
      targetUrl: parsed.data.targetUrl,
      installCmd: parsed.data.installCmd || parsed.data.targetUrl,
      isFeatured: false,
      summary: parsed.data.summary || `收录自 ${hostLabel} 的外部页面 Skill 资讯中转条目`,
      triggersJson: parsed.data.triggers.length > 0 ? parsed.data.triggers : [parsed.data.platform, '外部中转'],
      rulesJson: parsed.data.rules,
      antiPatternsJson: parsed.data.antiPatterns,
      skillMarkdown: parsed.data.skillMarkdown,
      isCustom: true,
      createdByUserId: req.user!.userId,
    },
  });

  return ok(res, formatPageSkill(created));
});

export default router;
