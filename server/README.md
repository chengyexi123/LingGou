# 灵构联网服务

本目录是可选的联网协作后端，使用 Node.js、Express、TypeScript、Prisma 和 MySQL。只在手机上使用本机模式时可以跳过整个目录。

## 本地开发

1. 准备 Node.js、npm 和独立的 MySQL 开发库。项目打包检查使用 Node.js 24。请先创建空数据库 `linggou`，推荐使用 `utf8mb4`。
2. 在 `server/` 下复制 [.env.example](.env.example) 为 `.env`，替换数据库连接中的占位符，设置独立随机的 `JWT_SECRET`。不要使用源代码里的开发回退值。模型配置可留空。
3. 核对 `DATABASE_URL` 指向专用开发库。下面的表结构同步和示例初始化会写入数据库。

```sh
npm ci
npm run generate
npx prisma db push
npm run seed
npm run dev
```

默认健康检查地址为 `http://127.0.0.1:3000/api/v1/health`。Android 模拟器访问开发机时使用 `http://10.0.2.2:3000/`。在灵构的「我的 → 设置 → 运行模式」选择联网协作，再核对服务地址。

## 构建和测试

在 `npm ci` 和 `npm run generate` 完成后，执行 `npm run build` 和 `npm test`。数据库模型见 [schema.prisma](prisma/schema.prisma)，示例数据见 [seed.ts](prisma/seed.ts)。

## 使用边界

- 这是课设开发环境。服务默认监听全部网卡，种子数据包含公开演示账号，示例登录信息也能从客户端查看。请在受控开发网络中使用。
- 当前锁文件使用 Multer 1.x，安装时 npm 会提示弃用。公开部署前需要升级并验证上传兼容性，移除演示账户和开发密钥回退，检查跨域、鉴权、上传目录和 HTTPS 配置。
- `uploads/palettes` 与 `uploads/seed` 是项目预置资源。用户上传内容、本机数据库和真实配置都不应提交。
