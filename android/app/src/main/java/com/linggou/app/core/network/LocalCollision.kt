package com.linggou.app.core.network

/** A deterministic set of design exercises for demos without a model connection. */
internal fun localCollision(req: AiRemixRequest): AiRemixResponseDto {
    val reverse = req.keywords.startsWith("反向：")
    val parts = req.keywords.removePrefix("反向：").split(" × ").map { it.trim() }.filter { it.isNotBlank() }
    val topic = parts.firstOrNull() ?: "校园生活"
    val label = topic.take(9).dropLastWhile(Char::isHighSurrogate)
    val material = parts.drop(1).joinToString("、").ifBlank { "手绘贴纸" }
    val constraint = if (req.durationTag == "SPRINT_3D") "三天版只做一条操作路径，用示例数据展示结果。"
        else "先用本地数据验证流程，暂不接入外部平台。"

    fun proposal(name: String, scene: String, vararg steps: String) = AiThemeProposalDto(
        title = "$label · $name", subtitle = scene, platform = req.platform,
        durationTag = req.durationTag, highlights = steps.toList(), pitfalls = constraint,
    )

    val ideas = if (reverse && req.alternate) listOf(
        proposal("延时胶囊", "如果完成「$topic」后不能马上查看成果？用$material 设计未来才能拆开的回信。",
            "写下此刻的判断", "选择解锁日期", "到期对比两次想法"),
        proposal("失误博物馆", "只收录「$topic」中不顺利的经历，借用$material 设计展签，让别人找到避坑方法。",
            "记录一次失误", "补充修正办法", "生成避坑卡片"),
        proposal("留白日历", "围绕「$topic」奖励休息而非连续打卡。把留白日变成$material 主题的插画。",
            "自定休息节奏", "标记留白日", "回顾每周感受"),
    ) else if (req.alternate) listOf(
        proposal("灵感剧场", "把「$topic」变成情境卡，抽到卡片后用$material 讲一个 30 秒的小故事。",
            "抽取情境", "写一句开场白", "整理故事集"),
        proposal("时光标本", "收集「$topic」中稍纵即逝的细节，用$material 把记录拼成一条时间轴。",
            "拍照留档", "标记瞬间", "对照不同日期"),
        proposal("交换手册", "把自己在「$topic」中学会的小技巧做成$material 风格的小册子，和同桌交换阅读。",
            "写下三个步骤", "排版成卡片", "导出分享"),
    ) else if (reverse) listOf(
        proposal("不用打卡", "去掉每天填表的步骤。学生每次完成「$topic」相关的小事，只需点一下，就能逐渐拼出以$material 为灵感的画面。",
            "选择图案", "轻触点亮一格", "回看成长过程"),
        proposal("少做清单", "把多做变成少做。围绕「$topic」记录今天省去的一个麻烦，用$material 设计一张减负卡。",
            "挑选一件麻烦事", "记录替代方法", "统计节省的时间"),
        proposal("新手教练", "交换求助者和指导者的角色。让初学者用$material 给「$topic」出一道题，熟练者复盘容易忽略的步骤。",
            "新手出题", "轮流作答", "整理易错步骤"),
    ) else listOf(
        proposal("成长岛", "把「$topic」拆成每天能完成的小挑战。每次完成后解锁一块以$material 为主题的岛屿拼图。",
            "设置每日挑战", "完成后解锁拼图", "回放岛屿变化"),
        proposal("接力卡", "同学围绕「$topic」轮流补充一个点子，用$material 设计卡片，传递手机完成接力。",
            "抽取起始问题", "轮流补充卡片", "拼成小组提案"),
        proposal("发现地图", "学生在校园里记录「$topic」出现的时间和地点，把$material 转成地图标记，找出集中区域。",
            "点选校园位置", "记录事件与时间", "筛选时段查看分布"),
    )
    return AiRemixResponseDto(mode = "fallback", proposals = ideas)
}
