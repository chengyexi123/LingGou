import {
  PrismaClient,
  Platform,
  UiCategory,
  SourceType,
  DurationTag,
  CollabMode,
  MemberRole,
  TaskPriority,
  AssigneeType,
  PaletteSource,
} from '@prisma/client';
import bcrypt from 'bcryptjs';
import {
  BuiltinPageSkillSeed,
  DEFAULT_PAGE_SKILL_SLUG,
  MATERIAL_DESIGN_3_SKILL,
  STRINGERS_IOS_SKILL,
  syncBuiltInPageSkills,
} from '../src/services/pageSkillService';

const prisma = new PrismaClient();

async function seedPalettesAndLayouts() {
  const paletteSeeds = [
        // 6 Honor of Kings Hero Design Posters
        {
          name: '貂蝉 · 遇见胡旋',
          subtitle: '敦煌飞天岩彩朱砂与西域石青撞色，视觉张力极强',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 貂蝉',
          artworkTitle: '遇见胡旋设计海报',
          coverImageUrl: '/uploads/palettes/hok-diaochan.jpg',
          colorsJson: ['#C84B24', '#1F6E7A', '#E5B567', '#F7F1E5'],
          ratiosJson: [40, 28, 18, 14],
          moodTagsJson: ['国风岩彩', '高对比', '文化类项目'],
        },
        {
          name: '杨玉环 · 遇见飞天',
          subtitle: '盛唐壁画绯红配青绿鎏金，温润典雅不刺眼',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 杨玉环',
          artworkTitle: '遇见飞天皮肤原画',
          coverImageUrl: '/uploads/palettes/hok-yangyuhuan.jpg',
          colorsJson: ['#D94B38', '#2A8C7D', '#E6B85C', '#F9F2E7'],
          ratiosJson: [38, 30, 18, 14],
          moodTagsJson: ['敦煌壁画', '明快华丽', '展示型应用'],
        },
        {
          name: '公孙离 · 祈雪灵祝',
          subtitle: '绯枫红与瑞雪白在墨紫夜色里极其锐利',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 公孙离',
          artworkTitle: '祈雪灵祝设计海报',
          coverImageUrl: '/uploads/palettes/hok-gongsunli.jpg',
          colorsJson: ['#D6323F', '#F8FAFC', '#1C191F', '#FDE8E8'],
          ratiosJson: [36, 34, 18, 12],
          moodTagsJson: ['绯红冷白', '锐利聚焦', '效率/社交'],
        },
        {
          name: '大乔 · 白鹤梁神女',
          subtitle: '水墨青瓷配石刻素白与江面鎏金，清雅冷暖相映',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 大乔',
          artworkTitle: '白鹤梁神女文化海报',
          coverImageUrl: '/uploads/palettes/hok-daqiao.jpg',
          colorsJson: ['#2B7A78', '#F2F7F6', '#17252A', '#D7A055'],
          ratiosJson: [34, 28, 18, 20],
          moodTagsJson: ['水墨青瓷', '江面鎏金', '校园/工具'],
        },
        {
          name: '李白 · 凤求凰',
          subtitle: '玄墨素白搭一抹朱砂赤金，工业与东方意境兼具',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 李白',
          artworkTitle: '凤求凰典藏海报',
          coverImageUrl: '/uploads/palettes/hok-libai.jpg',
          colorsJson: ['#D93829', '#F7F5F0', '#C89B3C', '#1B1E23'],
          ratiosJson: [32, 34, 18, 16],
          moodTagsJson: ['玄墨朱砂', '极简留白', '极客工具'],
        },
        {
          name: '瑶 · 遇见神鹿',
          subtitle: '九色鹿森林琉璃绿与暖阳琥珀，清新治愈',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 瑶',
          artworkTitle: '遇见神鹿设计海报',
          coverImageUrl: '/uploads/palettes/hok-yao.jpg',
          colorsJson: ['#2E8B6E', '#E8823A', '#FAF7F0', '#1D2B26'],
          ratiosJson: [38, 24, 24, 14],
          moodTagsJson: ['森系自然', '温暖活力', '健康/打卡'],
        },
        // 6 Master Paintings
        {
          name: '梵高 ·《星月夜》',
          subtitle: '后印象派深邃普鲁士蓝夜空与明黄星辉对比',
          sourceCategory: PaletteSource.MASTER_PAINTING,
          artistOrHero: '文森特·梵高',
          artworkTitle: '星月夜 (1889)',
          coverImageUrl: '/uploads/palettes/art-vangogh.jpg',
          colorsJson: ['#1D3557', '#F4C430', '#14213D', '#E8F0F8'],
          ratiosJson: [44, 24, 18, 14],
          moodTagsJson: ['深蓝明黄', '数据大屏', '暗夜看板'],
        },
        {
          name: '莫奈 ·《睡莲》',
          subtitle: '印象派低饱和雾蓝水色与柔和藕粉点缀',
          sourceCategory: PaletteSource.MASTER_PAINTING,
          artistOrHero: '克劳德·莫奈',
          artworkTitle: '睡莲系列',
          coverImageUrl: '/uploads/palettes/art-monet.jpg',
          colorsJson: ['#5C8AA6', '#D98892', '#6B9E78', '#F4F6F2'],
          ratiosJson: [36, 22, 24, 18],
          moodTagsJson: ['莫兰迪柔色', '轻盈护眼', '笔记/阅读'],
        },
        {
          name: '葛饰北斋 ·《神奈川冲浪里》',
          subtitle: '浮世绘经典普鲁士蓝配米白和纸与赭木色',
          sourceCategory: PaletteSource.MASTER_PAINTING,
          artistOrHero: '葛饰北斋',
          artworkTitle: '富岳三十六景·神奈川冲浪里',
          coverImageUrl: '/uploads/palettes/art-hokusai.jpg',
          colorsJson: ['#1B4965', '#F4F1EA', '#D4A373', '#2B3A4A'],
          ratiosJson: [42, 28, 16, 14],
          moodTagsJson: ['版画质感', '稳重清爽', 'Web/Java'],
        },
        {
          name: '王希孟 ·《千里江山图》',
          subtitle: '北宋青绿山水矿物石青石绿与宋绢米黄',
          sourceCategory: PaletteSource.MASTER_PAINTING,
          artistOrHero: '王希孟',
          artworkTitle: '千里江山图 (北宋)',
          coverImageUrl: '/uploads/palettes/art-wangximeng.jpg',
          colorsJson: ['#1E6B52', '#2C5E7A', '#C99E52', '#F4EFE2'],
          ratiosJson: [36, 28, 20, 16],
          moodTagsJson: ['宋代美学', '青绿典雅', '毕设展示'],
        },
        {
          name: '克里姆特 ·《吻》',
          subtitle: '维也纳分离派鎏金琥珀与深褐几何质感',
          sourceCategory: PaletteSource.MASTER_PAINTING,
          artistOrHero: '古斯塔夫·克里姆特',
          artworkTitle: '吻 (1907)',
          coverImageUrl: '/uploads/palettes/art-klimt.jpg',
          colorsJson: ['#D4A017', '#8C5A2B', '#1F1A17', '#FAF3E0'],
          ratiosJson: [40, 24, 18, 18],
          moodTagsJson: ['暖金奢华', '几何秩序', '创意作品集'],
        },
        {
          name: '维米尔 ·《戴珍珠耳环的少女》',
          subtitle: '荷兰风俗画明暗群青、暖金头巾与深黑背景',
          sourceCategory: PaletteSource.MASTER_PAINTING,
          artistOrHero: '约翰内斯·维米尔',
          artworkTitle: '戴珍珠耳环的少女 (1665)',
          coverImageUrl: '/uploads/palettes/art-vermeer.jpg',
          colorsJson: ['#26547C', '#D9A441', '#16181D', '#F5F2EB'],
          ratiosJson: [38, 24, 22, 16],
          moodTagsJson: ['明暗对比', '经典耐看', '全平台通用'],
        },
        {
          name: '百里守约 · 朱雀志',
          subtitle: '赤焰朱雀纹配玄铁暗底与鎏金狙击准星，燃感极强',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 百里守约',
          artworkTitle: '朱雀志皮肤海报',
          coverImageUrl: '/uploads/palettes/hok-bailishouyue.jpg',
          colorsJson: ['#D9381E', '#1A1A1F', '#F4A236', '#F5F3EE'],
          ratiosJson: [38, 30, 18, 14],
          moodTagsJson: ['朱雀炽焰', '硬朗凌厉', '竞技/工具'],
        },
        {
          name: '铠 · 曙光守护者',
          subtitle: '翠绿圣光之刃配暗钢铠甲与琥珀金纹，极具科技圣殿感',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 铠',
          artworkTitle: '曙光守护者海报',
          coverImageUrl: '/uploads/palettes/hok-kai.jpg',
          colorsJson: ['#1B7F6B', '#14191F', '#E2B857', '#EEF6F3'],
          ratiosJson: [36, 30, 20, 14],
          moodTagsJson: ['圣光翡翠', '冷峻科技', '效率/开发'],
        },
        {
          name: '安琪拉 · 时之奇旅',
          subtitle: '二次元漫画格莓粉、晴蓝与明黄撞色，年轻明快',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 安琪拉',
          artworkTitle: '时之奇旅设计海报',
          coverImageUrl: '/uploads/palettes/hok-anqila.jpg',
          colorsJson: ['#E84A7F', '#2D6CDF', '#FFD166', '#FAF7FB'],
          ratiosJson: [36, 28, 20, 16],
          moodTagsJson: ['二次元漫感', '高饱撞色', '社团/校园'],
        },
        {
          name: '安琪拉 · 颠倒童话·魔镜',
          subtitle: '荣耀典藏暗黑童话：毒苹果绯红、乌木暗褐与星芒香槟金华丽反差',
          sourceCategory: PaletteSource.HOK_POSTER,
          artistOrHero: '王者荣耀 · 安琪拉 (荣耀典藏)',
          artworkTitle: '颠倒童话·魔镜 荣耀典藏海报',
          coverImageUrl: '/uploads/palettes/hok-anqila-diancang.jpg',
          colorsJson: ['#C8282D', '#261F24', '#F3C87B', '#FAF4EC'],
          ratiosJson: [36, 26, 20, 18],
          moodTagsJson: ['荣耀典藏', '暗黑童话', '绯红鎏金'],
        },
        {
          name: '晴海暖阳 · 治愈油画',
          subtitle: '深海群青配暖阳奶油底与晴空金点缀，柔和护眼、松弛治愈',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 油画治愈',
          artworkTitle: '晴海暖阳 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-seaside.jpg',
          colorsJson: ['#184D97', '#F6E9D3', '#1A2942', '#F6D081'],
          ratiosJson: [36, 30, 16, 18],
          moodTagsJson: ['油画治愈', '低饱和', '记录/生活'],
        },
        {
          name: '雾紫莫兰迪 · 高级灰',
          subtitle: '雾感灰紫与暖石米白柔和过渡，低刺激耐看，笔记与作品集首选',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 莫兰迪灰',
          artworkTitle: '雾紫莫兰迪 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-morandi.jpg',
          colorsJson: ['#72749A', '#F7F3EE', '#2A2B38', '#D9D2CC'],
          ratiosJson: [36, 32, 16, 16],
          moodTagsJson: ['莫兰迪', '高级灰', '笔记/作品集'],
        },
        {
          name: '纸墨编辑 · 复古报刊',
          subtitle: '牛皮暖纸底配炭墨正文、钢青灰与朱红焦点，阅读和知识库质感拉满',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 纸墨复古',
          artworkTitle: '纸墨编辑 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-editorial.jpg',
          colorsJson: ['#E85A4F', '#F4ECE4', '#2E2E2E', '#567C8D'],
          ratiosJson: [30, 34, 20, 16],
          moodTagsJson: ['复古纸墨', '杂志排版', '阅读/知识库'],
        },
        {
          name: '冰蓝智控 · AI 伴随',
          subtitle: '通透冰蓝浅灰画布配冷静钴蓝与克制告警红，SaaS 与 AI 工作台标配',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 冰蓝 SaaS',
          artworkTitle: '冰蓝智控 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-aib2b.jpg',
          colorsJson: ['#2F6BFF', '#EDF3FA', '#182234', '#E5484D'],
          ratiosJson: [36, 34, 18, 12],
          moodTagsJson: ['冰蓝SaaS', 'AI工作台', '清晰专业'],
        },
        {
          name: '暗夜冰青 · 极客终端',
          subtitle: '深石板暗底搭霓虹冰青高光与科技靛蓝，开发工具与数据大屏利器',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 暗夜科技',
          artworkTitle: '暗夜冰青 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-cybercyan.jpg',
          colorsJson: ['#3E62AD', '#161B24', '#E6EEF8', '#70F3FF'],
          ratiosJson: [34, 32, 18, 16],
          moodTagsJson: ['暗黑科技', '冰青高光', '开发/大屏'],
        },
        {
          name: '奶油黄蓝 · 轻甜马卡龙',
          subtitle: '粉雾晴蓝配柔奶油黄与干净米白卡片，打卡学习与校园轻工具超讨喜',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 马卡龙撞色',
          artworkTitle: '奶油黄蓝 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-macaron.jpg',
          colorsJson: ['#5DA9D6', '#FFFDF7', '#2F3A4A', '#F4DC84'],
          ratiosJson: [34, 30, 16, 20],
          moodTagsJson: ['马卡龙', '轻快校园', '打卡/学习'],
        },
        {
          name: '曜石极简 · 黑白高级',
          subtitle: '纯黑炭灰与雪花白只靠字阶与留白拉开层次，智能家居与极简工具范本',
          sourceCategory: PaletteSource.UI_TREND,
          artistOrHero: '潮流色卡 · 极简黑白',
          artworkTitle: '曜石极简 UI 色卡',
          coverImageUrl: '/uploads/palettes/trend-mono.jpg',
          colorsJson: ['#111318', '#F5F6F8', '#1C1F26', '#D9DEE7'],
          ratiosJson: [32, 36, 18, 14],
          moodTagsJson: ['极简黑白', '苹果质感', '工具/家居'],
        },
      ];

  for (const item of paletteSeeds) {
    const exists = await prisma.colorPalette.findFirst({ where: { name: item.name } });
    if (!exists) {
      await prisma.colorPalette.create({ data: item });
    } else if (exists.coverImageUrl !== item.coverImageUrl) {
      await prisma.colorPalette.update({
        where: { id: exists.id },
        data: { coverImageUrl: item.coverImageUrl },
      });
    }
  }

  const layoutSeeds = [
    {
      name: 'Bento 便当盒栅格',
      platform: Platform.ANDROID,
      structureCode: 'BENTO_GRID',
      summary: '顶部状态卡 + 不等宽圆角模块拼贴，信息密度高且秩序井然',
      bestFor: '个人工作台 / 校园服务首页 / 状态总览',
      difficulty: 2,
      recommendedComponentsJson: ['Jetpack Compose', 'Column/Row Weight', '26dp PorcelainCard'],
    },
    {
      name: '双列瀑布流画廊',
      platform: Platform.ANDROID,
      structureCode: 'MASONRY_2COL',
      summary: '顶部吸顶分段筛选 + 交错纵横比双列卡片流，适合图文展示',
      bestFor: 'UI 灵感库 / 校园摄影 / 二手闲置展示',
      difficulty: 2,
      recommendedComponentsJson: ['LazyVerticalStaggeredGrid', 'Coil AsyncImage', 'Haze TopBar'],
    },
    {
      name: '悬浮液态玻璃 4-Tab',
      platform: Platform.ANDROID,
      structureCode: 'LIQUID_4TAB',
      summary: '内容 Edge-to-Edge 延伸到悬浮毛玻璃胶囊底栏之下，苹果级质感',
      bestFor: '全栈课程大作业主框架',
      difficulty: 2,
      recommendedComponentsJson: ['Navigation Compose', 'HazeState', 'enableEdgeToEdge()'],
    },
    {
      name: '轮播大图 + 悬浮双按钮',
      platform: Platform.ANDROID,
      structureCode: 'DETAIL_PAGER_CTA',
      summary: '顶部可滑动套图展示区 + 指标卡片 + 底部双功能悬浮动作条',
      bestFor: '案例详情 / 课程评价 / 预约确认页',
      difficulty: 1,
      recommendedComponentsJson: ['HorizontalPager', 'LazyColumn', 'ApricotPrimaryButton'],
    },
    {
      name: '深墨侧栏 + 数据看板',
      platform: Platform.WEB,
      structureCode: 'SIDEBAR_DASHBOARD',
      summary: '经典左侧导航栏 + 顶部 KPI 四宫格 + 平滑折线图与预警列表',
      bestFor: '教务后台 / 实验室监控 / 数据可视化',
      difficulty: 2,
      recommendedComponentsJson: ['Vue 3 / React', 'Tailwind CSS', 'ECharts 5'],
    },
    {
      name: '居中沉浸闪卡流',
      platform: Platform.WEB,
      structureCode: 'CENTER_FLASHCARD',
      summary: '极简无侧栏专注画布，中央大圆角翻转卡片 + 底部三态反馈按钮',
      bestFor: '背单词 / Markdown 闪卡 / 答题刷题',
      difficulty: 1,
      recommendedComponentsJson: ['React / Vite', 'CSS 3D Transform', 'IndexedDB'],
    },
    {
      name: '经典三栏桌面工作台',
      platform: Platform.JAVA,
      structureCode: 'DESKTOP_3PANE',
      summary: '左分类树 + 中列表流 + 右侧详尽编辑预览区，生产力软件标配',
      bestFor: 'JavaFX 代码笔记 / 离线知识库',
      difficulty: 2,
      recommendedComponentsJson: ['JavaFX 21', 'SplitPane', 'FlatLaf'],
    },
    {
      name: '左右分栏接口调试台',
      platform: Platform.JAVA,
      structureCode: 'SPLIT_API_STUDIO',
      summary: '顶部 URL 请求栏 + 下半区请求体/响应 JSON 左右双栏对照',
      bestFor: 'API 调试工具 / SQL 客户端 / 算法演示器',
      difficulty: 3,
      recommendedComponentsJson: ['JavaFX / Spring Boot', 'RichTextFX', 'OkHttp'],
    },
    {
      name: '时间轴堆叠卡片流',
      platform: Platform.ANDROID,
      structureCode: 'TIMELINE_STACK',
      summary: '左侧竖向时间节点轴 + 可展开堆叠任务卡片，进度与清单一眼看清',
      bestFor: '学习打卡 / 课设排期 / 习惯与日程追踪',
      difficulty: 1,
      recommendedComponentsJson: ['Jetpack Compose', 'LazyColumn Timeline', 'AnimatedVisibility'],
    },
    {
      name: '氛围感毛玻璃总控',
      platform: Platform.ANDROID,
      structureCode: 'GLASS_HERO_HUB',
      summary: '全屏渐变氛围底图 + 半透明毛玻璃指标卡与快捷圆钮，视觉高级不杂乱',
      bestFor: '专注计时 / 智能宿舍 / 音乐与天气控制中心',
      difficulty: 2,
      recommendedComponentsJson: ['Haze Backdrop', 'GlassSurfaceCard', 'CircularDial'],
    },
    {
      name: '双栏对比与滑块评测',
      platform: Platform.ANDROID,
      structureCode: 'COMPARE_MATRIX',
      summary: '顶部对象切换 + 左右双栏参数对照与前后滑块，决策展示极直观',
      bestFor: '方案对比 / 选课租房评测 / 滤镜修图对比',
      difficulty: 2,
      recommendedComponentsJson: ['TwoColumnMatrix', 'BeforeAfterSlider', 'AnimatedContent'],
    },
    {
      name: '主画布 + AI 伴随助手栏',
      platform: Platform.WEB,
      structureCode: 'AI_COPILOT_WORKSPACE',
      summary: '左窄图标导航 + 中央趋势图与 KPI 画布 + 右侧常驻 AI 伴随洞察与一键操作',
      bestFor: 'AI 编程助手 / 数据分析平台 / 智能教学工作台',
      difficulty: 2,
      recommendedComponentsJson: ['React / Vue 3', 'Resizable Split', 'AI Co-Pilot Drawer'],
    },
    {
      name: '杂志式非对称封面流',
      platform: Platform.WEB,
      structureCode: 'EDITORIAL_MAGAZINE',
      summary: '超大主角视觉卡 + 非对称副卡栅格与横向封面流，兼具阅读感与展示力',
      bestFor: '摄影作品集 / 校园媒体 / 模板与灵感社区',
      difficulty: 2,
      recommendedComponentsJson: ['CSS Grid Asymmetric', 'Sticky Header', 'CoverFlow Carousel'],
    },
    {
      name: '命令面板 + 可调分屏',
      platform: Platform.JAVA,
      structureCode: 'COMMAND_DOCK_STUDIO',
      summary: '顶部 Ctrl+K 命令搜索条 + 可拖拽分屏画布 + 底部悬浮快捷工具 Dock',
      bestFor: '本地效率工具 / 桌面 AI 终端 / 开发者插件台',
      difficulty: 3,
      recommendedComponentsJson: ['JavaFX 21', 'CommandPalette Popup', 'Floating Dock'],
    },
  ];
  for (const layout of layoutSeeds) {
    const exists = await prisma.layoutTemplate.findFirst({ where: { structureCode: layout.structureCode } });
    if (!exists) {
      await prisma.layoutTemplate.create({ data: layout });
    }
  }

  // 8 Curated Google-News-style Skill Relay entries (Explicitly excluding Apple Liquid Glass & Motion)
  const skillSeeds: BuiltinPageSkillSeed[] = [
    {
      slug: 'skills-sh-directory',
      name: 'skills.sh — 开源 Agent Skills 热门榜单与发现站',
      platform: Platform.WEB,
      sourceRef: 'skills.sh · Vercel Labs',
      sourceBadge: '聚合导航',
      targetUrl: 'https://skills.sh',
      installCmd: 'npx skills find',
      isFeatured: true,
      summary: 'AI 编程圈最火的 Skill 聚合排行与发现中心，实时收录前端设计、UI 规范与跨端开发 Skill，支持一行 CLI 安装到 Claude Code / Cursor / Codex。',
      triggersJson: ['聚合导航', '热门排行', 'npx skills'],
      rulesJson: [
        '收录全网高星开源 SKILL.md，按安装热度与更新频率实时排序',
        '支持 Claude Code、Cursor、Codex、Gemini CLI 等主流 Agent 一键拉取',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'anthropic-frontend-design',
      name: 'Anthropic 官方 Frontend Design · 告别廉价 AI 模板感',
      platform: Platform.WEB,
      sourceRef: 'github.com/anthropics/skills',
      sourceBadge: '官方精选',
      targetUrl: 'https://github.com/anthropics/skills/tree/main/skills/frontend-design',
      installCmd: 'npx skills add anthropics/skills@frontend-design',
      isFeatured: false,
      summary: 'Anthropic 官方出品的前端审美核心 Skill，专门解决 AI 写网页千篇一律紫蓝渐变与卡片堆砌问题，强化杂志级字号对比与留白节奏。',
      triggersJson: ['Web 前端', '反 AI 廉价感', 'Anthropic'],
      rulesJson: [
        '强调明确视觉锚点与高对比排版，拒绝模板化 3 列图标卡片',
        '支持 React / Vue / HTML + Tailwind 等常见学生课设前端栈',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'ui-ux-pro-max-skill',
      name: 'UI/UX Pro Max · 内置 67 种设计风格与 96 套配色检索库',
      platform: Platform.WEB,
      sourceRef: 'github.com/nextlevelbuilder',
      sourceBadge: '社区高星',
      targetUrl: 'https://github.com/nextlevelbuilder/ui-ux-pro-max-skill',
      installCmd: 'npx skills add nextlevelbuilder/ui-ux-pro-max-skill',
      isFeatured: false,
      summary: 'GitHub 爆火的多风格 UI/UX 设计智能引擎，内置风格、色板、字体配对与图表规范检索脚本，让 Agent 先定设计系统再动笔写页面。',
      triggersJson: ['UI/UX', '设计系统', '多风格检索'],
      rulesJson: [
        '覆盖极简、便当盒看板、毛玻璃、野兽派等数十种主流页面风格',
        '生成界面前先输出完整色彩/字体/交互清单，显著提升课设完成度',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'vercel-web-design-guidelines',
      name: 'Vercel Labs · Web Design Guidelines 100+ 项页面验收规范',
      platform: Platform.WEB,
      sourceRef: 'github.com/vercel-labs/agent-skills',
      sourceBadge: '官方精选',
      targetUrl: 'https://github.com/vercel-labs/agent-skills/tree/main/skills/web-design-guidelines',
      installCmd: 'npx skills add vercel-labs/agent-skills --skill web-design-guidelines',
      isFeatured: false,
      summary: 'Vercel 官方维护的网页交互与可访问性审计 Skill，覆盖键盘导航、表单反馈、空态加载与视觉细节，适合做完页面后让 Agent 逐项体检。',
      triggersJson: ['页面体检', 'Vercel', '交互细节'],
      rulesJson: [
        '内置 100+ 条生产级 Web UI 审计清单，直接指出具体文件行号问题',
        '适合配合 Reviewer 角色做上线/答辩前最后一遍界面走查',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'android-official-skills',
      name: 'Android 官方 Agent Skills · Compose 与架构最佳实践库',
      platform: Platform.ANDROID,
      sourceRef: 'github.com/android/skills',
      sourceBadge: 'Google 官方',
      targetUrl: 'https://github.com/android/skills',
      installCmd: 'android skills add --all',
      isFeatured: false,
      summary: 'Google Android 团队官方开源的 Agent Skills 仓库，专注补齐大模型在 Jetpack Compose、状态管理、构建与 R8 优化上的常见短板。',
      triggersJson: ['Android', 'Compose', 'Google 官方'],
      rulesJson: [
        '遵循 agentskills.io 开放标准，原生兼容 Android CLI 与 Claude Code',
        '修正旧版 Material 2 过时写法，强制推荐现代 Compose 生命周期实践',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'skillsmp-search-hub',
      name: 'SkillsMP · 全网 GitHub Agent Skills 垂直搜索引擎',
      platform: Platform.ANDROID,
      sourceRef: 'skillsmp.com',
      sourceBadge: '聚合导航',
      targetUrl: 'https://skillsmp.com',
      installCmd: 'https://skillsmp.com',
      isFeatured: false,
      summary: '类似「Skill 领域的 Google 搜索」，自动索引全网 GitHub 开源 SKILL.md，按 Android / Compose / React / JavaFX 关键词一秒找到现成方案。',
      triggersJson: ['聚合导航', '全网检索', 'GitHub 同步'],
      rulesJson: [
        '支持按框架、语言与场景关键词快速筛选全网公开 Skill',
        '每个条目直链原 GitHub 仓库与 SKILL.md 源码，方便自行挑选',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'agentskills-open-spec',
      name: 'Agent Skills 开放标准官网 · SKILL.md 写法与生态索引',
      platform: Platform.JAVA,
      sourceRef: 'agentskills.io',
      sourceBadge: '行业标准',
      targetUrl: 'https://agentskills.io',
      installCmd: 'https://agentskills.io',
      isFeatured: false,
      summary: '定义跨工具通用 SKILL.md 目录格式与按需加载机制的开放标准主页，想自己手写 JavaFX / Spring Boot 专属 Skill 时必看参考。',
      triggersJson: ['开放标准', 'SKILL.md', '自定义编写'],
      rulesJson: [
        '详解 YAML frontmatter 触发描述与渐进式上下文加载规范',
        '一套格式同时适配 Claude Code、Codex、Cursor、Gemini CLI',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
    {
      slug: 'anthropic-skills-hub',
      name: 'Anthropic Skills 官方全集仓库 · 文档/前端/工具合集',
      platform: Platform.JAVA,
      sourceRef: 'github.com/anthropics/skills',
      sourceBadge: '官方仓库',
      targetUrl: 'https://github.com/anthropics/skills',
      installCmd: 'npx skills add anthropics/skills',
      isFeatured: false,
      summary: 'Anthropic 维护的官方 Skills 示例总仓库，包含前端页面设计、PPT/PDF 文档制作、MCP 开发与工程工具等高质量参考范例。',
      triggersJson: ['官方仓库', '答辩文档', '全栈参考'],
      rulesJson: [
        '覆盖页面设计、PPT/DOCX 答辩材料生成与开发工具工作流',
        '结构清晰，非常适合学生照着官方范例二改自己的课设 Skill',
      ],
      antiPatternsJson: [],
      skillMarkdown: '',
    },
  ];

  // 2 built-in curated design systems (material-design-3 default & pinned, stringers-ios)
  // plus 8 existing Skill Relay entries; never clear DB or overwrite custom same-slug entries.
  const allSkillSeeds = [
    MATERIAL_DESIGN_3_SKILL,
    STRINGERS_IOS_SKILL,
    ...skillSeeds,
  ];

  await syncBuiltInPageSkills(
    {
      findUnique: (args) => prisma.pageSkill.findUnique(args),
      create: (args) => prisma.pageSkill.create(args),
      update: (args) => prisma.pageSkill.update(args),
    },
    allSkillSeeds,
  );
}

async function main() {
  await seedPalettesAndLayouts();

  const existingUsers = await prisma.user.count();
  if (existingUsers > 0) {
    console.log('Seed updated palettes/layouts; users already initialized.');
    return;
  }

  const passwordHash = await bcrypt.hash('123456', 10);

  const userLin = await prisma.user.create({
    data: {
      account: '2024001@campus.edu',
      passwordHash,
      nickname: '林同学',
      avatarColor: '#F25A1C',
    },
  });

  const userChen = await prisma.user.create({
    data: {
      account: '2024002@campus.edu',
      passwordHash,
      nickname: '陈同学',
      avatarColor: '#1A1512',
    },
  });

  // 6 Curated UI Examples
  const exStudyRoom = await prisma.uiExample.create({
    data: {
      title: '校园自习室热力图 App',
      platform: Platform.ANDROID,
      category: UiCategory.MOBILE_HOME,
      techStack: 'Android · Compose',
      difficulty: 2,
      coverImageUrl: '/uploads/seed/study-room-1.svg',
      aspectRatio: 0.72,
      paletteJson: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
      sourceType: SourceType.CURATED,
      aiBreakdownJson: {
        layoutSkeleton: '顶部吸顶筛选胶囊 + 26dp 暖白卡片流 + 实时楼层热力图槽 + 悬浮玻璃底栏',
        recommendedComponents: ['Jetpack Compose', 'Haze Liquid Glass', 'Canvas 热力网格', 'Navigation Compose'],
        courseAdaptation: '课设可简化实时传感器接入，用后端模拟各教学楼空座率接口，3天即可跑通完整闭环。',
        extractedPalette: ['#F25A1C', '#FDF9F4', '#1A1512', '#F6EFE7'],
      },
      screens: {
        create: [
          { imageUrl: '/uploads/seed/study-room-1.svg', caption: '校园自习室热力图 · 首页', sortOrder: 1 },
          { imageUrl: '/uploads/seed/study-room-2.svg', caption: '楼层座位分布与空位筛选', sortOrder: 2 },
          { imageUrl: '/uploads/seed/study-room-3.svg', caption: '自习预约打卡详情页', sortOrder: 3 },
          { imageUrl: '/uploads/seed/study-room-4.svg', caption: '专注计时与个人统计', sortOrder: 4 },
        ],
      },
    },
  });

  const exEduDashboard = await prisma.uiExample.create({
    data: {
      title: '教务数据大屏看板',
      platform: Platform.WEB,
      category: UiCategory.DASHBOARD,
      techStack: 'Web · Vue3 + ECharts',
      difficulty: 2,
      coverImageUrl: '/uploads/seed/edu-dashboard-1.svg',
      aspectRatio: 1.25,
      paletteJson: ['#1E293B', '#F25A1C', '#F8FAFC', '#E2E8F0'],
      sourceType: SourceType.CURATED,
      aiBreakdownJson: {
        layoutSkeleton: '左侧深墨导航栏 + 顶部 KPI 四宫格 + 中央平滑面积折线图 + 右侧课程预警列表',
        recommendedComponents: ['Vue 3', 'Tailwind CSS', 'ECharts 5', 'Element Plus'],
        courseAdaptation: '非常适合作为 Web 课程设计后台，只需准备 3 张统计表即可展示出极强的商业级专业感。',
        extractedPalette: ['#1E293B', '#F25A1C', '#F8FAFC', '#E2E8F0'],
      },
      screens: {
        create: [
          { imageUrl: '/uploads/seed/edu-dashboard-1.svg', caption: '教务总览与学情折线看板', sortOrder: 1 },
          { imageUrl: '/uploads/seed/edu-dashboard-2.svg', caption: '班级出勤率与预警详情', sortOrder: 2 },
        ],
      },
    },
  });

  const exJavaNotes = await prisma.uiExample.create({
    data: {
      title: 'Java 离线代码笔记桌面端',
      platform: Platform.JAVA,
      category: UiCategory.DESKTOP,
      techStack: 'JavaFX · FlatLaf',
      difficulty: 2,
      coverImageUrl: '/uploads/seed/java-notes-1.svg',
      aspectRatio: 1.15,
      paletteJson: ['#18181B', '#2563EB', '#FAFAFA', '#E4E4E7'],
      sourceType: SourceType.CURATED,
      aiBreakdownJson: {
        layoutSkeleton: '三栏桌面布局：左侧标签树 + 中间代码片段列表 + 右侧等宽字体 Markdown 预览区',
        recommendedComponents: ['JavaFX 21', 'FlatLaf 现代主题', 'RichTextFX', 'SQLite 本地库'],
        courseAdaptation: '比传统图书管理系统更有技术人共鸣，支持一键高亮复制代码片段，老师现场试用体验极佳。',
        extractedPalette: ['#18181B', '#2563EB', '#FAFAFA', '#E4E4E7'],
      },
      screens: {
        create: [
          { imageUrl: '/uploads/seed/java-notes-1.svg', caption: '三栏代码片段管理主界面', sortOrder: 1 },
          { imageUrl: '/uploads/seed/java-notes-2.svg', caption: '深色极客代码编辑模式', sortOrder: 2 },
        ],
      },
    },
  });

  const exCourseLogin = await prisma.uiExample.create({
    data: {
      title: '我的课程 · 极简登录与主页',
      platform: Platform.ANDROID,
      category: UiCategory.LOGIN,
      techStack: 'Android · Material 3',
      difficulty: 1,
      coverImageUrl: '/uploads/seed/course-login-1.svg',
      aspectRatio: 0.68,
      paletteJson: ['#4F46E5', '#EEF2FF', '#111827', '#FFFFFF'],
      sourceType: SourceType.CURATED,
      aiBreakdownJson: {
        layoutSkeleton: '顶部柔光品牌头部 + 大圆角输入卡片 + 一键校园邮箱登录胶囊 + 今日课程卡片流',
        recommendedComponents: ['Compose Material 3', 'OutlinedTextField', 'AnimatedContent'],
        courseAdaptation: '2天急救首选骨架，登录与课表卡片直接套用，把重心放在交互动效上即可拿高分。',
        extractedPalette: ['#4F46E5', '#EEF2FF', '#111827', '#FFFFFF'],
      },
      screens: {
        create: [
          { imageUrl: '/uploads/seed/course-login-1.svg', caption: '极简登录与引导页', sortOrder: 1 },
          { imageUrl: '/uploads/seed/course-login-2.svg', caption: '今日课表卡片主页', sortOrder: 2 },
        ],
      },
    },
  });

  const exApiStudio = await prisma.uiExample.create({
    data: {
      title: '轻量 API 调试与文档台',
      platform: Platform.JAVA,
      category: UiCategory.FULL_KIT,
      techStack: 'Java / Web · 混合工作台',
      difficulty: 3,
      coverImageUrl: '/uploads/seed/api-studio-1.svg',
      aspectRatio: 1.2,
      paletteJson: ['#0F172A', '#10B981', '#F8FAFC', '#E2E8F0'],
      sourceType: SourceType.CURATED,
      aiBreakdownJson: {
        layoutSkeleton: '左侧接口目录树 + 顶部请求方法与 URL 栏 + 下半区左右分栏（请求体 vs 格式化响应）',
        recommendedComponents: ['Spring Boot', 'OkHttp', 'Monaco Editor / WebView', 'Vue3'],
        courseAdaptation: '极硬核的软件工程课程大作业，去掉团队云同步，只做本地环境变量 + 一键生成 Markdown 接口文档。',
        extractedPalette: ['#0F172A', '#10B981', '#F8FAFC', '#E2E8F0'],
      },
      screens: {
        create: [
          { imageUrl: '/uploads/seed/api-studio-1.svg', caption: '接口请求调试主工作台', sortOrder: 1 },
          { imageUrl: '/uploads/seed/api-studio-2.svg', caption: 'Markdown 接口文档自动预览', sortOrder: 2 },
        ],
      },
    },
  });

  const exCampusMarket = await prisma.uiExample.create({
    data: {
      title: '离线 Markdown 知识闪卡',
      platform: Platform.WEB,
      category: UiCategory.FULL_KIT,
      techStack: 'Web · React / Vite',
      difficulty: 1,
      coverImageUrl: '/uploads/seed/campus-market-1.svg',
      aspectRatio: 0.85,
      paletteJson: ['#1A1512', '#F25A1C', '#FDF9F4', '#EFE8DF'],
      sourceType: SourceType.CURATED,
      aiBreakdownJson: {
        layoutSkeleton: '顶部进度胶囊 + 居中大圆角翻转闪卡 + 底部记忆反馈三按钮（生疏/模糊/掌握）',
        recommendedComponents: ['React 19', 'Tailwind CSS', 'IndexedDB', 'SM-2 间隔重复算法'],
        courseAdaptation: '纯前端或搭配轻量 Node 接口都能做，把“记忆曲线算法”作为答辩核心亮点。',
        extractedPalette: ['#1A1512', '#F25A1C', '#FDF9F4', '#EFE8DF'],
      },
      screens: {
        create: [
          { imageUrl: '/uploads/seed/campus-market-1.svg', caption: '知识闪卡翻转复习界面', sortOrder: 1 },
          { imageUrl: '/uploads/seed/campus-market-2.svg', caption: '每日复习热力图统计', sortOrder: 2 },
        ],
      },
    },
  });

  // 4 Curated Project Themes
  const themeStudyRoom = await prisma.projectTheme.create({
    data: {
      title: '智能自习室座位监测',
      subtitle: 'Android + Node.js · 适合 2~3 人组队或单人多 Agent',
      platform: Platform.ANDROID,
      durationTag: DurationTag.COURSE_2W,
      badge: '高辨识度',
      difficulty: 2,
      isAntiCliche: true,
      highlightsJson: ['楼层座位热力图可视化', '液态玻璃实时空座筛选', '预约离座超时释放机制'],
      pitfalls: '不要去接真实学校一卡通闸机接口，用后端定时模拟器生成实时人流波动数据即可。',
      previewImagesJson: [
        '/uploads/seed/study-room-1.svg',
        '/uploads/seed/study-room-2.svg',
        '/uploads/seed/study-room-3.svg',
      ],
    },
  });

  await prisma.projectTheme.create({
    data: {
      title: '轻量 API 调试与文档台',
      subtitle: '告别传统图书管理 · 答辩演示极直观',
      platform: Platform.JAVA,
      durationTag: DurationTag.COURSE_2W,
      badge: 'Java / Web',
      difficulty: 3,
      isAntiCliche: true,
      highlightsJson: ['请求耗时毫秒级监控', '环境变量一键切换', '响应结构自动转 Markdown 文档'],
      pitfalls: '第一版不做复杂鉴权脚本沙箱，聚焦 HTTP 方法、Header、JSON 美化与历史记录即可。',
      previewImagesJson: [
        '/uploads/seed/api-studio-1.svg',
        '/uploads/seed/api-studio-2.svg',
        '/uploads/seed/java-notes-1.svg',
      ],
    },
  });

  await prisma.projectTheme.create({
    data: {
      title: '离线 Markdown 知识闪卡',
      subtitle: '3天急救首选 · SM-2 记忆曲线算法加持',
      platform: Platform.WEB,
      durationTag: DurationTag.SPRINT_3D,
      badge: '3天急救',
      difficulty: 1,
      isAntiCliche: true,
      highlightsJson: ['导入笔记自动按 ## 切分卡片', 'SM-2 遗忘曲线调度', '极简翻转动画与热力图'],
      pitfalls: '别做富文本编辑器，直接解析标准 Markdown 标题与代码块最省时间。',
      previewImagesJson: [
        '/uploads/seed/campus-market-1.svg',
        '/uploads/seed/campus-market-2.svg',
        '/uploads/seed/edu-dashboard-1.svg',
      ],
    },
  });

  await prisma.projectTheme.create({
    data: {
      title: '教务学情多维预警平台',
      subtitle: '毕业设计推荐 · 含可视化大屏与多端联动',
      platform: Platform.WEB,
      durationTag: DurationTag.CAPSTONE,
      badge: '毕设推荐',
      difficulty: 3,
      isAntiCliche: true,
      highlightsJson: ['多维度成绩波动预警模型', '可交互学情图表看板', '移动端考勤与通知协同'],
      pitfalls: '数据样本用脚本批量生成 200 名脱敏学生记录，保证图表曲线真实饱满。',
      previewImagesJson: [
        '/uploads/seed/edu-dashboard-1.svg',
        '/uploads/seed/edu-dashboard-2.svg',
        '/uploads/seed/course-login-2.svg',
      ],
    },
  });

  const defaultLayout = await prisma.layoutTemplate.findUnique({
    where: { structureCode: 'BENTO_GRID' },
  });
  const defaultPageSkill = await prisma.pageSkill.findUnique({
    where: { slug: DEFAULT_PAGE_SKILL_SLUG },
  });

  // Project 1: SOLO_AGENTS demo matching user's 4th screen mockup
  const projectSolo = await prisma.project.create({
    data: {
      name: '自习室课设',
      description: '结合 UI 参考情绪板与多 Agent 协作编排的校园自习室热力图项目',
      platform: Platform.ANDROID,
      durationTag: DurationTag.COURSE_2W,
      collabMode: CollabMode.SOLO_AGENTS,
      inviteCode: 'LG2026',
      ownerId: userLin.id,
      themeId: themeStudyRoom.id,
      layoutTemplateId: defaultLayout?.id ?? null,
      pageSkillId: defaultPageSkill?.id ?? null,
      paletteName: '貂蝉 · 遇见胡旋',
      agentRolesJson: ['Architect', 'Worker-A', 'Worker-B', 'Reviewer', 'Integrator'],
      paletteOverrideJson: ['#C84B24', '#F7F1E5', '#1F6E7A', '#E5B567'],
      members: {
        create: [{ userId: userLin.id, role: MemberRole.OWNER }],
      },
      moodboard: {
        create: [
          { uiExampleId: exStudyRoom.id, addedByUserId: userLin.id, note: '主视觉热力图与卡片流骨架' },
          { uiExampleId: exEduDashboard.id, addedByUserId: userLin.id, note: '参考数据曲线与统计排版' },
          { uiExampleId: exCourseLogin.id, addedByUserId: userLin.id, note: '参考登录页与课表胶囊' },
          { uiExampleId: exJavaNotes.id, addedByUserId: userLin.id, note: '参考规范文档导出排版' },
        ],
      },
    },
  });

  const t1 = await prisma.projectTask.create({
    data: {
      projectId: projectSolo.id,
      title: '搭建 Express + MySQL 接口',
      priority: TaskPriority.MVP,
      isDone: true,
      assigneeType: AssigneeType.AGENT,
      assigneeLabel: 'Backend Agent',
      agentBrief: '作为 Backend Agent，使用 Express + Prisma + MySQL 完成用户鉴权、自习室楼层空座接口与 Swagger/REST 契约，输出规范 JSON 包裹格式。',
      sortOrder: 1,
    },
  });

  const t2 = await prisma.projectTask.create({
    data: {
      projectId: projectSolo.id,
      title: '按情绪板复刻 Compose 画廊',
      priority: TaskPriority.MVP,
      isDone: true,
      assigneeType: AssigneeType.AGENT,
      assigneeLabel: 'UI Agent',
      agentBrief: '作为 UI Agent，严格依据 DESIGN.md（#FDF9F4 暖瓷白底、#F25A1C 炽阳橘高光、Haze 悬浮液态玻璃底栏）用 Jetpack Compose 实现双列瀑布流与详情页。',
      dependsOnTaskId: t1.id,
      sortOrder: 2,
    },
  });

  const t3 = await prisma.projectTask.create({
    data: {
      projectId: projectSolo.id,
      title: '接入视觉拆解 JSON 解析',
      priority: TaskPriority.MVP,
      isDone: false,
      assigneeType: AssigneeType.AGENT,
      assigneeLabel: 'AI Agent',
      agentBrief: '作为 AI Agent，对接 OpenAI 兼容多模态模型解析 UI 截图，强制返回严格 JSON（layoutSkeleton, recommendedComponents, courseAdaptation, extractedPalette），并保留离线兜底。',
      dependsOnTaskId: t1.id,
      sortOrder: 3,
    },
  });

  await prisma.projectTask.create({
    data: {
      projectId: projectSolo.id,
      title: '接口联调与答辩文档生成',
      priority: TaskPriority.BONUS,
      isDone: false,
      assigneeType: AssigneeType.AGENT,
      assigneeLabel: 'QA Agent',
      agentBrief: '作为 QA Agent，验证端到端请求、检查空态与断网降级表现，并基于项目画板数据生成 README.md 与答辩高频 Q&A。',
      dependsOnTaskId: t2.id,
      sortOrder: 4,
    },
  });

  // Project 2: HUMAN_TEAM demo
  const projectTeam = await prisma.project.create({
    data: {
      name: '教务数据看板课设',
      description: '3人小组协作的 Web 现代学情看板项目',
      platform: Platform.WEB,
      durationTag: DurationTag.COURSE_2W,
      collabMode: CollabMode.HUMAN_TEAM,
      inviteCode: 'TEAM88',
      ownerId: userLin.id,
      pageSkillId: defaultPageSkill?.id ?? null,
      agentRolesJson: ['Architect', 'Worker-A', 'Worker-B', 'Reviewer', 'Integrator'],
      paletteOverrideJson: ['#1E293B', '#F25A1C', '#F8FAFC', '#E2E8F0'],
      members: {
        create: [
          { userId: userLin.id, role: MemberRole.OWNER },
          { userId: userChen.id, role: MemberRole.MEMBER },
        ],
      },
      moodboard: {
        create: [
          { uiExampleId: exEduDashboard.id, addedByUserId: userLin.id, note: '核心大屏图表风格参考' },
          { uiExampleId: exApiStudio.id, addedByUserId: userChen.id, note: '侧边栏目录结构参考' },
        ],
      },
      tasks: {
        create: [
          {
            projectId: undefined as never, // replaced below via nested create? Wait: nested create omits projectId
            title: '设计教务统计 MySQL 表结构',
            priority: TaskPriority.MVP,
            isDone: true,
            assigneeType: AssigneeType.HUMAN,
            assigneeUserId: userChen.id,
            assigneeLabel: '陈同学',
            sortOrder: 1,
          },
        ].map(({ projectId: _omit, ...rest }) => rest),
      },
    },
  });

  await prisma.projectTask.create({
    data: {
      projectId: projectTeam.id,
      title: '完成 Vue3 + ECharts 学情折线页',
      priority: TaskPriority.MVP,
      isDone: false,
      assigneeType: AssigneeType.HUMAN,
      assigneeUserId: userLin.id,
      assigneeLabel: '林同学',
      sortOrder: 2,
    },
  });

  console.log('Seed completed successfully!', {
    users: [userLin.account, userChen.account],
    projects: [projectSolo.inviteCode, projectTeam.inviteCode],
  });
}

main()
  .catch((e) => {
    console.error('Seed failed:', e);
    process.exit(1);
  })
  .finally(async () => {
    await prisma.$disconnect();
  });
