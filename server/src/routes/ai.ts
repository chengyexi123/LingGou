import { Router } from 'express';
import { z } from 'zod';
import { ok, fail } from '../middleware/auth';
import { testAiConnection } from '../services/aiService';

const router = Router();

const testSchema = z.object({
  baseUrl: z.string().trim().max(300).default(''),
  apiKey: z.string().trim().max(300).default(''),
  model: z.string().trim().max(120).default(''),
});

router.post('/test', async (req, res) => {
  const parsed = testSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, '参数格式错误');
  }

  const result = await testAiConnection({
    baseUrl: parsed.data.baseUrl,
    apiKey: parsed.data.apiKey,
    textModel: parsed.data.model,
  });

  return ok(res, result);
});

export default router;
