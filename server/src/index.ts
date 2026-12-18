import express from 'express';
import cors from 'cors';
import { env } from './config/env';
import authRoutes from './routes/auth';
import galleryRoutes from './routes/gallery';
import themeRoutes from './routes/themes';
import projectRoutes from './routes/projects';
import inspirationRoutes from './routes/inspiration';
import aiRoutes from './routes/ai';
import { fail, ok } from './middleware/auth';

const app = express();

app.use(cors());
app.use(express.json({ limit: '4mb' }));
app.use('/uploads', express.static(env.uploadsRoot));

app.get('/api/v1/health', (_req, res) => {
  return ok(res, {
    service: 'linggou-server',
    status: 'up',
    aiConfigured: Boolean(env.aiApiKey),
    time: new Date().toISOString(),
  });
});

app.use('/api/v1/auth', authRoutes);
app.use('/api/v1/gallery', galleryRoutes);
app.use('/api/v1/themes', themeRoutes);
app.use('/api/v1/projects', projectRoutes);
app.use('/api/v1/inspiration', inspirationRoutes);
app.use('/api/v1/ai', aiRoutes);

app.use((err: Error, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  console.error('Unhandled error:', err);
  return fail(res, 500, err.message || '服务器内部错误');
});

app.listen(env.port, '0.0.0.0', () => {
  console.log(`LingGou server listening on http://0.0.0.0:${env.port}`);
});
