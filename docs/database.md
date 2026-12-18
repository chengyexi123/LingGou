# 灵构手机数据库

Android 自带 SQLite，灵构把 Room 2.7.2 打进 APK。应用首次访问工作区时，私有后端进程按需打开应用目录下的 `databases/linggou.db`。单机模式不需要联网，不需要安装 MySQL。

## 数据流

Compose 页面 → Repository → Binder → 手机后端 → LocalWorkspaceStore → Room → SQLite

手机后端在首次载入时按顺序读出各表，重建工作区。后续读操作可以使用内存缓存。更新时，后端比较修改前后的记录，在一个事务中更新变化的行、删除移除的行，提交后才更新缓存。多个请求通过互斥锁按顺序访问同一个工作区。

## 表与关系

| 表 | 用途 | 主键 |
| --- | --- | --- |
| projects | 名称、简介、平台、工期、协作模式、进度及设计选择 | id |
| project_tasks | 任务、优先级、负责人、完成状态、前置任务和排序 | projectId + id |
| project_members | 项目成员、角色和显示信息 | projectId + userId |
| moodboard_items | 参考图、备注和添加人 | projectId + id |
| examples | 画廊案例及其页面资料 | id |
| palettes | 配色方案 | id |
| layouts | 布局模板 | id |
| themes | 课设主题 | id |
| skills | 页面设计技能 | id |
| workspace_meta | 初始化标记和六个下一可用编号 | id，固定为 1 |

    projects.id
       ├── 一对多 ── project_tasks.projectId
       ├── 一对多 ── project_members.projectId
       └── 一对多 ── moodboard_items.projectId

这三个子表都设置了项目外键和索引。项目删除时，SQLite 会级联删除它的任务、成员和参考图记录。每个列表的 position 列保留原有显示顺序。画廊、配色、布局、主题、技能每项单独一行，复杂详情作为 JSON 列保存。项目的配色、布局等嵌套内容也保留 JSON 列。

规划书草稿和立项时的选题记录沿用 SharedPreferences，按项目编号区分。灵感篮和设置沿用 DataStore。上传的图片保存在手机应用的私有文件夹，表里保存引用。升级不会把这些内容搬进其他项目。卸载应用或清空应用数据可能导致本机内容丢失，重要规划书请先导出。

## 从旧版升级

1. 保留旧应用，使用同一签名的新版 APK 覆盖安装。第一次进入工作区时，后端先检查 workspace_meta。
2. 没有初始化记录时，优先读取 `files/linggou_local_db_v1.json`。主文件缺失或格式错误时尝试同名的 `.bak` 备份。只有两份文件都不存在时，才使用初始示例数据。
3. 导入和回读校验在同一事务中执行。校验会比较整个工作区，包括项目编号、列表顺序、各子表和编号计数器。导入失败会回滚，保留旧文件。如果使用了备份，可能缺少最后一次修改。
4. 成功后直接使用 SQLite。旧 JSON 不再跟着修改，不能把它当成新数据的实时备份。设置中的恢复示例数据会重置当前工作区。

## 1.1.0 升级实测

测试使用断网的 Android 模拟器和旧版应用创建的样例，不涉及真机数据。

| 场景 | 检查结果 |
| --- | --- |
| 从 1.0.0 覆盖安装 | 项目、成员、任务、参考图和素材列表等完整工作区回读结果与原 JSON 一致 |
| 规划书草稿 | [升级前](demo/lg-sqlite-draft-before.png)与[升级后](demo/lg-sqlite-draft-after.png)均可见手写的 RoomMigration2026 |
| 无历史数据 | 直接建立数据库，可以创建项目和任务，强停后仍可读取 |
| 主文件与备份均为空文件 | 返回错误，未用示例覆盖旧文件 |
| 主文件损坏，提供有效备份 | 重新导入成功，原文件仍在 |
| 迁移后继续创建项目、编辑任务 | 强停后可读回新数据，旧 JSON 和备份的 SHA-256 校验值未改变 |
| 数据库检查 | 10 张表的记录数、项目与任务关联数、外键检查和 SQLite 完整性检查均通过 |

[迁移检查](../android/app/src/androidTest/java/com/linggou/app/WorkspaceSmoke.kt)由 PhoneSmokeTest 运行。传入参数 `workspace=migration` 时，会比对旧版 JSON 和读回的工作区，适合刚升级且还没写入新数据的测试设备。传入 `workspace=inspect` 时，只检查数据库，不要求新旧数据相等。

## 工程参考

- [Room 实体、外键和数据访问接口](../android/app/src/main/java/com/linggou/app/core/local/WorkspaceDatabase.kt)
- [迁移、校验和事务](../android/app/src/main/java/com/linggou/app/core/local/LocalWorkspaceStore.kt)
- [Room 导出的第 1 版表结构](../android/app/schemas/com.linggou.app.core.local.WorkspaceDatabase/1.json)
- [Android 官方 Room 指南](https://developer.android.com/training/data-storage/room)
