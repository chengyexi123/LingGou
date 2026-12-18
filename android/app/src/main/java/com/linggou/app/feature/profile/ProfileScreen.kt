package com.linggou.app.feature.profile

import androidx.activity.compose.BackHandler
import com.linggou.app.feature.gallery.SkillSelectionSection
import com.linggou.app.feature.gallery.ImportSkillDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassCircleButton
import com.linggou.app.core.designsystem.LiquidGlassSurface
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PageSkillDto
import com.linggou.app.core.network.PatchProjectRequest
import com.linggou.app.core.network.UserDto
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onShowMessage: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var resourcesOpen by remember { mutableStateOf(false) }
    if (resourcesOpen) {
        BackHandler { resourcesOpen = false }
        DeveloperResources(repo, session, onShowMessage) { resourcesOpen = false }
        return
    }
    var isRegisterMode by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var me by remember { mutableStateOf<UserDto?>(null) }
    var showNicknameDialog by remember { mutableStateOf(false) }

    LaunchedEffect(session.isLoggedIn, session.offlineMode, session.baseUrl, session.nickname) {
        if (session.isLoggedIn) {
            repo.fetchMe().onSuccess { me = it }.onFailure { me = null }
        } else {
            me = null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = LingGouColors.EspressoInk,
                )
                LiquidGlassCircleButton(
                    hazeState = hazeState,
                    icon = Icons.Rounded.Settings,
                    contentDescription = "设置",
                    onClick = onOpenSettings,
                )
            }
        }

        if (!session.isLoggedIn) {
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isRegisterMode) "注册学生账号" else "登录工作台",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            TextButton(onClick = {
                                account = "2024001@campus.edu"
                                password = "123456"
                                isRegisterMode = false
                            }) {
                                Text("填入演示账号", color = LingGouColors.EspressoInk, fontSize = 12.sp)
                            }
                        }

                        OutlinedTextField(
                            value = account,
                            onValueChange = { account = it },
                            label = { Text("学号或校园邮箱") },
                            placeholder = { Text("2024001@campus.edu") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        if (isRegisterMode) {
                            OutlinedTextField(
                                value = nickname,
                                onValueChange = { nickname = it },
                                label = { Text("昵称") },
                                placeholder = { Text("如：张同学") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                        }

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        )

                        Spacer(Modifier.height(4.dp))

                        ApricotPrimaryButton(
                            text = if (submitting) "提交中..." else if (isRegisterMode) "注册并进入" else "登录",
                            enabled = !submitting,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    submitting = true
                                    val result = if (isRegisterMode) {
                                        repo.register(account.trim(), password, nickname.trim())
                                    } else {
                                        repo.login(account.trim(), password)
                                    }
                                    result.onSuccess {
                                        onShowMessage("欢迎回来，${it.user.nickname}")
                                    }.onFailure {
                                        onShowMessage(it.message ?: "操作失败")
                                    }
                                    submitting = false
                                }
                            },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            TextButton(onClick = { isRegisterMode = !isRegisterMode }) {
                                Text(
                                    text = if (isRegisterMode) "已有账号？去登录" else "没有账号？注册账号",
                                    color = LingGouColors.WarmTaupe,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassSurface(
                            hazeState = hazeState,
                            shape = CircleShape,
                            modifier = Modifier.size(54.dp),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = LingGouColors.EspressoInk,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = me?.nickname ?: session.nickname,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.EspressoInk,
                            )
                            Text(
                                text = if (session.offlineMode) "本机模式" else session.account.ifBlank { "已登录" },
                                fontSize = 12.sp,
                                color = LingGouColors.WarmTaupe,
                            )
                        }
                        if (session.offlineMode) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LingGouColors.AlmondTile)
                                    .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                                    .clickable { showNicknameDialog = true }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "改名",
                                        tint = LingGouColors.EspressoInk,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("改名", color = LingGouColors.EspressoInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(LingGouColors.AlmondTile)
                                    .border(0.8.dp, LingGouColors.HairlineInk, CircleShape)
                                    .clickable {
                                        scope.launch {
                                            repo.sessionStore.clearAuth()
                                            onShowMessage("已退出登录")
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            ) {
                                Text("退出", color = LingGouColors.EspressoInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(
                            label = "参与作品",
                            value = "${me?.projectCount ?: 0}",
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "上传参考图",
                            value = "${me?.uploadedCount ?: 0}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        item {
            PorcelainCard(
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth().clickable { resourcesOpen = true },
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "设计 Skill 与开发资源",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )
                        Text(
                            text = "内置 Material Design 3 · Stringers 液态玻璃与资源库",
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "进入设计 Skill 与开发资源",
                        tint = LingGouColors.WarmTaupe,
                    )
                }
            }
        }

        item {
            PorcelainCard(
                cornerRadius = 26.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSettings),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassSurface(
                        hazeState = hazeState,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = LingGouColors.EspressoInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "设置",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )
                        Text(
                            text = "AI 接口 · 运行模式 · 后端地址",
                            fontSize = 12.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "进入设置",
                        tint = LingGouColors.WarmTaupe,
                    )
                }
            }
        }
    }

    if (showNicknameDialog) {
        var input by remember(session.nickname) { mutableStateOf(session.nickname) }
        AlertDialog(
            onDismissRequest = { showNicknameDialog = false },
            title = { Text("修改昵称", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.sessionStore.updateNickname(input)
                        showNicknameDialog = false
                        onShowMessage("已更新昵称")
                    }
                }) {
                    Text("保存", color = LingGouColors.EspressoInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNicknameDialog = false }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LingGouColors.AlmondTile)
            .padding(14.dp),
    ) {
        Text(text = label, fontSize = 12.sp, color = LingGouColors.WarmTaupe)
        Spacer(Modifier.height(4.dp))
        Text(text = value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = LingGouColors.EspressoInk)
    }
}


@Composable
private fun DeveloperResources(
    repo: LingGouRepository,
    session: SessionState,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(0) }
    var importing by remember { mutableStateOf(false) }
    var activeProjectId by remember { mutableStateOf<Int?>(null) }
    var activeProjectName by remember { mutableStateOf<String?>(null) }
    var activeProjectSkillId by remember { mutableStateOf<Int?>(null) }
    var applyingSkillId by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(session.isLoggedIn, session.offlineMode, session.activeProjectId, session.baseUrl, session.userId) {
        activeProjectId = null
        activeProjectName = null
        activeProjectSkillId = null
        if (!session.isLoggedIn) return@LaunchedEffect
        val list = repo.fetchProjects().getOrNull().orEmpty()
        val targetId = list.firstOrNull { it.id == session.activeProjectId }?.id
            ?: list.firstOrNull()?.id
            ?: return@LaunchedEffect
        repo.fetchProjectDetail(targetId).onSuccess { detail ->
            activeProjectId = detail.id
            activeProjectName = detail.name
            activeProjectSkillId = detail.pageSkill?.id
        }
    }

    fun applySkillToActiveProject(skill: PageSkillDto) {
        if (!session.isLoggedIn) {
            onShowMessage("请先登录后再应用到当前作品")
            return
        }
        if (applyingSkillId != null) return
        scope.launch {
            applyingSkillId = skill.id
            try {
                val targetId = activeProjectId
                    ?: repo.fetchProjects().getOrNull()?.firstOrNull { it.id == session.activeProjectId }?.id
                    ?: repo.fetchProjects().getOrNull()?.firstOrNull()?.id
                if (targetId == null) {
                    onShowMessage("当前还没有作品，请先新建作品")
                    return@launch
                }
                repo.patchProject(targetId, PatchProjectRequest(pageSkillId = skill.id))
                    .onSuccess { updated ->
                        activeProjectId = updated.id
                        activeProjectName = updated.name
                        activeProjectSkillId = updated.pageSkill?.id
                        val projectLabel = updated.name.ifBlank { activeProjectName.orEmpty().ifBlank { "当前作品" } }
                        onShowMessage("已将「${skill.name}」应用到「$projectLabel」")
                    }
                    .onFailure { err ->
                        onShowMessage(err.message ?: "应用设计 Skill 失败")
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onShowMessage(e.message ?: "应用设计 Skill 失败")
            } finally {
                applyingSkillId = null
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("返回", color = LingGouColors.EspressoInk)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索设计 Skill 或资源") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { refresh++ },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("搜索", color = LingGouColors.EspressoInk)
            }
        }
        activeProjectName?.takeIf { it.isNotBlank() }?.let { projName ->
            Text(
                text = "当前作品：$projName（点击卡片可查看规则或直接应用）",
                fontSize = 12.sp,
                color = LingGouColors.WarmTaupe,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
        }
        SkillSelectionSection(
            repo = repo,
            session = session,
            searchQuery = query,
            refreshNonce = refresh,
            onOpenImportDialog = {
                if (session.isLoggedIn) importing = true
                else {
                    onShowMessage("请先登录后收录链接")
                    onBack()
                }
            },
            onRequireLogin = onBack,
            onShowMessage = onShowMessage,
            activeProjectSkillId = activeProjectSkillId,
            applyingSkillId = applyingSkillId,
            onApplyToCurrentProject = if (session.isLoggedIn) ::applySkillToActiveProject else null,
        )
    }
    if (importing) {
        ImportSkillDialog(
            repo = repo,
            onDismiss = { importing = false },
            onSuccess = { importing = false; refresh++ },
            onShowMessage = onShowMessage,
        )
    }
}
