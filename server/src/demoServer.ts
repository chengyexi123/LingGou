import { taskStats } from './services/taskStats';
import express from 'express';
import cors from 'cors';
import fs from 'node:fs';
import path from 'node:path';
import multer from 'multer';
import bcrypt from 'bcryptjs';
import { AssigneeType, CollabMode, DurationTag, PaletteSource, Platform, SourceType, TaskPriority, UiCategory } from '@prisma/client';
import { env } from './config/env';
import { AuthedRequest, fail, ok, requireAuth, signToken } from './middleware/auth';
import { AiBreakdownResult, analyzeUiExample, planProjectTasks, remixThemes } from './services/aiService';
import { ExportableProject, generateExportContent } from './services/exportService';
import {
  AgentWorkError,
  AgentWorkSyncPlan,
  agentWorkRequestSchema,
  collectDownstreamAutoTaskIds,
  hasUnfinishedPrerequisite,
  planAgentWorkSync,
} from './services/agentWork';
import {
  BUILTIN_DESIGN_SYSTEM_SKILLS,
  DEFAULT_PAGE_SKILL_SLUG,
  PageSkillRecordLike,
  formatPageSkill,
  resolveEffectivePageSkill,
  sortPageSkills,
} from './services/pageSkillService';

const app = express();
app.use(cors());
app.use(express.json({ limit: '4mb' }));
app.use('/uploads', express.static(env.uploadsRoot));

// Upload directories
const userGalleryDir = path.join(env.uploadsRoot, 'user');
const userPaletteDir = path.join(env.uploadsRoot, 'palettes', 'user');
fs.mkdirSync(userGalleryDir, { recursive: true });
fs.mkdirSync(userPaletteDir, { recursive: true });

function makeUpload(dest: string, prefix: string) {
  return multer({
    storage: multer.diskStorage({
      destination: (_req, _file, cb) => cb(null, dest),
      filename: (_req, file, cb) => {
        const ext = path.extname(file.originalname || '.png').toLowerCase() || '.png';
        cb(null, `${prefix}_${Date.now()}_${Math.random().toString(36).slice(2, 8)}${ext}`);
      },
    }),
    limits: { fileSize: 10 * 1024 * 1024 },
  });
}

const uploadGallery = makeUpload(userGalleryDir, 'ui');
const uploadPalette = makeUpload(userPaletteDir, 'pal');

// --- In-memory demo store matching Prisma seed.ts ---
const demoHash = bcrypt.hashSync('123456', 10);

interface MemUser {
  id: number;
  account: string;
  passwordHash: string;
  nickname: string;
  avatarColor: string;
}

const users: MemUser[] = [
  { id: 1, account: '2024001@campus.edu', passwordHash: demoHash, nickname: '林同学', avatarColor: '#F25A1C' },
  { id: 2, account: '2024002@campus.edu', passwordHash: demoHash, nickname: '陈同学', avatarColor: '#1A1512' },
];
let nextUserId = 3;

interface MemUiExample {
  id: number;
  title: string;
  platform: Platform;
  category: UiCategory;
  techStack: string;
  difficulty: number;
  coverImageUrl: string;
  aspectRatio: number;
  palette: string[];
  aiBreakdown: AiBreakdownResult | null;
  sourceType: SourceType;
  uploaderId: number | null;
  screens: Array<{ id: number; exampleId: number; imageUrl: string; caption: string; sortOrder: number }>;
}

const uiExamples: MemUiExample[] = [
  {
    id: 1,
    title: '校园自习室热力图 App',
    platform: Platform.ANDROID,
    category: UiCategory.MOBILE_HOME,
    techStack: 'Android · Compose',
    difficulty: 2,
    coverImageUrl: '/uploads/seed/study-room-1.svg',
    aspectRatio: 0.72,
    palette: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
    sourceType: SourceType.CURATED,
    uploaderId: null,
    aiBreakdown: {
      layoutSkeleton: '顶部吸顶筛选胶囊 + 26dp 暖白卡片流 + 实时楼层热力图槽 + 悬浮玻璃底栏',
      recommendedComponents: ['Jetpack Compose', 'Haze Liquid Glass', 'Canvas 热力网格', 'Navigation Compose'],
      courseAdaptation: '课设可简化实时传感器接入，用后端模拟各教学楼空座率接口，3天即可跑通完整闭环。',
      extractedPalette: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
    },
    screens: [
      { id: 1, exampleId: 1, imageUrl: '/uploads/seed/study-room-1.svg', caption: '校园自习室热力图 · 首页', sortOrder: 1 },
      { id: 2, exampleId: 1, imageUrl: '/uploads/seed/study-room-2.svg', caption: '楼层座位分布与空位筛选', sortOrder: 2 },
      { id: 3, exampleId: 1, imageUrl: '/uploads/seed/study-room-3.svg', caption: '自习预约打卡详情页', sortOrder: 3 },
      { id: 4, exampleId: 1, imageUrl: '/uploads/seed/study-room-4.svg', caption: '专注计时与个人统计', sortOrder: 4 },
    ],
  },
  {
    id: 2,
    title: '教务数据大屏看板',
    platform: Platform.WEB,
    category: UiCategory.DASHBOARD,
    techStack: 'Web · Vue3 + ECharts',
    difficulty: 2,
    coverImageUrl: '/uploads/seed/edu-dashboard-1.svg',
    aspectRatio: 1.25,
    palette: ['#1E293B', '#F25A1C', '#F8FAFC', '#E2E8F0'],
    sourceType: SourceType.CURATED,
    uploaderId: null,
    aiBreakdown: {
      layoutSkeleton: '左侧深墨导航栏 + 顶部 KPI 四宫格 + 中央平滑面积折线图 + 右侧课程预警列表',
      recommendedComponents: ['Vue 3', 'Tailwind CSS', 'ECharts 5', 'Element Plus'],
      courseAdaptation: '非常适合作为 Web 课程设计后台，只需准备 3 张统计表即可展示出极强的商业级专业感。',
      extractedPalette: ['#1E293B', '#F25A1C', '#F8FAFC', '#E2E8F0'],
    },
    screens: [
      { id: 5, exampleId: 2, imageUrl: '/uploads/seed/edu-dashboard-1.svg', caption: '教务总览与学情折线看板', sortOrder: 1 },
      { id: 6, exampleId: 2, imageUrl: '/uploads/seed/edu-dashboard-2.svg', caption: '班级出勤率与预警详情', sortOrder: 2 },
    ],
  },
  {
    id: 3,
    title: 'Java 离线代码笔记桌面端',
    platform: Platform.JAVA,
    category: UiCategory.DESKTOP,
    techStack: 'JavaFX · FlatLaf',
    difficulty: 2,
    coverImageUrl: '/uploads/seed/java-notes-1.svg',
    aspectRatio: 1.15,
    palette: ['#18181B', '#2563EB', '#FAFAFA', '#E4E4E7'],
    sourceType: SourceType.CURATED,
    uploaderId: null,
    aiBreakdown: {
      layoutSkeleton: '三栏桌面布局：左侧标签树 + 中间代码片段列表 + 右侧等宽字体 Markdown 预览区',
      recommendedComponents: ['JavaFX 21', 'FlatLaf 现代主题', 'RichTextFX', 'SQLite 本地库'],
      courseAdaptation: '比传统图书管理系统更有技术人共鸣，支持一键高亮复制代码片段，老师现场试用体验极佳。',
      extractedPalette: ['#18181B', '#2563EB', '#FAFAFA', '#E4E4E7'],
    },
    screens: [
      { id: 7, exampleId: 3, imageUrl: '/uploads/seed/java-notes-1.svg', caption: '三栏代码片段管理主界面', sortOrder: 1 },
      { id: 8, exampleId: 3, imageUrl: '/uploads/seed/java-notes-2.svg', caption: '深色极客代码编辑模式', sortOrder: 2 },
    ],
  },
  {
    id: 4,
    title: '我的课程 · 极简登录与主页',
    platform: Platform.ANDROID,
    category: UiCategory.LOGIN,
    techStack: 'Android · Material 3',
    difficulty: 1,
    coverImageUrl: '/uploads/seed/course-login-1.svg',
    aspectRatio: 0.68,
    palette: ['#4F46E5', '#EEF2FF', '#111827', '#FFFFFF'],
    sourceType: SourceType.CURATED,
    uploaderId: null,
    aiBreakdown: {
      layoutSkeleton: '顶部柔光品牌头部 + 大圆角输入卡片 + 一键校园邮箱登录胶囊 + 今日课程卡片流',
      recommendedComponents: ['Compose Material 3', 'OutlinedTextField', 'AnimatedContent'],
      courseAdaptation: '2天急救首选骨架，登录与课表卡片直接套用，把重心放在交互动效上即可拿高分。',
      extractedPalette: ['#4F46E5', '#EEF2FF', '#111827', '#FFFFFF'],
    },
    screens: [
      { id: 9, exampleId: 4, imageUrl: '/uploads/seed/course-login-1.svg', caption: '极简登录与引导页', sortOrder: 1 },
      { id: 10, exampleId: 4, imageUrl: '/uploads/seed/course-login-2.svg', caption: '今日课表卡片主页', sortOrder: 2 },
    ],
  },
  {
    id: 5,
    title: '轻量 API 调试与文档台',
    platform: Platform.JAVA,
    category: UiCategory.FULL_KIT,
    techStack: 'Java / Web · 混合工作台',
    difficulty: 3,
    coverImageUrl: '/uploads/seed/api-studio-1.svg',
    aspectRatio: 1.2,
    palette: ['#0F172A', '#10B981', '#F8FAFC', '#E2E8F0'],
    sourceType: SourceType.CURATED,
    uploaderId: null,
    aiBreakdown: {
      layoutSkeleton: '左侧接口目录树 + 顶部请求方法与 URL 栏 + 下半区左右分栏（请求体 vs 格式化响应）',
      recommendedComponents: ['Spring Boot', 'OkHttp', 'Monaco Editor / WebView', 'Vue3'],
      courseAdaptation: '极硬核的软件工程课程大作业，去掉团队云同步，只做本地环境变量 + 一键生成 Markdown 接口文档。',
      extractedPalette: ['#0F172A', '#10B981', '#F8FAFC', '#E2E8F0'],
    },
    screens: [
      { id: 11, exampleId: 5, imageUrl: '/uploads/seed/api-studio-1.svg', caption: '接口请求调试主工作台', sortOrder: 1 },
      { id: 12, exampleId: 5, imageUrl: '/uploads/seed/api-studio-2.svg', caption: 'Markdown 接口文档自动预览', sortOrder: 2 },
    ],
  },
  {
    id: 6,
    title: '离线 Markdown 知识闪卡',
    platform: Platform.WEB,
    category: UiCategory.FULL_KIT,
    techStack: 'Web · React / Vite',
    difficulty: 1,
    coverImageUrl: '/uploads/seed/campus-market-1.svg',
    aspectRatio: 0.85,
    palette: ['#1A1512', '#F25A1C', '#FDF9F4', '#EFE8DF'],
    sourceType: SourceType.CURATED,
    uploaderId: null,
    aiBreakdown: {
      layoutSkeleton: '顶部进度胶囊 + 居中大圆角翻转闪卡 + 底部记忆反馈三按钮（生疏/模糊/掌握）',
      recommendedComponents: ['React 19', 'Tailwind CSS', 'IndexedDB', 'SM-2 间隔重复算法'],
      courseAdaptation: '纯前端或搭配轻量 Node 接口都能做，把“记忆曲线算法”作为答辩核心亮点。',
      extractedPalette: ['#1A1512', '#F25A1C', '#FDF9F4', '#EFE8DF'],
    },
    screens: [
      { id: 13, exampleId: 6, imageUrl: '/uploads/seed/campus-market-1.svg', caption: '知识闪卡翻转复习界面', sortOrder: 1 },
      { id: 14, exampleId: 6, imageUrl: '/uploads/seed/campus-market-2.svg', caption: '每日复习热力图统计', sortOrder: 2 },
    ],
  },
];
let nextExampleId = 7;

interface MemPalette {
  id: number;
  name: string;
  subtitle: string;
  sourceCategory: PaletteSource;
  artistOrHero: string;
  artworkTitle: string;
  coverImageUrl: string;
  colors: string[];
  ratios: number[];
  moodTags: string[];
}

const palettes: MemPalette[] = [
  { id: 1, name: '貂蝉 · 遇见胡旋', subtitle: '敦煌飞天岩彩朱砂与西域石青撞色，视觉张力极强', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 貂蝉', artworkTitle: '遇见胡旋设计海报', coverImageUrl: '/uploads/palettes/hok-diaochan.jpg', colors: ['#C84B24', '#1F6E7A', '#E5B567', '#F7F1E5'], ratios: [40, 28, 18, 14], moodTags: ['国风岩彩', '高对比', '文化类项目'] },
  { id: 2, name: '杨玉环 · 遇见飞天', subtitle: '盛唐壁画绯红配青绿鎏金，温润典雅不刺眼', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 杨玉环', artworkTitle: '遇见飞天皮肤原画', coverImageUrl: '/uploads/palettes/hok-yangyuhuan.jpg', colors: ['#D94B38', '#2A8C7D', '#E6B85C', '#F9F2E7'], ratios: [38, 30, 18, 14], moodTags: ['敦煌壁画', '明快华丽'] },
  { id: 3, name: '公孙离 · 祈雪灵祝', subtitle: '绯枫红与瑞雪白在墨紫夜色里极其锐利', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 公孙离', artworkTitle: '祈雪灵祝设计海报', coverImageUrl: '/uploads/palettes/hok-gongsunli.jpg', colors: ['#D6323F', '#F8FAFC', '#1C191F', '#FDE8E8'], ratios: [36, 34, 18, 12], moodTags: ['绯红冷白', '锐利聚焦'] },
  { id: 4, name: '大乔 · 白鹤梁神女', subtitle: '水墨青瓷配石刻素白与江面鎏金，清雅冷暖相映', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 大乔', artworkTitle: '白鹤梁神女文化海报', coverImageUrl: '/uploads/palettes/hok-daqiao.jpg', colors: ['#2B7A78', '#F2F7F6', '#17252A', '#D7A055'], ratios: [34, 28, 18, 20], moodTags: ['水墨青瓷', '江面鎏金'] },
  { id: 5, name: '李白 · 凤求凰', subtitle: '玄墨素白搭一抹朱砂赤金，工业与东方意境兼具', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 李白', artworkTitle: '凤求凰典藏海报', coverImageUrl: '/uploads/palettes/hok-libai.jpg', colors: ['#D93829', '#F7F5F0', '#C89B3C', '#1B1E23'], ratios: [32, 34, 18, 16], moodTags: ['玄墨朱砂', '极简留白'] },
  { id: 6, name: '瑶 · 遇见神鹿', subtitle: '九色鹿森林琉璃绿与暖阳琥珀，清新治愈', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 瑶', artworkTitle: '遇见神鹿设计海报', coverImageUrl: '/uploads/palettes/hok-yao.jpg', colors: ['#2E8B6E', '#E8823A', '#FAF7F0', '#1D2B26'], ratios: [38, 24, 24, 14], moodTags: ['森系自然', '温暖活力'] },
  { id: 7, name: '梵高 ·《星月夜》', subtitle: '后印象派深邃普鲁士蓝夜空与明黄星辉对比', sourceCategory: PaletteSource.MASTER_PAINTING, artistOrHero: '文森特·梵高', artworkTitle: '星月夜 (1889)', coverImageUrl: '/uploads/palettes/art-vangogh.jpg', colors: ['#1D3557', '#F4C430', '#14213D', '#E8F0F8'], ratios: [44, 24, 18, 14], moodTags: ['深蓝明黄', '数据大屏'] },
  { id: 8, name: '莫奈 ·《睡莲》', subtitle: '印象派低饱和雾蓝水色与柔和藕粉点缀', sourceCategory: PaletteSource.MASTER_PAINTING, artistOrHero: '克劳德·莫奈', artworkTitle: '睡莲系列', coverImageUrl: '/uploads/palettes/art-monet.jpg', colors: ['#5C8AA6', '#D98892', '#6B9E78', '#F4F6F2'], ratios: [36, 22, 24, 18], moodTags: ['莫兰迪柔色', '轻盈护眼'] },
  { id: 9, name: '葛饰北斋 ·《神奈川冲浪里》', subtitle: '浮世绘经典普鲁士蓝配米白和纸与赭木色', sourceCategory: PaletteSource.MASTER_PAINTING, artistOrHero: '葛饰北斋', artworkTitle: '神奈川冲浪里', coverImageUrl: '/uploads/palettes/art-hokusai.jpg', colors: ['#1B4965', '#F4F1EA', '#D4A373', '#2B3A4A'], ratios: [42, 28, 16, 14], moodTags: ['版画质感', '稳重清爽'] },
  { id: 10, name: '王希孟 ·《千里江山图》', subtitle: '北宋青绿山水矿物石青石绿与宋绢米黄', sourceCategory: PaletteSource.MASTER_PAINTING, artistOrHero: '王希孟', artworkTitle: '千里江山图', coverImageUrl: '/uploads/palettes/art-wangximeng.jpg', colors: ['#1E6B52', '#2C5E7A', '#C99E52', '#F4EFE2'], ratios: [36, 28, 20, 16], moodTags: ['宋代美学', '青绿典雅'] },
  { id: 11, name: '克里姆特 ·《吻》', subtitle: '维也纳分离派鎏金琥珀与深褐几何质感', sourceCategory: PaletteSource.MASTER_PAINTING, artistOrHero: '克里姆特', artworkTitle: '吻 (1907)', coverImageUrl: '/uploads/palettes/art-klimt.jpg', colors: ['#D4A017', '#8C5A2B', '#1F1A17', '#FAF3E0'], ratios: [40, 24, 18, 18], moodTags: ['暖金奢华', '几何秩序'] },
  { id: 12, name: '维米尔 ·《戴珍珠耳环的少女》', subtitle: '荷兰风俗画明暗群青、暖金头巾与深黑背景', sourceCategory: PaletteSource.MASTER_PAINTING, artistOrHero: '维米尔', artworkTitle: '戴珍珠耳环的少女', coverImageUrl: '/uploads/palettes/art-vermeer.jpg', colors: ['#26547C', '#D9A441', '#16181D', '#F5F2EB'], ratios: [38, 24, 22, 16], moodTags: ['明暗对比', '经典耐看'] },
  { id: 13, name: '百里守约 · 朱雀志', subtitle: '赤焰朱雀纹配玄铁暗底与鎏金狙击准星，燃感极强', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 百里守约', artworkTitle: '朱雀志皮肤海报', coverImageUrl: '/uploads/palettes/hok-bailishouyue.jpg', colors: ['#D9381E', '#1A1A1F', '#F4A236', '#F5F3EE'], ratios: [38, 30, 18, 14], moodTags: ['朱雀炽焰', '硬朗凌厉'] },
  { id: 14, name: '铠 · 曙光守护者', subtitle: '翠绿圣光之刃配暗钢铠甲与琥珀金纹，极具科技圣殿感', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 铠', artworkTitle: '曙光守护者海报', coverImageUrl: '/uploads/palettes/hok-kai.jpg', colors: ['#1B7F6B', '#14191F', '#E2B857', '#EEF6F3'], ratios: [36, 30, 20, 14], moodTags: ['圣光翡翠', '冷峻科技'] },
  { id: 15, name: '安琪拉 · 时之奇旅', subtitle: '二次元漫画格莓粉、晴蓝与明黄撞色，年轻明快', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 安琪拉', artworkTitle: '时之奇旅设计海报', coverImageUrl: '/uploads/palettes/hok-anqila.jpg', colors: ['#E84A7F', '#2D6CDF', '#FFD166', '#FAF7FB'], ratios: [36, 28, 20, 16], moodTags: ['二次元漫感', '高饱撞色'] },
  { id: 16, name: '安琪拉 · 颠倒童话·魔镜', subtitle: '荣耀典藏暗黑童话：毒苹果绯红、乌木暗褐与星芒香槟金华丽反差', sourceCategory: PaletteSource.HOK_POSTER, artistOrHero: '王者荣耀 · 安琪拉 (荣耀典藏)', artworkTitle: '颠倒童话·魔镜 荣耀典藏海报', coverImageUrl: '/uploads/palettes/hok-anqila-diancang.jpg', colors: ['#C8282D', '#261F24', '#F3C87B', '#FAF4EC'], ratios: [36, 26, 20, 18], moodTags: ['荣耀典藏', '暗黑童话', '绯红鎏金'] },
  { id: 17, name: '晴海暖阳 · 治愈油画', subtitle: '深海群青配暖阳奶油底与晴空金点缀，柔和护眼、松弛治愈', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 油画治愈', artworkTitle: '晴海暖阳 UI 色卡', coverImageUrl: '/uploads/palettes/trend-seaside.jpg', colors: ['#184D97', '#F6E9D3', '#1A2942', '#F6D081'], ratios: [36, 30, 16, 18], moodTags: ['油画治愈', '低饱和', '记录/生活'] },
  { id: 18, name: '雾紫莫兰迪 · 高级灰', subtitle: '雾感灰紫与暖石米白柔和过渡，低刺激耐看，笔记与作品集首选', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 莫兰迪灰', artworkTitle: '雾紫莫兰迪 UI 色卡', coverImageUrl: '/uploads/palettes/trend-morandi.jpg', colors: ['#72749A', '#F7F3EE', '#2A2B38', '#D9D2CC'], ratios: [36, 32, 16, 16], moodTags: ['莫兰迪', '高级灰', '笔记/作品集'] },
  { id: 19, name: '纸墨编辑 · 复古报刊', subtitle: '牛皮暖纸底配炭墨正文、钢青灰与朱红焦点，阅读和知识库质感拉满', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 纸墨复古', artworkTitle: '纸墨编辑 UI 色卡', coverImageUrl: '/uploads/palettes/trend-editorial.jpg', colors: ['#E85A4F', '#F4ECE4', '#2E2E2E', '#567C8D'], ratios: [30, 34, 20, 16], moodTags: ['复古纸墨', '杂志排版', '阅读/知识库'] },
  { id: 20, name: '冰蓝智控 · AI 伴随', subtitle: '通透冰蓝浅灰画布配冷静钴蓝与克制告警红，SaaS 与 AI 工作台标配', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 冰蓝 SaaS', artworkTitle: '冰蓝智控 UI 色卡', coverImageUrl: '/uploads/palettes/trend-aib2b.jpg', colors: ['#2F6BFF', '#EDF3FA', '#182234', '#E5484D'], ratios: [36, 34, 18, 12], moodTags: ['冰蓝SaaS', 'AI工作台', '清晰专业'] },
  { id: 21, name: '暗夜冰青 · 极客终端', subtitle: '深石板暗底搭霓虹冰青高光与科技靛蓝，开发工具与数据大屏利器', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 暗夜科技', artworkTitle: '暗夜冰青 UI 色卡', coverImageUrl: '/uploads/palettes/trend-cybercyan.jpg', colors: ['#3E62AD', '#161B24', '#E6EEF8', '#70F3FF'], ratios: [34, 32, 18, 16], moodTags: ['暗黑科技', '冰青高光', '开发/大屏'] },
  { id: 22, name: '奶油黄蓝 · 轻甜马卡龙', subtitle: '粉雾晴蓝配柔奶油黄与干净米白卡片，打卡学习与校园轻工具超讨喜', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 马卡龙撞色', artworkTitle: '奶油黄蓝 UI 色卡', coverImageUrl: '/uploads/palettes/trend-macaron.jpg', colors: ['#5DA9D6', '#FFFDF7', '#2F3A4A', '#F4DC84'], ratios: [34, 30, 16, 20], moodTags: ['马卡龙', '轻快校园', '打卡/学习'] },
  { id: 23, name: '曜石极简 · 黑白高级', subtitle: '纯黑炭灰与雪花白只靠字阶与留白拉开层次，智能家居与极简工具范本', sourceCategory: PaletteSource.UI_TREND, artistOrHero: '潮流色卡 · 极简黑白', artworkTitle: '曜石极简 UI 色卡', coverImageUrl: '/uploads/palettes/trend-mono.jpg', colors: ['#111318', '#F5F6F8', '#1C1F26', '#D9DEE7'], ratios: [32, 36, 18, 14], moodTags: ['极简黑白', '苹果质感', '工具/家居'] },
];
let nextPaletteId = 100;

const layouts = [
  { id: 1, name: 'Bento 便当盒栅格', platform: Platform.ANDROID, structureCode: 'BENTO_GRID', summary: '顶部状态卡 + 不等宽圆角模块拼贴，信息密度高且秩序井然', bestFor: '个人工作台 / 校园服务首页 / 状态总览', difficulty: 2, recommendedComponents: ['Jetpack Compose', 'Column/Row Weight', '26dp PorcelainCard'] },
  { id: 2, name: '双列瀑布流画廊', platform: Platform.ANDROID, structureCode: 'MASONRY_2COL', summary: '顶部吸顶分段筛选 + 交错纵横比双列卡片流，适合图文展示', bestFor: 'UI 灵感库 / 校园摄影 / 二手闲置展示', difficulty: 2, recommendedComponents: ['LazyVerticalStaggeredGrid', 'Coil AsyncImage', 'Haze TopBar'] },
  { id: 3, name: '悬浮液态玻璃 4-Tab', platform: Platform.ANDROID, structureCode: 'LIQUID_4TAB', summary: '内容 Edge-to-Edge 延伸到悬浮毛玻璃胶囊底栏之下，苹果级质感', bestFor: '全栈课程大作业主框架', difficulty: 2, recommendedComponents: ['Navigation Compose', 'HazeState', 'enableEdgeToEdge()'] },
  { id: 4, name: '轮播大图 + 悬浮双按钮', platform: Platform.ANDROID, structureCode: 'DETAIL_PAGER_CTA', summary: '顶部可滑动套图展示区 + 指标卡片 + 底部双功能悬浮动作条', bestFor: '案例详情 / 课程评价 / 预约确认页', difficulty: 1, recommendedComponents: ['HorizontalPager', 'LazyColumn', 'ApricotPrimaryButton'] },
  { id: 5, name: '深墨侧栏 + 数据看板', platform: Platform.WEB, structureCode: 'SIDEBAR_DASHBOARD', summary: '经典左侧导航栏 + 顶部 KPI 四宫格 + 平滑折线图与预警列表', bestFor: '教务后台 / 实验室监控 / 数据可视化', difficulty: 2, recommendedComponents: ['Vue 3 / React', 'Tailwind CSS', 'ECharts 5'] },
  { id: 6, name: '居中沉浸闪卡流', platform: Platform.WEB, structureCode: 'CENTER_FLASHCARD', summary: '极简无侧栏专注画布，中央大圆角翻转卡片 + 底部三态反馈按钮', bestFor: '背单词 / Markdown 闪卡 / 答题刷题', difficulty: 1, recommendedComponents: ['React / Vite', 'CSS 3D Transform', 'IndexedDB'] },
  { id: 7, name: '经典三栏桌面工作台', platform: Platform.JAVA, structureCode: 'DESKTOP_3PANE', summary: '左分类树 + 中列表流 + 右侧详尽编辑预览区，生产力软件标配', bestFor: 'JavaFX 代码笔记 / 离线知识库', difficulty: 2, recommendedComponents: ['JavaFX 21', 'SplitPane', 'FlatLaf'] },
  { id: 8, name: '左右分栏接口调试台', platform: Platform.JAVA, structureCode: 'SPLIT_API_STUDIO', summary: '顶部 URL 请求栏 + 下半区请求体/响应 JSON 左右双栏对照', bestFor: 'API 调试工具 / SQL 客户端 / 算法演示器', difficulty: 3, recommendedComponents: ['JavaFX / Spring Boot', 'RichTextFX', 'OkHttp'] },
  { id: 9, name: '时间轴堆叠卡片流', platform: Platform.ANDROID, structureCode: 'TIMELINE_STACK', summary: '左侧竖向时间节点轴 + 可展开堆叠任务卡片，进度与清单一眼看清', bestFor: '学习打卡 / 课设排期 / 习惯与日程追踪', difficulty: 1, recommendedComponents: ['Jetpack Compose', 'LazyColumn Timeline', 'AnimatedVisibility'] },
  { id: 10, name: '氛围感毛玻璃总控', platform: Platform.ANDROID, structureCode: 'GLASS_HERO_HUB', summary: '全屏渐变氛围底图 + 半透明毛玻璃指标卡与快捷圆钮，视觉高级不杂乱', bestFor: '专注计时 / 智能宿舍 / 音乐与天气控制中心', difficulty: 2, recommendedComponents: ['Haze Backdrop', 'GlassSurfaceCard', 'CircularDial'] },
  { id: 11, name: '双栏对比与滑块评测', platform: Platform.ANDROID, structureCode: 'COMPARE_MATRIX', summary: '顶部对象切换 + 左右双栏参数对照与前后滑块，决策展示极直观', bestFor: '方案对比 / 选课租房评测 / 滤镜修图对比', difficulty: 2, recommendedComponents: ['TwoColumnMatrix', 'BeforeAfterSlider', 'AnimatedContent'] },
  { id: 12, name: '主画布 + AI 伴随助手栏', platform: Platform.WEB, structureCode: 'AI_COPILOT_WORKSPACE', summary: '左窄图标导航 + 中央趋势图与 KPI 画布 + 右侧常驻 AI 伴随洞察与一键操作', bestFor: 'AI 编程助手 / 数据分析平台 / 智能教学工作台', difficulty: 2, recommendedComponents: ['React / Vue 3', 'Resizable Split', 'AI Co-Pilot Drawer'] },
  { id: 13, name: '杂志式非对称封面流', platform: Platform.WEB, structureCode: 'EDITORIAL_MAGAZINE', summary: '超大主角视觉卡 + 非对称副卡栅格与横向封面流，兼具阅读感与展示力', bestFor: '摄影作品集 / 校园媒体 / 模板与灵感社区', difficulty: 2, recommendedComponents: ['CSS Grid Asymmetric', 'Sticky Header', 'CoverFlow Carousel'] },
  { id: 14, name: '命令面板 + 可调分屏', platform: Platform.JAVA, structureCode: 'COMMAND_DOCK_STUDIO', summary: '顶部 Ctrl+K 命令搜索条 + 可拖拽分屏画布 + 底部悬浮快捷工具 Dock', bestFor: '本地效率工具 / 桌面 AI 终端 / 开发者插件台', difficulty: 3, recommendedComponents: ['JavaFX 21', 'CommandPalette Popup', 'Floating Dock'] },
];

const pageSkills: PageSkillRecordLike[] = BUILTIN_DESIGN_SYSTEM_SKILLS.map((seed, index) => ({
  id: index + 1,
  ...seed,
  isCustom: false,
}));

function findDemoDefaultSkill(): PageSkillRecordLike | null {
  return pageSkills.find((s) => s.slug === DEFAULT_PAGE_SKILL_SLUG) ?? null;
}

function resolveDemoProjectSkill(pageSkillId: number | null): PageSkillRecordLike | null {
  const explicit = pageSkillId !== null ? pageSkills.find((s) => s.id === pageSkillId) ?? null : null;
  return resolveEffectivePageSkill(explicit, findDemoDefaultSkill());
}

const themes = [
  { id: 1, title: '智能自习室座位监测', subtitle: 'Android + Node.js · 适合 2~3 人组队或单人多 Agent', platform: Platform.ANDROID, durationTag: DurationTag.COURSE_2W, badge: '高辨识度', difficulty: 2, isAntiCliche: true, highlights: ['楼层座位热力图可视化', '液态玻璃实时空座筛选', '预约离座超时释放机制'], pitfalls: '不要去接真实学校一卡通闸机接口，用后端定时模拟器生成实时人流波动数据即可。', previewImages: ['/uploads/seed/study-room-1.svg', '/uploads/seed/study-room-2.svg', '/uploads/seed/study-room-3.svg'] },
  { id: 2, title: '轻量 API 调试与文档台', subtitle: '告别传统图书管理 · 答辩演示极直观', platform: Platform.JAVA, durationTag: DurationTag.COURSE_2W, badge: 'Java / Web', difficulty: 3, isAntiCliche: true, highlights: ['请求耗时毫秒级监控', '环境变量一键切换', '响应结构自动转 Markdown 文档'], pitfalls: '第一版不做复杂鉴权脚本沙箱，聚焦 HTTP 方法、Header、JSON 美化与历史记录即可。', previewImages: ['/uploads/seed/api-studio-1.svg', '/uploads/seed/api-studio-2.svg', '/uploads/seed/java-notes-1.svg'] },
  { id: 3, title: '离线 Markdown 知识闪卡', subtitle: '3天急救首选 · SM-2 记忆曲线算法加持', platform: Platform.WEB, durationTag: DurationTag.SPRINT_3D, badge: '3天急救', difficulty: 1, isAntiCliche: true, highlights: ['导入笔记自动按 ## 切分卡片', 'SM-2 遗忘曲线调度', '极简翻转动画与热力图'], pitfalls: '别做富文本编辑器，直接解析标准 Markdown 标题与代码块最省时间。', previewImages: ['/uploads/seed/campus-market-1.svg', '/uploads/seed/campus-market-2.svg', '/uploads/seed/edu-dashboard-1.svg'] },
  { id: 4, title: '教务学情多维预警平台', subtitle: '毕业设计推荐 · 含可视化大屏与多端联动', platform: Platform.WEB, durationTag: DurationTag.CAPSTONE, badge: '毕设推荐', difficulty: 3, isAntiCliche: true, highlights: ['多维度成绩波动预警模型', '可交互学情图表看板', '移动端考勤与通知协同'], pitfalls: '数据样本用脚本批量生成 200 名脱敏学生记录，保证图表曲线真实饱满。', previewImages: ['/uploads/seed/edu-dashboard-1.svg', '/uploads/seed/edu-dashboard-2.svg', '/uploads/seed/course-login-2.svg'] },
];

interface MemProject {
  id: number;
  name: string;
  description: string;
  platform: Platform;
  durationTag: DurationTag;
  collabMode: CollabMode;
  inviteCode: string;
  ownerId: number;
  themeId: number | null;
  layoutTemplateId: number | null;
  pageSkillId: number | null;
  paletteName: string | null;
  agentRoles: string[];
  palette: string[];
  memberIds: Array<{ userId: number; role: string }>;
  moodboard: Array<{ id: number; uiExampleId: number; addedByUserId: number; note: string }>;
  tasks: Array<{ id: number; title: string; priority: TaskPriority; isDone: boolean; assigneeType: AssigneeType; assigneeUserId: number | null; assigneeLabel: string; agentBrief: string | null; dependsOnTaskId: number | null; sortOrder: number }>;
}

type MemTask = MemProject['tasks'][number];

const projects: MemProject[] = [
  {
    id: 1,
    name: '自习室课设',
    description: '结合 UI 参考情绪板与多 Agent 协作编排的校园自习室热力图项目',
    platform: Platform.ANDROID,
    durationTag: DurationTag.COURSE_2W,
    collabMode: CollabMode.SOLO_AGENTS,
    inviteCode: 'LG2026',
    ownerId: 1,
    themeId: 1,
    layoutTemplateId: 1,
    pageSkillId: 1,
    paletteName: '貂蝉 · 遇见胡旋',
    agentRoles: ['UI Agent', 'Backend Agent', 'AI Agent', 'QA Agent'],
    palette: ['#C84B24', '#1F6E7A', '#E5B567', '#F7F1E5'],
    memberIds: [{ userId: 1, role: 'OWNER' }],
    moodboard: [
      { id: 1, uiExampleId: 1, addedByUserId: 1, note: '主视觉热力图与卡片流骨架' },
      { id: 2, uiExampleId: 2, addedByUserId: 1, note: '参考数据曲线与统计排版' },
      { id: 3, uiExampleId: 4, addedByUserId: 1, note: '参考登录页与课表胶囊' },
      { id: 4, uiExampleId: 3, addedByUserId: 1, note: '参考规范文档导出排版' },
    ],
    tasks: [
      { id: 1, title: '搭建 Express + MySQL 接口', priority: TaskPriority.MVP, isDone: true, assigneeType: AssigneeType.AGENT, assigneeUserId: null, assigneeLabel: 'Backend Agent', agentBrief: '作为 Backend Agent，使用 Express + Prisma + MySQL 完成用户鉴权、自习室楼层空座接口与 REST 契约。', dependsOnTaskId: null, sortOrder: 1 },
      { id: 2, title: '按情绪板复刻 Compose 画廊', priority: TaskPriority.MVP, isDone: true, assigneeType: AssigneeType.AGENT, assigneeUserId: null, assigneeLabel: 'UI Agent', agentBrief: '作为 UI Agent，严格依据 DESIGN.md 用 Jetpack Compose 实现双列瀑布流、大师配色与液态玻璃底栏。', dependsOnTaskId: 1, sortOrder: 2 },
      { id: 3, title: '接入视觉拆解 JSON 解析', priority: TaskPriority.MVP, isDone: false, assigneeType: AssigneeType.AGENT, assigneeUserId: null, assigneeLabel: 'AI Agent', agentBrief: '作为 AI Agent，对接 OpenAI 兼容多模态模型解析 UI 截图并返回严格 JSON。', dependsOnTaskId: 1, sortOrder: 3 },
      { id: 4, title: '接口联调与答辩文档生成', priority: TaskPriority.BONUS, isDone: false, assigneeType: AssigneeType.AGENT, assigneeUserId: null, assigneeLabel: 'QA Agent', agentBrief: '作为 QA Agent，验证端到端闭环并输出 README.md 与答辩提纲。', dependsOnTaskId: 2, sortOrder: 4 },
    ],
  },
  {
    id: 2,
    name: '教务数据看板课设',
    description: '3人小组协作的 Web 现代学情看板项目',
    platform: Platform.WEB,
    durationTag: DurationTag.COURSE_2W,
    collabMode: CollabMode.HUMAN_TEAM,
    inviteCode: 'TEAM88',
    ownerId: 1,
    themeId: 4,
    layoutTemplateId: 5,
    pageSkillId: null,
    paletteName: '梵高 ·《星月夜》',
    agentRoles: ['UI Agent', 'Backend Agent', 'AI Agent', 'QA Agent'],
    palette: ['#1D3557', '#F4C430', '#14213D', '#E8F0F8'],
    memberIds: [{ userId: 1, role: 'OWNER' }, { userId: 2, role: 'MEMBER' }],
    moodboard: [
      { id: 5, uiExampleId: 2, addedByUserId: 1, note: '核心大屏图表风格参考' },
      { id: 6, uiExampleId: 5, addedByUserId: 2, note: '侧边栏目录结构参考' },
    ],
    tasks: [
      { id: 5, title: '设计教务统计 MySQL 表结构', priority: TaskPriority.MVP, isDone: true, assigneeType: AssigneeType.HUMAN, assigneeUserId: 2, assigneeLabel: '陈同学', agentBrief: null, dependsOnTaskId: null, sortOrder: 1 },
      { id: 6, title: '完成 Vue3 + ECharts 学情折线页', priority: TaskPriority.MVP, isDone: false, assigneeType: AssigneeType.HUMAN, assigneeUserId: 1, assigneeLabel: '林同学', agentBrief: null, dependsOnTaskId: 5, sortOrder: 2 },
    ],
  },
];
let nextProjectId = 3;
let nextTaskId = 7;
let nextMoodboardId = 7;

function serializeProject(p: MemProject) {
  const lt = layouts.find((l) => l.id === p.layoutTemplateId) || null;
  const effectiveSkill = resolveDemoProjectSkill(p.pageSkillId);
  return {
    id: p.id,
    name: p.name,
    description: p.description,
    platform: p.platform,
    durationTag: p.durationTag,
    collabMode: p.collabMode,
    inviteCode: p.inviteCode,
    ownerId: p.ownerId,
    themeId: p.themeId,
    paletteName: p.paletteName,
    layoutTemplate: lt,
    pageSkill: effectiveSkill ? formatPageSkill(effectiveSkill) : null,
    agentRoles: p.agentRoles,
    palette: p.palette,
    progress: taskStats(p).progress,
    members: p.memberIds.map((m) => {
      const u = users.find((x) => x.id === m.userId)!;
      return { userId: u.id, nickname: u.nickname, account: u.account, avatarColor: u.avatarColor, role: m.role };
    }),
    moodboard: p.moodboard.map((m) => {
      const ex = uiExamples.find((e) => e.id === m.uiExampleId)!;
      const adder = users.find((u) => u.id === m.addedByUserId);
      return {
        id: m.id,
        uiExampleId: m.uiExampleId,
        title: ex.title,
        techStack: ex.techStack,
        coverImageUrl: ex.coverImageUrl,
        palette: ex.palette,
        note: m.note,
        addedBy: adder?.nickname || '同学',
      };
    }),
    tasks: p.tasks,
  };
}

// Health
app.get('/api/v1/health', (_req, res) => {
  return ok(res, {
    service: 'linggou-server',
    status: 'up',
    storageMode: 'demo-memory',
    aiConfigured: Boolean(env.aiApiKey),
    time: new Date().toISOString(),
  });
});

// Auth
app.post('/api/v1/auth/register', async (req, res) => {
  const account = String(req.body?.account || '').trim();
  const password = String(req.body?.password || '');
  const nickname = String(req.body?.nickname || '').trim();
  if (account.length < 3 || password.length < 6 || !nickname) return fail(res, 400, '请检查账号、密码(>=6位)与昵称');
  if (users.some((u) => u.account === account)) return fail(res, 409, '该账号已注册');
  const u: MemUser = { id: nextUserId++, account, passwordHash: await bcrypt.hash(password, 10), nickname, avatarColor: '#F25A1C' };
  users.push(u);
  const token = signToken({ userId: u.id, account: u.account, nickname: u.nickname });
  return ok(res, { token, user: { id: u.id, account: u.account, nickname: u.nickname, avatarColor: u.avatarColor } });
});

app.post('/api/v1/auth/login', async (req, res) => {
  const account = String(req.body?.account || '').trim();
  const password = String(req.body?.password || '');
  const u = users.find((x) => x.account === account);
  if (!u || !(await bcrypt.compare(password, u.passwordHash))) return fail(res, 401, '账号或密码不正确');
  const token = signToken({ userId: u.id, account: u.account, nickname: u.nickname });
  return ok(res, { token, user: { id: u.id, account: u.account, nickname: u.nickname, avatarColor: u.avatarColor } });
});

app.get('/api/v1/auth/me', requireAuth, (req: AuthedRequest, res) => {
  const u = users.find((x) => x.id === req.user!.userId);
  if (!u) return fail(res, 404, '用户不存在');
  const uploadedCount = uiExamples.filter((e) => e.uploaderId === u.id).length;
  const projectCount = projects.filter((p) => p.memberIds.some((m) => m.userId === u.id)).length;
  return ok(res, { id: u.id, account: u.account, nickname: u.nickname, avatarColor: u.avatarColor, uploadedCount, projectCount });
});

// Gallery
app.get('/api/v1/gallery', (req, res) => {
  const platform = String(req.query.platform || '').toUpperCase();
  const category = String(req.query.category || '').toUpperCase();
  const q = String(req.query.q || '').trim().toLowerCase();
  const list = uiExamples.filter((item) => {
    if (platform && item.platform !== platform) return false;
    if (category && item.category !== category) return false;
    if (q && !item.title.toLowerCase().includes(q) && !item.techStack.toLowerCase().includes(q)) return false;
    return true;
  });
  return ok(
    res,
    list.map((i) => ({
      id: i.id,
      title: i.title,
      platform: i.platform,
      category: i.category,
      techStack: i.techStack,
      difficulty: i.difficulty,
      coverImageUrl: i.coverImageUrl,
      aspectRatio: i.aspectRatio,
      palette: i.palette,
      sourceType: i.sourceType,
      screenCount: i.screens.length,
    })),
  );
});

app.get('/api/v1/gallery/:id', (req, res) => {
  const id = Number(req.params.id);
  const item = uiExamples.find((i) => i.id === id);
  if (!item) return fail(res, 404, '未找到该 UI 图例');
  const uploader = item.uploaderId ? users.find((u) => u.id === item.uploaderId) : null;
  return ok(res, { ...item, uploader: uploader ? { id: uploader.id, nickname: uploader.nickname } : null });
});

app.post('/api/v1/gallery/upload', requireAuth, uploadGallery.single('image'), (req: AuthedRequest, res) => {
  if (!req.file) return fail(res, 400, '请选择图片');
  const id = nextExampleId++;
  const imageUrl = `/uploads/user/${req.file.filename}`;
  const item: MemUiExample = {
    id,
    title: String(req.body.title || '').trim() || '我的 UI 参考截图',
    platform: (String(req.body.platform || 'ANDROID').toUpperCase() as Platform) || Platform.ANDROID,
    category: (String(req.body.category || 'MOBILE_HOME').toUpperCase() as UiCategory) || UiCategory.MOBILE_HOME,
    techStack: String(req.body.techStack || '').trim() || '自定义截图',
    difficulty: 2,
    coverImageUrl: imageUrl,
    aspectRatio: 0.72,
    palette: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
    aiBreakdown: null,
    sourceType: SourceType.USER_UPLOAD,
    uploaderId: req.user!.userId,
    screens: [{ id: id * 10, exampleId: id, imageUrl, caption: String(req.body.title || '参考截图'), sortOrder: 1 }],
  };
  uiExamples.unshift(item);
  return ok(res, { ...item, screenCount: 1 });
});

app.post('/api/v1/gallery/:id/ai-analyze', requireAuth, async (req, res) => {
  const item = uiExamples.find((i) => i.id === Number(req.params.id));
  if (!item) return fail(res, 404, '未找到图例');
  const { mode, result } = await analyzeUiExample({
    title: item.title,
    platform: item.platform,
    techStack: item.techStack,
    coverImageUrl: item.coverImageUrl,
    paletteJson: item.palette,
  });
  item.aiBreakdown = result;
  return ok(res, { mode, aiBreakdown: result });
});

// Inspiration (Palettes + Layouts)
app.get('/api/v1/inspiration/palettes', (req, res) => {
  const source = String(req.query.source || '').toUpperCase();
  const q = String(req.query.q || '').trim().toLowerCase();
  const list = palettes.filter((p) => {
    if (source && p.sourceCategory !== source) return false;
    if (q && ![p.name, p.artistOrHero, p.artworkTitle, p.subtitle].some((s) => s.toLowerCase().includes(q))) return false;
    return true;
  });
  return ok(res, list);
});

app.post('/api/v1/inspiration/palettes/upload', requireAuth, uploadPalette.single('image'), (req, res) => {
  if (!req.file) return fail(res, 400, '请选择海报或名画图片');
  let colors = ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'];
  let ratios = [40, 25, 20, 15];
  try {
    const c = JSON.parse(String(req.body.colorsJson || '[]'));
    if (Array.isArray(c) && c.length >= 4) colors = c.slice(0, 4).map(String);
    const r = JSON.parse(String(req.body.ratiosJson || '[]'));
    if (Array.isArray(r) && r.length >= 4) ratios = r.slice(0, 4).map(Number);
  } catch { /* ignore */ }
  const created = {
    id: nextPaletteId++,
    name: String(req.body.name || '').trim() || '自定义取色',
    subtitle: String(req.body.subtitle || '').trim() || '相册图片自动取色',
    sourceCategory: (String(req.body.sourceCategory || 'USER_UPLOAD').toUpperCase() as PaletteSource) || PaletteSource.USER_UPLOAD,
    artistOrHero: String(req.body.artistOrHero || '').trim() || '个人收藏',
    artworkTitle: String(req.body.artworkTitle || '').trim() || '自定义海报',
    coverImageUrl: `/uploads/palettes/user/${req.file.filename}`,
    colors,
    ratios,
    moodTags: ['相册提取'],
  };
  palettes.unshift(created);
  return ok(res, created);
});

app.get('/api/v1/inspiration/layouts', (req, res) => {
  const platform = String(req.query.platform || '').toUpperCase();
  if (platform === Platform.DESKTOP) {
    return ok(
      res,
      layouts.filter(
        (l) =>
          l.structureCode === 'DESKTOP_3PANE' ||
          l.structureCode === 'SPLIT_API_STUDIO' ||
          l.structureCode === 'COMMAND_DOCK_STUDIO',
      ),
    );
  }
  return ok(res, platform ? layouts.filter((l) => l.platform === platform) : layouts);
});

app.get('/api/v1/inspiration/skills', (req, res) => {
  const platform = String(req.query.platform || '').toUpperCase();
  const q = String(req.query.q || '').trim().toLowerCase();
  const list = pageSkills.filter((s) => {
    if (platform && s.platform !== platform) return false;
    if (q && ![s.slug, s.name, s.summary, s.sourceRef, s.targetUrl].some((v) => v.toLowerCase().includes(q))) {
      return false;
    }
    return true;
  });
  return ok(res, sortPageSkills(list).map(formatPageSkill));
});

// Themes
app.get('/api/v1/themes', (req, res) => {
  const duration = String(req.query.duration || '').toUpperCase();
  const platform = String(req.query.platform || '').toUpperCase();
  return ok(
    res,
    themes.filter((t) => (!duration || t.durationTag === duration) && (!platform || t.platform === platform)),
  );
});

app.post('/api/v1/themes/ai-remix', requireAuth, async (req, res) => {
  const result = await remixThemes({
    platform: req.body?.platform || Platform.ANDROID,
    durationTag: req.body?.durationTag || DurationTag.COURSE_2W,
    keywords: String(req.body?.keywords || ''),
    alternate: req.body?.alternate === true,
  });
  return ok(res, result);
});

// Projects
app.get('/api/v1/projects', requireAuth, (req: AuthedRequest, res) => {
  const mine = projects.filter((p) => p.memberIds.some((m) => m.userId === req.user!.userId));
  return ok(
    res,
    mine.map((p) => {
      return {
        id: p.id,
        name: p.name,
        platform: p.platform,
        durationTag: p.durationTag,
        collabMode: p.collabMode,
        inviteCode: p.inviteCode,
        ...taskStats(p),
        memberCount: p.memberIds.length,
        moodboardCount: p.moodboard.length,
      };
    }),
  );
});

app.post('/api/v1/projects', requireAuth, (req: AuthedRequest, res) => {
  const defaultSkill = findDemoDefaultSkill();
  const requestedSkillId = req.body?.pageSkillId;
  const pageSkillId =
    typeof requestedSkillId === 'number'
      ? requestedSkillId
      : requestedSkillId === null
        ? null
        : defaultSkill?.id ?? null;
  const desktopLayout =
    req.body?.platform === Platform.DESKTOP
      ? layouts.find((l) => l.structureCode === 'DESKTOP_3PANE')
      : undefined;
  const p: MemProject = {
    id: nextProjectId++,
    name: String(req.body?.name || '').trim() || '新建项目',
    description: String(req.body?.description || ''),
    platform: req.body?.platform || Platform.ANDROID,
    durationTag: req.body?.durationTag || DurationTag.COURSE_2W,
    collabMode: req.body?.collabMode || CollabMode.SOLO_AGENTS,
    inviteCode: `LG${Math.floor(1000 + Math.random() * 9000)}`,
    ownerId: req.user!.userId,
    themeId: req.body?.themeId ?? null,
    layoutTemplateId:
      req.body?.platform === Platform.DESKTOP ? desktopLayout?.id ?? null : 1,
    pageSkillId,
    paletteName: '落日炽橙 · 默认',
    agentRoles: ['UI Agent', 'Backend Agent', 'AI Agent', 'QA Agent'],
    palette: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
    memberIds: [{ userId: req.user!.userId, role: 'OWNER' }],
    moodboard: [],
    tasks: [],
  };
  projects.unshift(p);
  return ok(res, serializeProject(p));
});

app.post('/api/v1/projects/join', requireAuth, (req: AuthedRequest, res) => {
  const code = String(req.body?.inviteCode || '').trim().toUpperCase();
  const p = projects.find((x) => x.inviteCode === code);
  if (!p) return fail(res, 404, '未找到该邀请码对应的项目');
  if (!p.memberIds.some((m) => m.userId === req.user!.userId)) {
    p.memberIds.push({ userId: req.user!.userId, role: 'MEMBER' });
  }
  return ok(res, serializeProject(p));
});

app.get('/api/v1/projects/:id', requireAuth, (req: AuthedRequest, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  return ok(res, serializeProject(p));
});

app.patch('/api/v1/projects/:id', requireAuth, (req, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  if (req.body?.name) p.name = String(req.body.name);
  if (req.body?.collabMode) {
    p.collabMode = req.body.collabMode;
    if (
      p.collabMode === CollabMode.HUMAN_TEAM &&
      !p.tasks.some((t) => t.assigneeType === AssigneeType.HUMAN)
    ) {
      const m0 = users.find((u) => u.id === p.memberIds[0]?.userId);
      const m1 = users.find((u) => u.id === p.memberIds[1]?.userId);
      const seeded = [
        { title: `设计「${p.name}」数据结构与模块`, priority: TaskPriority.MVP, assigneeType: AssigneeType.HUMAN, assigneeUserId: m0?.id ?? null, assigneeLabel: m0?.nickname ?? '组长', agentBrief: null },
        { title: `复刻情绪板核心 UI 页面 (${p.platform})`, priority: TaskPriority.MVP, assigneeType: AssigneeType.HUMAN, assigneeUserId: m1?.id ?? null, assigneeLabel: m1?.nickname ?? '待认领', agentBrief: null },
        { title: '完成核心交互与前后端数据联调', priority: TaskPriority.MVP, assigneeType: AssigneeType.HUMAN, assigneeUserId: m0?.id ?? null, assigneeLabel: m0?.nickname ?? '组长', agentBrief: null },
        { title: '整理答辩 PPT 截图与演示文档', priority: TaskPriority.BONUS, assigneeType: AssigneeType.HUMAN, assigneeUserId: m1?.id ?? null, assigneeLabel: m1?.nickname ?? '待认领', agentBrief: null },
      ];
      for (const s of seeded) {
        p.tasks.push({
          id: nextTaskId++,
          title: s.title,
          priority: s.priority,
          isDone: false,
          assigneeType: s.assigneeType,
          assigneeUserId: s.assigneeUserId,
          assigneeLabel: s.assigneeLabel,
          agentBrief: s.agentBrief,
          dependsOnTaskId: null,
          sortOrder: p.tasks.length + 1,
        });
      }
    }
  }
  if (Array.isArray(req.body?.palette) && req.body.palette.length >= 4) p.palette = req.body.palette.map(String);
  if (req.body?.paletteName !== undefined) p.paletteName = req.body.paletteName;
  if (req.body?.layoutTemplateId !== undefined) p.layoutTemplateId = req.body.layoutTemplateId;
  if (req.body?.pageSkillId !== undefined) {
    if (typeof req.body.pageSkillId === 'number' && !pageSkills.some((s) => s.id === req.body.pageSkillId)) {
      return fail(res, 404, '指定的设计规范不存在');
    }
    p.pageSkillId = req.body.pageSkillId;
  }
  return ok(res, serializeProject(p));
});

app.post('/api/v1/projects/:id/agent-work', requireAuth, (req: AuthedRequest, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  if (!p.memberIds.some((m) => m.userId === req.user!.userId)) {
    return fail(res, 403, '无权操作该项目');
  }
  if (p.collabMode !== CollabMode.SOLO_AGENTS) {
    return fail(res, 400, '仅 SOLO_AGENTS 模式支持多 Agent 同步');
  }
  const parsed = agentWorkRequestSchema.safeParse(req.body);
  if (!parsed.success) {
    return fail(res, 400, parsed.error.issues[0]?.message || '同步参数无效');
  }

  const currentAgentTasks = p.tasks
    .filter((task) => task.assigneeType === AssigneeType.AGENT)
    .map((task) => ({
      id: task.id,
      title: task.title,
      priority: task.priority === TaskPriority.BONUS ? ('BONUS' as const) : ('MVP' as const),
      isDone: task.isDone,
      assigneeLabel: task.assigneeLabel,
      agentBrief: task.agentBrief,
      dependsOnTaskId: task.dependsOnTaskId,
      sortOrder: task.sortOrder,
    }));

  let plan: AgentWorkSyncPlan;
  try {
    plan = planAgentWorkSync({
      currentAgentTasks,
      expected: parsed.data.expected,
      tasks: parsed.data.tasks,
    });
  } catch (error) {
    if (error instanceof AgentWorkError) return fail(res, error.status, error.message);
    console.error('Agent work sync failed', error);
    return fail(res, 500, '同步任务失败，请刷新后重试');
  }

  const keyToFinalId = new Map<string, number>();
  for (const item of plan.desired) {
    if (item.sourceId > 0) keyToFinalId.set(item.key, item.sourceId);
  }
  const createdIds = new Map<number, number>();
  for (const item of plan.desired) {
    if (item.sourceId < 0) {
      const id = nextTaskId++;
      createdIds.set(item.sourceId, id);
      keyToFinalId.set(item.key, id);
    }
  }

  const deleteSet = new Set(plan.deleteTaskIds);
  const updatedById = new Map<number, MemTask>();
  const createdTasks: MemTask[] = [];
  for (const item of plan.desired) {
    const firstDependencyKey = item.dependencyKeys[0];
    const dependencyId = firstDependencyKey ? keyToFinalId.get(firstDependencyKey) : undefined;
    const base = {
      title: item.title,
      priority: item.priority === 'BONUS' ? TaskPriority.BONUS : TaskPriority.MVP,
      isDone: item.isDone,
      assigneeType: AssigneeType.AGENT,
      assigneeUserId: null as number | null,
      assigneeLabel: item.assigneeLabel,
      agentBrief: item.agentBrief,
      dependsOnTaskId: dependencyId ?? null,
      sortOrder: item.sortOrder,
    };
    if (item.sourceId > 0) {
      const existing = p.tasks.find((task) => task.id === item.sourceId);
      if (existing) updatedById.set(item.sourceId, { ...existing, ...base });
      continue;
    }
    const newId = createdIds.get(item.sourceId);
    if (newId !== undefined) createdTasks.push({ id: newId, ...base });
  }

  p.tasks = p.tasks
    .filter((task) => !deleteSet.has(task.id))
    .map((task) => updatedById.get(task.id) ?? task)
    .concat(createdTasks)
    .sort((a, b) => a.sortOrder - b.sortOrder || a.id - b.id);

  return ok(res, serializeProject(p));
});

app.post('/api/v1/projects/:id/moodboard', requireAuth, (req: AuthedRequest, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  const exId = Number(req.body?.uiExampleId);
  if (!p || !uiExamples.some((e) => e.id === exId)) return fail(res, 404, '项目或图例不存在');
  if (!p.moodboard.some((m) => m.uiExampleId === exId)) {
    p.moodboard.unshift({ id: nextMoodboardId++, uiExampleId: exId, addedByUserId: req.user!.userId, note: String(req.body?.note || '') });
  }
  return ok(res, serializeProject(p));
});

app.post('/api/v1/projects/:id/tasks', requireAuth, (req, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  p.tasks.push({
    id: nextTaskId++,
    title: String(req.body?.title || '新任务'),
    priority: req.body?.priority || TaskPriority.MVP,
    isDone: false,
    assigneeType: req.body?.assigneeType || AssigneeType.AGENT,
    assigneeUserId: null,
    assigneeLabel: String(req.body?.assigneeLabel || 'UI Agent'),
    agentBrief: req.body?.agentBrief ?? null,
    dependsOnTaskId: null,
    sortOrder: p.tasks.length + 1,
  });
  return ok(res, serializeProject(p));
});

app.patch('/api/v1/projects/:id/tasks/:taskId', requireAuth, (req: AuthedRequest, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  if (!p.memberIds.some((m) => m.userId === req.user!.userId)) {
    return fail(res, 403, '无权操作该项目');
  }
  const t = p.tasks.find((x) => x.id === Number(req.params.taskId));
  if (!t) return fail(res, 404, '任务不存在');
  if (req.body?.isDone === true && hasUnfinishedPrerequisite(t, p.tasks)) {
    return fail(res, 400, '存在未完成的前置任务，不能标记为已完成');
  }
  const wasDone = t.isDone;
  if (typeof req.body?.isDone === 'boolean') t.isDone = req.body.isDone;
  if (req.body?.title) t.title = String(req.body.title);
  if (req.body?.assigneeLabel) t.assigneeLabel = String(req.body.assigneeLabel);
  if (wasDone && req.body?.isDone === false) {
    const revertIds = collectDownstreamAutoTaskIds(t.id, p.tasks);
    const revertSet = new Set(revertIds);
    for (const task of p.tasks) {
      if (revertSet.has(task.id) && task.assigneeType === AssigneeType.AGENT) {
        task.isDone = false;
      }
    }
  }
  return ok(res, serializeProject(p));
});

app.post('/api/v1/projects/:id/ai-plan', requireAuth, async (req, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  const { mode, tasks } = await planProjectTasks({
    projectName: p.name,
    description: p.description,
    platform: p.platform,
    durationTag: p.durationTag,
    collabMode: p.collabMode,
    moodboardTitles: p.moodboard.map((m) => uiExamples.find((e) => e.id === m.uiExampleId)?.title || ''),
    agentRoles: p.agentRoles,
    memberNicknames: p.memberIds.map((m) => users.find((u) => u.id === m.userId)?.nickname || '同学'),
  });
  for (const t of tasks) {
    p.tasks.push({
      id: nextTaskId++,
      title: t.title,
      priority: t.priority,
      isDone: false,
      assigneeType: t.assigneeType,
      assigneeUserId: null,
      assigneeLabel: t.assigneeLabel,
      agentBrief: t.agentBrief ?? null,
      dependsOnTaskId: null,
      sortOrder: p.tasks.length + 1,
    });
  }
  return ok(res, { mode, project: serializeProject(p) });
});

app.get('/api/v1/projects/:id/export', requireAuth, (req, res) => {
  const p = projects.find((x) => x.id === Number(req.params.id));
  if (!p) return fail(res, 404, '项目不存在');
  const lt = layouts.find((l) => l.id === p.layoutTemplateId) || null;
  const effectiveSkill = resolveDemoProjectSkill(p.pageSkillId);
  const exportable: ExportableProject = {
    id: p.id,
    name: p.name,
    description: p.description,
    platform: p.platform,
    durationTag: p.durationTag,
    collabMode: p.collabMode,
    inviteCode: p.inviteCode,
    paletteName: p.paletteName,
    layoutTemplate: lt
      ? {
          name: lt.name,
          structureCode: lt.structureCode,
          summary: lt.summary,
          recommendedComponentsJson: lt.recommendedComponents,
        }
      : null,
    pageSkill: effectiveSkill,
    agentRolesJson: p.agentRoles,
    paletteOverrideJson: p.palette,
    members: p.memberIds.map((m) => {
      const u = users.find((x) => x.id === m.userId)!;
      return { role: m.role, user: { nickname: u.nickname, account: u.account } };
    }),
    moodboard: p.moodboard.map((m) => {
      const ex = uiExamples.find((e) => e.id === m.uiExampleId)!;
      return {
        note: m.note,
        uiExample: { title: ex.title, techStack: ex.techStack, paletteJson: ex.palette, coverImageUrl: ex.coverImageUrl },
      };
    }),
    tasks: p.tasks,
  };
  const typeRaw = String(req.query.type || 'agents_md').toLowerCase();
  const allowed = ['agents_md', 'design_md', 'skill_md', 'color_kt', 'css', 'readme_md'] as const;
  const exportType = allowed.includes(typeRaw as (typeof allowed)[number]) ? (typeRaw as (typeof allowed)[number]) : 'agents_md';
  return ok(res, { type: exportType, ...generateExportContent(exportable, exportType) });
});

app.listen(env.port, '0.0.0.0', () => {
  console.log(`LingGou DEMO server listening on http://0.0.0.0:${env.port}`);
});
