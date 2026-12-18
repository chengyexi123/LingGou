import dotenv from 'dotenv';
import path from 'node:path';

dotenv.config();

export const env = {
  port: Number(process.env.PORT || 3000),
  databaseUrl: process.env.DATABASE_URL || '',
  jwtSecret: process.env.JWT_SECRET || 'linggou-dev-secret-change-in-prod',
  aiBaseUrl: (process.env.AI_BASE_URL || 'https://api.openai.com/v1').replace(/\/+$/, ''),
  aiApiKey: process.env.AI_API_KEY || '',
  aiTextModel: process.env.AI_TEXT_MODEL || 'gpt-4o-mini',
  aiVisionModel: process.env.AI_VISION_MODEL || 'gpt-4o-mini',
  uploadsRoot: path.resolve(process.cwd(), 'uploads'),
};
