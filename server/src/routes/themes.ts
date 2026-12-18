import { Router } from 'express';
import { DurationTag, Platform } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../lib/prisma';
import { fail, ok, requireAuth } from '../middleware/auth';
import { extractAiConfigFromHeaders, remixThemes } from '../services/aiService';

const router = Router();

router.get('/', async (req, res) => {
  const durationParam = String(req.query.duration || '').toUpperCase();
  const platformParam = String(req.query.platform || '').toUpperCase();
  const antiCliche = req.query.antiCliche !== 'false';

  const where: Record<string, unknown> = {};
  if (durationParam && Object.values(DurationTag).includes(durationParam as DurationTag)) {
    where.durationTag = durationParam as DurationTag;
  }
  if (platformParam && Object.values(Platform).includes(platformParam as Platform)) {
    where.platform = platformParam as Platform;
  }
  if (antiCliche) {
    where.isAntiCliche = true;
  }

  const themes = await prisma.projectTheme.findMany({
    where,
    orderBy: { id: 'asc' },
  });

  return ok(
    res,
    themes.map((t) => ({
      id: t.id,
      title: t.title,
      subtitle: t.subtitle,
      platform: t.platform,
      durationTag: t.durationTag,
      badge: t.badge,
      difficulty: t.difficulty,
      isAntiCliche: t.isAntiCliche,
      highlights: Array.isArray(t.highlightsJson) ? t.highlightsJson : [],
      pitfalls: t.pitfalls,
      previewImages: Array.isArray(t.previewImagesJson) ? t.previewImagesJson : [],
    })),
  );
});

const remixSchema = z.object({
  baseThemeId: z.number().int().optional(),
  platform: z.nativeEnum(Platform).default(Platform.ANDROID),
  durationTag: z.nativeEnum(DurationTag).default(DurationTag.COURSE_2W),
  alternate: z.boolean().default(false),
  keywords: z.string().trim().max(280).default(''),
});

router.post('/ai-remix', requireAuth, async (req, res) => {
  const parsed = remixSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, '参数格式错误');
  }

  let baseTitle: string | undefined;
  if (parsed.data.baseThemeId) {
    const base = await prisma.projectTheme.findUnique({ where: { id: parsed.data.baseThemeId } });
    baseTitle = base?.title;
  }

  const aiConfig = extractAiConfigFromHeaders(req.headers);
  const result = await remixThemes(
    {
      baseTitle,
      platform: parsed.data.platform,
      durationTag: parsed.data.durationTag,
      keywords: parsed.data.keywords,
      alternate: parsed.data.alternate,
    },
    aiConfig,
  );

  return ok(res, result);
});

export default router;
