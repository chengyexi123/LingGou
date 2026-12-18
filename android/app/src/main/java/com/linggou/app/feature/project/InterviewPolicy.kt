package com.linggou.app.feature.project

import com.linggou.app.core.network.ProjectDetailDto

internal data class InterviewGap(val field: String, val question: String)

private data class TechDep(val regex: Regex, val questionHint: String)

private val ITEM_SPLIT_RE = Regex("""[\n\r;；]+""")
private val CLAUSE_SPLIT_RE = Regex("""[,，;；、。\n\r]+""")
private val PLACEHOLDER_TEXT_RE = Regex(
    """^(无|暂无|待定|未知|未定|随便|随意|都行|都可以|默认|正常|不知道|还没想好|暂定|略|无所谓|tbd|todo|none|n/a|na|anything|whatever|something|stuff|things?)$""",
    RegexOption.IGNORE_CASE,
)
private val ALWAYS_VAGUE_RE = Regex(
    """等等|之类|什么的|(?<![高相平中初优同])等[。！!？?]?$|优化体验|提升体验|改善体验|\b(etc\.?|and more|and so on|tbd|todo|(improve|optimize)\s+(the\s+)?(user\s+)?(experience|ux))\b""",
    RegexOption.IGNORE_CASE,
)
private val CONCRETE_ACTION_RE = Regex(
    """点击|点按|按下|长按|滑动|输入|填写|发布|录入|登记|借阅|选择|切换|显示|展示|保存|提交|创建|新建|添加|新增|编辑|修改|删除|移除|搜索|筛选|过滤|排序|导出|导入|上传|下载|同步|分享|发送|支付|下单|退款|登录|注册|审核|审批|点赞|收藏|评论|打卡|提醒|计算|生成|扫描|扫码|播放|暂停|复制|拖拽|跳转|打开|关闭|记录|查看|浏览|回顾|统计|汇总|分析|查询|预览|计时|\b(tap|click|press|swipe|input|enter|type|select|toggle|switch|show|display|save|store|submit|create|add|edit|update|delete|remove|search|filter|sort|export|import|upload|download|sync|share|send|pay|checkout|refund|login|sign\s?in|sign\s?up|register|approve|reject|like|comment|scan|play|pause|copy|drag|open|close|notify|calculate|generate|record|track|view|list|browse|review|summary|summarize|stats|statistics|analyze|query|preview)\b""",
    RegexOption.IGNORE_CASE,
)
private val TRIGGER_ACTION_RE = Regex(
    """点击|点按|按下|长按|轻触|滑动|拖动|拖拽|输入|填写|选择|勾选|双击|切换|\b(tap|click|press|swipe|drag|slide|input|enter|type|select|check|toggle|switch)\b""",
    RegexOption.IGNORE_CASE,
)
private val FEEDBACK_OUTCOME_RE = Regex(
    """显示|展示|切换|弹出|提示|更新|变更|改变|变成|变为|高亮|展开|收起|隐藏|关闭|打开|跳转|播放|暂停|复制|清空|重置|刷新|生成|计算|输出|\b(show|display|toggle|to\s+switch|change|update|open|close|hide|expand|collapse|highlight|notify|play|pause|copy|clear|reset|refresh|redirect|generate|calculate|output)\b""",
    RegexOption.IGNORE_CASE,
)
private val FLOW_HINT_RE = Regex(
    """先.+[再后]|然后|接着|最后|步骤|流程|顺序|依次|第一步|跳转至|进入.+后|完成后|流转|->|→|\b(first\b.+\bthen|step\s*1|workflow|after\b.+\bthen|redirect\w*\s+to|followed\s+by)\b""",
    RegexOption.IGNORE_CASE,
)
private val PLACEHOLDER_ACCEPTANCE_RE = Regex(
    """^((确保|保证|基本|整体|能够|可以|可|all\s+|ensure\s+|make\s+sure\s+)*(功能正常|正常运行|运行正常|能跑|能跑起来|运行起来|正常使用|可用|没问题|无明显?bug|无报错|不崩溃|不闪退|核心主流程可完整演示|主流程可完整演示|主流程跑通|流程跑通|完整演示|可演示|体验良好|界面美观|达到预期|满足需求|符合需求|按需实现|正常|待定|暂无|无|works(\s+(fine|well|properly|as expected))?|it works|runs|can run|runnable|no (bugs|errors|crashes?)|core flow works|main flow works|ready for demo|demoable|looks good|meets requirements|tbd|todo|none|n/a))$""",
    RegexOption.IGNORE_CASE,
)
private val TECH_DEPS = listOf(
    TechDep(Regex("""支付|付款|收款|下单|结算|退款|充值|订阅|计费|\b(payment|pay|checkout|stripe|paypal|billing|refund|subscription)\b|(?<![a-z])iap(?![a-z])""", RegexOption.IGNORE_CASE), "如果付款失败或用户中途取消支付，订单状态要怎么处理？"),
    TechDep(Regex("""多人|协同|协作|同步|实时|共享|多端|离线同步|群组|\b(sync\w*|realtime|real-time|collaborat\w*|multi-?user|group members?|team members?|shared|offline-first)\b""", RegexOption.IGNORE_CASE), "如果两位同学同时改了一条记录，要保留哪一版？"),
    TechDep(Regex("""权限|鉴权|角色|审批|审核|多租户|访问控制|管理员|\b(permission|role|access control|authoriz\w*|multi-tenant|admin)\b|(?<![a-z])(rbac|acl)(?![a-z])""", RegexOption.IGNORE_CASE), "普通用户和管理员分别能看到或操作哪些内容？"),
    TechDep(Regex("""并发|抢购|秒杀|库存扣减|高并发|竞争|\b(concurren\w*|race condition|flash sale|high traffic|simultaneous)\b""", RegexOption.IGNORE_CASE), "如果多位同学在同一秒点击提交，最后一份名额或库存怎么判定归谁？"),
    TechDep(Regex("""大模型|第三方|外部接口|接口|语音识别|(?<![a-z])(ai|llm|gpt|openai|claude|api|ocr|rag)(?![a-z])|\b(webhook|third-party)\b""", RegexOption.IGNORE_CASE), "如果外部接口超时或返回失败，界面要给用户什么提示或备选方案？"),
    TechDep(Regex("""登录|登入|注册|账号|认证|单点登录|验证码|\b(log\s?in|sign\s?in|sign\s?up|auth|authenticat\w*|oauth2?|account)\b|(?<![a-z])(sso|jwt)(?![a-z])""", RegexOption.IGNORE_CASE), "未登录的用户打开这个页面时，是先看演示数据还是必须先登录？"),
)
private val TECH_RULE_RE = Regex(
    """乐观锁|悲观锁|分布式锁|幂等|重试|降级|限流|熔断|验签|回调|冲突.*策略|最后写入|长连接|轮询|超时|兜底|本地模拟|\b(crdt|lww|last[- ]write[- ]wins|websocket|polling|idempoten\w*|retry|backoff|fallback|timeout|rate[- ]limit|signature|jwt|oauth2?|rbac|mock|local[- ]only|firebase|supabase|redis|postgres|sqlite)\b""",
    RegexOption.IGNORE_CASE,
)
private val NEGATED_CONSTRAINT_RE = Regex(
    """(?:(?:暂|先|首版)?(?:无需|不需要|不用|不必|不做|不支持|不涉及|不包含|不含|不接入|不启用|不要|没有|禁止|禁用|去掉|取消)|不(?=(?:登录|登入|注册|联网|同步|协作|支付|鉴权))|无(?=(?:登录|登入|注册|账号|认证|鉴权|网络|联网|后端|服务器|云端|同步|协作|权限|支付))|非(?=(?:实时|联网|在线|多人))|\b(?:without|no|don't\s+(?:need|require|support|use|include|have|do|implement)|do\s+not\s+(?:need|require|support|use|include|have|do|implement)|doesn't\s+(?:need|require|support|use|include|have)|does\s+not\s+(?:need|require|support|use|include|have)|not\s+(?:need|require|requiring|support|supporting|using|involving|including)|never\s+(?:need|require|sync|login))\b)[^,，;；。！？!?\n\r（）()【】\[\]]*?(?=(?:[,，;；。！？!?\n\r（）()【】\[\]]|但|但是|不过|却|即可|就能|就可以|直接|时|后|情况下|支持|允许|需要|实现|提供|\b(?:but|however|while|when|if|then)\b|$))|免(?:登录|登入|注册|账号|认证|鉴权|密码)(?:[与和及/、](?:登录|登入|注册|账号|认证|鉴权|密码))*""",
    RegexOption.IGNORE_CASE,
)

internal fun stripNegatedConstraints(text: String): String =
    NEGATED_CONSTRAINT_RE.replace(text, " ")

internal fun nextInterviewGap(
    project: ProjectDetailDto,
    origin: PlanOrigin?,
    notes: PlanNotes,
    skipped: Set<String> = emptySet(),
): InterviewGap? {
    val ctx = resolveAgentPackPlanContext(project, origin, notes)
    val noteFeatures = splitItems(notes.features)
    val notesClarified = noteFeatures.isNotEmpty() && noteFeatures.none(::isVagueFeature)
    val ctxFeatures = ctx.features.map(String::trim).filter(String::isNotEmpty)
    val rawFeatures = ctxFeatures.ifEmpty { noteFeatures }

    if ("features" !in skipped) {
        val vague = if (notesClarified) null else rawFeatures.firstOrNull(::isVagueFeature)
        if (ctxFeatures.isEmpty() || rawFeatures.isEmpty() || vague != null) {
            val q = vague?.let { "「$it」具体要支持哪些操作，触发后会看到什么结果？" }
                ?: "最核心要完成的具体用户操作和预期结果是什么？"
            return InterviewGap("features", q)
        }
    }

    val features = if (notesClarified) rawFeatures.filterNot(::isVagueFeature).ifEmpty { noteFeatures } else rawFeatures
    val combined = listOf(ctx.briefSummary, notes.background, notes.features, notes.flow, notes.tech)
        .filter(String::isNotBlank).joinToString("\n")

    if (features.size >= 2 && !features.all(::hasActionAndFeedback)) {
        if ("flow" !in skipped && !isMeaningful(notes.flow) && !FLOW_HINT_RE.containsMatchIn(combined)) {
            return InterviewGap("flow", "从「${features[0]}」到「${features[1]}」一般按什么顺序操作，没内容或操作没成功时怎么提示？")
        }
        if ("acceptance" !in skipped && !hasConcreteAcceptance(ctx, notes)) {
            val target = features.take(2).joinToString("、")
            return InterviewGap("acceptance", "「$target」做到什么效果才算做好了（比如刷新后记录还在、点完能立刻看到变化）？")
        }
    }

    if ("tech" !in skipped && !isMeaningful(notes.tech) && !TECH_RULE_RE.containsMatchIn(combined)) {
        val scope = stripNegatedConstraints((features + ctx.briefSummary + notes.background).joinToString("\n"))
        val dep = TECH_DEPS.firstOrNull { it.regex.containsMatchIn(scope) }
        if (dep != null) {
            val target = features.firstOrNull { dep.regex.containsMatchIn(stripNegatedConstraints(it)) }
                ?: features.firstOrNull()
                ?: "当前功能"
            return InterviewGap("tech", "「$target」${dep.questionHint}")
        }
    }
    return null
}

private fun isVagueFeature(text: String): Boolean {
    val t = text.trim()
    return t.length < 2 || PLACEHOLDER_TEXT_RE.matches(t) || ALWAYS_VAGUE_RE.containsMatchIn(t) ||
        !CONCRETE_ACTION_RE.containsMatchIn(t)
}

private fun hasActionAndFeedback(text: String): Boolean {
    val t = text.trim()
    val trigger = TRIGGER_ACTION_RE.find(t) ?: return false
    val feedback = FEEDBACK_OUTCOME_RE.find(t, startIndex = trigger.range.last + 1) ?: return false
    val between = t.substring(trigger.range.last + 1, feedback.range.first).trim()
    val after = t.substring(feedback.range.last + 1).trim()
    return between.isNotEmpty() || after.isNotEmpty()
}

private fun hasConcreteAcceptance(ctx: AgentPackPlanContext, notes: PlanNotes): Boolean =
    (ctx.briefAcceptances + ctx.proposalAcceptances + splitItems(notes.acceptance)).any { item ->
        item.split(CLAUSE_SPLIT_RE).map(String::trim).filter(String::isNotEmpty)
            .any { it.length >= 3 && !PLACEHOLDER_ACCEPTANCE_RE.matches(it) }
    }

private fun isMeaningful(text: String): Boolean =
    text.trim().let { it.isNotEmpty() && !PLACEHOLDER_TEXT_RE.matches(it) }

private fun splitItems(text: String): List<String> =
    text.split(ITEM_SPLIT_RE).map(String::trim).filter(String::isNotEmpty)
