package com.linggou.app.feature.project

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.linggou.app.core.designsystem.ApricotPrimaryButton
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.StringersMotion
import com.linggou.app.core.designsystem.rememberReducedMotion
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.ProjectDetailDto
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PackDialogBg = Color(0xFF15161A)
private val PackCardBg = Color(0xFF1E2027)
private val PackInsetBg = Color(0xFF121318)
private val PackDialogBorder = Color(0xFF2D303A)
private val PackDivider = Color(0xFF282B34)
private val PackBusyPillBg = Color(0xFF2B2E38)
private val PackErrorBg = Color(0xFF341B1E)
private val PackErrorBorder = Color(0xFF6B3238)
private val PackErrorText = Color(0xFFFFB4AB)
private val PackSuccessBg = Color(0xFF172E25)
private val PackSuccessBorder = Color(0xFF2E634D)
private val PackSuccessText = Color(0xFF8BE2B6)
private val PackWarnBg = Color(0xFF312618)
private val PackWarnText = Color(0xFFF4C983)

private data class AgentPackSnapshot(
    val projectId: Int,
    val projectName: String,
    val filename: String,
    val files: Map<String, String>,
)

private sealed interface PackLoadState {
    data object Loading : PackLoadState

    data class Ready(
        val projectId: Int,
        val projectName: String,
        val filename: String,
        val files: Map<String, String>,
        val review: AgentPackReviewReport,
        val remoteReviewRequest: PlanAssistRequest,
    ) : PackLoadState

    data class Error(
        val title: String,
        val reason: String,
    ) : PackLoadState
}

private sealed interface RemoteReviewState {
    data object Idle : RemoteReviewState
    data object Loading : RemoteReviewState
    data class Succeeded(val advice: String) : RemoteReviewState
    data class Failed(val message: String) : RemoteReviewState
}

private sealed interface ExportStatus {
    data object Idle : ExportStatus
    data object Picking : ExportStatus
    data object Writing : ExportStatus
    data class Succeeded(val filename: String, val fileCount: Int) : ExportStatus
    data class Failed(val message: String) : ExportStatus
}

@Composable
internal fun AgentPackExportDialog(
    project: ProjectDetailDto,
    session: SessionState,
    repo: LingGouRepository? = null,
    onDismiss: () -> Unit,
    onOpenPlanBook: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val latestProjectId by rememberUpdatedState(project.id)
    val latestOnShowMessage by rememberUpdatedState(onShowMessage)

    var reloadNonce by remember(project.id) { mutableIntStateOf(0) }
    val latestReloadNonce by rememberUpdatedState(reloadNonce)
    var loadState by remember(project.id) { mutableStateOf<PackLoadState>(PackLoadState.Loading) }
    var exportStatus by remember(project.id) { mutableStateOf<ExportStatus>(ExportStatus.Idle) }
    var pendingSnapshot by remember { mutableStateOf<AgentPackSnapshot?>(null) }
    var writeJob by remember { mutableStateOf<Job?>(null) }
    var promptCopied by remember(project.id) { mutableStateOf(false) }

    var reviewExpanded by remember(project.id) { mutableStateOf(false) }
    var remoteConsent by remember(project.id, reloadNonce) { mutableStateOf(false) }
    var remoteReviewState by remember(project.id, reloadNonce) {
        mutableStateOf<RemoteReviewState>(RemoteReviewState.Idle)
    }
    var reviewJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            reviewJob?.cancel()
            reviewJob = null
        }
    }

    LaunchedEffect(project.id) {
        writeJob?.cancel()
        writeJob = null
        pendingSnapshot = null
        exportStatus = ExportStatus.Idle
    }

    LaunchedEffect(project.id, reloadNonce) {
        reviewJob?.cancel()
        reviewJob = null
        remoteConsent = false
        remoteReviewState = RemoteReviewState.Idle
    }

    LaunchedEffect(project, session, reloadNonce) {
        loadState = PackLoadState.Loading
        loadState = prepareAgentPack(appContext, session, project)
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        val snapshot = pendingSnapshot
        pendingSnapshot = null

        if (snapshot == null) {
            if (exportStatus is ExportStatus.Picking) {
                exportStatus = ExportStatus.Idle
            }
            return@rememberLauncherForActivityResult
        }

        if (uri == null) {
            exportStatus = ExportStatus.Idle
            latestOnShowMessage("已取消导出")
            return@rememberLauncherForActivityResult
        }

        if (snapshot.projectId != latestProjectId) {
            val message = "当前项目已切换，已取消写入以避免导出错乱"
            exportStatus = ExportStatus.Failed(message)
            latestOnShowMessage(message)
            return@rememberLauncherForActivityResult
        }

        exportStatus = ExportStatus.Writing
        val job = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ensureActive()
                    val outputStream = appContext.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("无法打开目标文件进行写入")
                    outputStream.use { stream ->
                        ensureActive()
                        writeAgentPack(stream, snapshot.files)
                    }
                }
                if (snapshot.projectId == latestProjectId) {
                    exportStatus = ExportStatus.Succeeded(
                        filename = snapshot.filename,
                        fileCount = snapshot.files.size,
                    )
                    latestOnShowMessage("已导出 ${snapshot.filename}，请解压到新项目目录")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                if (snapshot.projectId == latestProjectId) {
                    val message = "没有目标位置写入权限，请重新选择保存目录"
                    exportStatus = ExportStatus.Failed(message)
                    latestOnShowMessage(message)
                }
            } catch (e: IOException) {
                if (snapshot.projectId == latestProjectId) {
                    val detail = e.message?.takeIf { it.isNotBlank() } ?: "请检查存储空间后重试"
                    val message = "写入 ZIP 失败：$detail"
                    exportStatus = ExportStatus.Failed(message)
                    latestOnShowMessage(message)
                }
            } catch (e: Exception) {
                if (snapshot.projectId == latestProjectId) {
                    val detail = e.message?.takeIf { it.isNotBlank() } ?: "未知错误"
                    val message = "导出失败：$detail"
                    exportStatus = ExportStatus.Failed(message)
                    latestOnShowMessage(message)
                }
            } finally {
                if (writeJob === coroutineContext[Job]) {
                    writeJob = null
                }
                if (exportStatus is ExportStatus.Writing) {
                    exportStatus = ExportStatus.Idle
                }
            }
        }
        writeJob = job
    }

    fun startExport(ready: PackLoadState.Ready) {
        if (exportStatus is ExportStatus.Picking || exportStatus is ExportStatus.Writing) return
        if (pendingSnapshot != null || writeJob?.isActive == true) return
        if (ready.projectId != latestProjectId) {
            exportStatus = ExportStatus.Failed("当前项目已切换，请重新打开导出")
            return
        }

        val snapshot = AgentPackSnapshot(
            projectId = ready.projectId,
            projectName = ready.projectName,
            filename = ready.filename,
            files = ready.files.toMap(),
        )
        pendingSnapshot = snapshot
        exportStatus = ExportStatus.Picking
        try {
            createDocumentLauncher.launch(snapshot.filename)
        } catch (e: ActivityNotFoundException) {
            pendingSnapshot = null
            val message = "未找到系统文件保存应用，无法导出 ZIP"
            exportStatus = ExportStatus.Failed(message)
            latestOnShowMessage(message)
        } catch (e: Exception) {
            pendingSnapshot = null
            val detail = e.message?.takeIf { it.isNotBlank() } ?: "请稍后重试"
            val message = "无法打开文件保存器：$detail"
            exportStatus = ExportStatus.Failed(message)
            latestOnShowMessage(message)
        }
    }

    fun startRemoteReview(ready: PackLoadState.Ready) {
        if (!session.isAiConfigured || repo == null || !remoteConsent) return
        if (reviewJob?.isActive == true || remoteReviewState is RemoteReviewState.Loading) return
        if (ready.projectId != latestProjectId) return

        val targetProjectId = ready.projectId
        val targetNonce = latestReloadNonce
        val request = ready.remoteReviewRequest.copy(allowAi = true)
        remoteReviewState = RemoteReviewState.Loading

        val job = scope.launch {
            try {
                val result = repo.assistPlan(request)
                ensureActive()
                if (targetProjectId != latestProjectId || targetNonce != latestReloadNonce) return@launch
                val data = result.getOrNull()
                val advice = data?.text?.trim().orEmpty()
                remoteReviewState = if (result.isSuccess && data?.live == true && advice.isNotEmpty()) {
                    RemoteReviewState.Succeeded(advice)
                } else {
                    RemoteReviewState.Failed("联网复核暂不可用，已保留本地检查结果")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (targetProjectId == latestProjectId && targetNonce == latestReloadNonce) {
                    remoteReviewState = RemoteReviewState.Failed("联网复核暂不可用，已保留本地检查结果")
                }
            } finally {
                if (reviewJob === coroutineContext[Job]) {
                    reviewJob = null
                }
                if (
                    targetProjectId == latestProjectId &&
                    targetNonce == latestReloadNonce &&
                    remoteReviewState is RemoteReviewState.Loading
                ) {
                    remoteReviewState = RemoteReviewState.Idle
                }
            }
        }
        reviewJob = job
    }

    val isBusy = exportStatus is ExportStatus.Picking || exportStatus is ExportStatus.Writing

    Dialog(
        onDismissRequest = {
            if (!isBusy) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isBusy,
            dismissOnClickOutside = !isBusy,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(26.dp),
            color = PackDialogBg,
            border = BorderStroke(1.dp, PackDialogBorder),
            tonalElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI 开发包",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = LingGouColors.EspressoInk,
                        )
                        Spacer(Modifier.height(2.dp))
                        val subtitle = when (val state = loadState) {
                            PackLoadState.Loading -> "${project.name} · 正在读取规划书"
                            is PackLoadState.Ready -> "${state.projectName} · 共 ${state.files.size} 个文件"
                            is PackLoadState.Error -> "${project.name} · 暂不可导出"
                        }
                        Text(
                            text = subtitle,
                            fontSize = 13.sp,
                            color = LingGouColors.WarmTaupe,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isBusy, role = Role.Button) { onDismiss() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = if (isBusy) {
                                LingGouColors.WarmTaupe.copy(alpha = 0.4f)
                            } else {
                                LingGouColors.WarmTaupe
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                when (val state = loadState) {
                    PackLoadState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = LingGouColors.SunsetApricot,
                                    modifier = Modifier.size(30.dp),
                                    strokeWidth = 3.dp,
                                )
                                Text(
                                    text = "正在生成开发包预览…",
                                    fontSize = 13.sp,
                                    color = LingGouColors.WarmTaupe,
                                )
                            }
                        }

                        PackSecondaryButton(
                            text = "关闭",
                            enabled = true,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onDismiss,
                        )
                    }

                    is PackLoadState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PackStatusBanner(
                                title = state.title,
                                message = state.reason,
                                isError = true,
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PackSecondaryButton(
                                text = "重试",
                                enabled = true,
                                modifier = Modifier.weight(1f),
                                onClick = { reloadNonce += 1 },
                            )
                            ApricotPrimaryButton(
                                text = "去规划书",
                                leadingIcon = Icons.Rounded.Edit,
                                modifier = Modifier.weight(1.45f),
                                onClick = onOpenPlanBook,
                            )
                        }
                    }

                    is PackLoadState.Ready -> {
                        val kickoffPrompt = remember(state.files) {
                            buildKickoffPrompt(state.files)
                        }
                        val fileEntries = remember(state.files) {
                            state.files.keys.toList()
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            DeliveryReviewSection(
                                report = state.review,
                                expanded = reviewExpanded,
                                onToggleExpand = { reviewExpanded = !reviewExpanded },
                                canOpenPlanBook = !isBusy,
                                onOpenPlanBook = onOpenPlanBook,
                                showRemoteReview = session.isAiConfigured && repo != null,
                                remoteConsent = remoteConsent,
                                onRemoteConsentChange = { remoteConsent = it },
                                remoteState = remoteReviewState,
                                onRunRemoteReview = { startRemoteReview(state) },
                            )

                            when (val status = exportStatus) {
                                is ExportStatus.Succeeded -> {
                                    PackStatusBanner(
                                        title = "已导出 ${status.filename}",
                                        message = "共 ${status.fileCount} 个文件，请解压到新的空项目目录后交给 AI 开发。",
                                        isError = false,
                                    )
                                }

                                is ExportStatus.Failed -> {
                                    PackStatusBanner(
                                        title = "导出未完成",
                                        message = status.message,
                                        isError = true,
                                    )
                                }

                                ExportStatus.Idle, ExportStatus.Picking, ExportStatus.Writing -> Unit
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(PackCardBg)
                                    .border(1.dp, PackDialogBorder, RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "打包文件",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LingGouColors.EspressoInk,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(LingGouColors.ApricotWash)
                                            .padding(horizontal = 10.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = "${fileEntries.size} 项",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LingGouColors.SunsetApricot,
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                fileEntries.forEachIndexed { index, path ->
                                    if (index > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp)
                                                .height(1.dp)
                                                .background(PackDivider),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = path,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            fontFamily = FontFamily.Monospace,
                                            color = LingGouColors.EspressoInk,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = describePackFile(path),
                                            fontSize = 12.sp,
                                            color = LingGouColors.WarmTaupe,
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(PackCardBg)
                                    .border(1.dp, PackDialogBorder, RoundedCornerShape(18.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "交给 Agent 的开工提示",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LingGouColors.EspressoInk,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(PackInsetBg)
                                        .padding(12.dp),
                                ) {
                                    Text(
                                        text = kickoffPrompt,
                                        fontSize = 13.sp,
                                        lineHeight = 20.sp,
                                        color = LingGouColors.EspressoInk,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .background(LingGouColors.AlmondTile)
                                        .border(
                                            width = 1.dp,
                                            color = LingGouColors.WarmTaupe.copy(alpha = 0.25f),
                                            shape = CircleShape,
                                        )
                                        .clickable(role = Role.Button) {
                                            clipboard.setText(AnnotatedString(kickoffPrompt))
                                            promptCopied = true
                                            latestOnShowMessage("已复制开工提示")
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (promptCopied) {
                                            Icons.Rounded.Check
                                        } else {
                                            Icons.Rounded.ContentCopy
                                        },
                                        contentDescription = null,
                                        tint = LingGouColors.EspressoInk,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (promptCopied) "已复制开工提示" else "复制开工提示",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = LingGouColors.EspressoInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Text(
                                text = "文件名：${state.filename}。保存后请解压到新的空项目目录，再用 AI 编程工具打开目录开始开发。",
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = LingGouColors.WarmTaupe,
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PackSecondaryButton(
                                text = "关闭",
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                onClick = onDismiss,
                            )

                            if (isBusy) {
                                PackBusyPrimaryButton(
                                    text = if (exportStatus is ExportStatus.Picking) {
                                        "选择位置…"
                                    } else {
                                        "写入中…"
                                    },
                                    modifier = Modifier.weight(1.45f),
                                )
                            } else {
                                ApricotPrimaryButton(
                                    text = if (exportStatus is ExportStatus.Succeeded) {
                                        "再次导出"
                                    } else {
                                        "导出 ZIP"
                                    },
                                    leadingIcon = Icons.Rounded.AutoAwesome,
                                    modifier = Modifier.weight(1.45f),
                                    onClick = { startExport(state) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeliveryReviewSection(
    report: AgentPackReviewReport,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    canOpenPlanBook: Boolean,
    onOpenPlanBook: () -> Unit,
    showRemoteReview: Boolean,
    remoteConsent: Boolean,
    onRemoteConsentChange: (Boolean) -> Unit,
    remoteState: RemoteReviewState,
    onRunRemoteReview: () -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val hasGaps = report.gapCount > 0
    val badgeBg = if (hasGaps) PackWarnBg else LingGouColors.JadeWash
    val badgeTextColor = if (hasGaps) PackWarnText else LingGouColors.JadeSignal
    val badgeText = if (hasGaps) "${report.gapCount} 项待关注" else "无明显缺口"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(PackCardBg)
            .border(1.dp, PackDialogBorder, RoundedCornerShape(18.dp))
            .animateContentSize(
                animationSpec = if (reducedMotion) snap() else StringersMotion.ContentSizeSpring,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .stringersTactilePress(pressedScale = 0.985f, onClick = onToggleExpand)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "交付检查",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LingGouColors.EspressoInk,
                )
                Text(
                    text = "${report.featureCount} 项功能 · 视觉：${report.visualStyleLabel}",
                    fontSize = 12.sp,
                    color = LingGouColors.WarmTaupe,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = badgeTextColor,
                        maxLines = 1,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起交付检查" else "展开交付检查",
                    tint = LingGouColors.WarmTaupe,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp)
                    .height(1.dp)
                    .background(PackDivider),
            )

            if (report.findings.isEmpty()) {
                Text(
                    text = "已核对核心文件、功能编号及已知约束，暂未发现明显缺口；交付前请核对下方文件与开工提示。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = LingGouColors.WarmTaupe,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.findings.forEachIndexed { index, finding ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(PackDivider.copy(alpha = 0.7f)),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = finding.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (finding.category == PackReviewCategory.PLAN_GAP) {
                                    LingGouColors.EspressoInk
                                } else {
                                    PackWarnText
                                },
                            )
                            Text(
                                text = finding.detail,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = LingGouColors.WarmTaupe,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = canOpenPlanBook, role = Role.Button, onClick = onOpenPlanBook)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = if (canOpenPlanBook) LingGouColors.EspressoInk else LingGouColors.MutedTaupe,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "去规划书调整",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (canOpenPlanBook) LingGouColors.EspressoInk else LingGouColors.MutedTaupe,
                    )
                }
                Text(
                    text = "可随时直接导出",
                    fontSize = 12.sp,
                    color = LingGouColors.MutedTaupe,
                )
            }

            if (showRemoteReview) {
                val isLoading = remoteState is RemoteReviewState.Loading
                val canTrigger = remoteConsent && !isLoading

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(1.dp)
                        .background(PackDivider),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isLoading, role = Role.Checkbox) {
                            onRemoteConsentChange(!remoteConsent)
                        }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Checkbox(
                        checked = remoteConsent,
                        onCheckedChange = null,
                        enabled = !isLoading,
                        colors = CheckboxDefaults.colors(
                            checkedColor = LingGouColors.EspressoInk,
                            uncheckedColor = LingGouColors.WarmTaupe,
                            checkmarkColor = LingGouColors.OnPrimaryInk,
                        ),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "联网复核（仅本次生效）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = LingGouColors.EspressoInk,
                        )
                        Text(
                            text = "同意后仅发送项目名、平台、工期、首版功能及相关流程/技术/验收/风格摘要，不发送密钥、路径、成员、邀请码、参考链接或文档正文。",
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = LingGouColors.WarmTaupe,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canTrigger) LingGouColors.AlmondTile else PackBusyPillBg.copy(alpha = 0.55f),
                        )
                        .border(
                            width = 1.dp,
                            color = LingGouColors.WarmTaupe.copy(alpha = if (canTrigger) 0.28f else 0.12f),
                            shape = CircleShape,
                        )
                        .clickable(enabled = canTrigger, role = Role.Button, onClick = onRunRemoteReview)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = LingGouColors.EspressoInk,
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = when (remoteState) {
                            RemoteReviewState.Loading -> "联网复核中…"
                            is RemoteReviewState.Succeeded, is RemoteReviewState.Failed -> "重新联网复核"
                            RemoteReviewState.Idle -> "开始联网复核"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (canTrigger || isLoading) {
                            LingGouColors.EspressoInk
                        } else {
                            LingGouColors.WarmTaupe.copy(alpha = 0.6f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when (remoteState) {
                    is RemoteReviewState.Succeeded -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "联网复核建议（仅供参考，未改动草稿）",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = LingGouColors.JadeSignal,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = remoteState.advice,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = LingGouColors.EspressoInk,
                        )
                    }

                    is RemoteReviewState.Failed -> {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = remoteState.message,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = PackErrorText,
                        )
                    }

                    RemoteReviewState.Idle, RemoteReviewState.Loading -> Unit
                }
            }
        }
    }
}

@Composable
private fun PackStatusBanner(
    title: String,
    message: String,
    isError: Boolean,
) {
    val bgColor = if (isError) PackErrorBg else PackSuccessBg
    val borderColor = if (isError) PackErrorBorder else PackSuccessBorder
    val accentColor = if (isError) PackErrorText else PackSuccessText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = if (isError) Icons.Rounded.Warning else Icons.Rounded.Check,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
            Text(
                text = message,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = LingGouColors.EspressoInk,
            )
        }
    }
}

@Composable
private fun PackSecondaryButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(
                if (enabled) LingGouColors.AlmondTile else PackBusyPillBg.copy(alpha = 0.6f),
            )
            .border(
                width = 1.dp,
                color = LingGouColors.WarmTaupe.copy(alpha = if (enabled) 0.28f else 0.14f),
                shape = CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) {
                LingGouColors.EspressoInk
            } else {
                LingGouColors.WarmTaupe.copy(alpha = 0.6f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PackBusyPrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .background(PackBusyPillBg)
            .border(1.dp, PackDialogBorder, CircleShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            color = LingGouColors.EspressoInk,
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = LingGouColors.EspressoInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private suspend fun prepareAgentPack(
    appContext: Context,
    session: SessionState,
    project: ProjectDetailDto,
): PackLoadState = withContext(Dispatchers.IO) {
    ensureActive()
    val origin = PlanStore.loadOrigin(appContext, session, project.id).getOrElse { error ->
        val detail = error.message?.takeIf { it.isNotBlank() } ?: "数据解析异常"
        return@withContext PackLoadState.Error(
            title = "读取规划来源失败",
            reason = "本地规划来源草稿读取失败：$detail",
        )
    }

    ensureActive()
    val notes = PlanStore.loadNotes(appContext, session, project.id).getOrElse { error ->
        val detail = error.message?.takeIf { it.isNotBlank() } ?: "数据解析异常"
        return@withContext PackLoadState.Error(
            title = "读取规划书草稿失败",
            reason = "本地项目规划书草稿读取失败：$detail",
        )
    }

    ensureActive()
    try {
        val files = buildAgentPack(project, origin, notes)
        ensureActive()
        if (files.isEmpty()) {
            PackLoadState.Error(
                title = "暂无可导出文档",
                reason = "请先在项目规划书填写首版功能并保存草稿",
            )
        } else {
            val snapshotFiles = files.toMap()
            val review = reviewAgentPack(project, origin, notes, snapshotFiles)
            val remoteRequest = buildPackReviewRequest(
                project = project,
                origin = origin,
                notes = notes,
                report = review,
                allowAi = false,
            )
            PackLoadState.Ready(
                projectId = project.id,
                projectName = project.name,
                filename = agentPackFilename(project.name),
                files = snapshotFiles,
                review = review,
                remoteReviewRequest = remoteRequest,
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IllegalArgumentException) {
        PackLoadState.Error(
            title = "请先完善项目规划书",
            reason = e.message?.takeIf { it.isNotBlank() }
                ?: "请先在项目规划书填写首版功能并保存草稿",
        )
    } catch (e: Exception) {
        val detail = e.message?.takeIf { it.isNotBlank() } ?: "打包过程发生未知异常"
        PackLoadState.Error(
            title = "生成开发包失败",
            reason = detail,
        )
    }
}

internal fun buildKickoffPrompt(files: Map<String, String>): String {
    val entryDoc = files.keys.firstOrNull { it.equals("AGENTS.md", ignoreCase = true) }
        ?: files.keys.firstOrNull()
        ?: "AGENTS.md"
    val hasDynamicSpecs = files.containsKey(PATH_DESIGN_DRAFT_JSON)
    val hasVisualSpecs = files.containsKey(PATH_DESIGN_UI_REVIEW)
    val visualSuffix = when {
        hasDynamicSpecs -> {
            val pageFiles = files.keys
                .filter { it.startsWith("design/page-") && it.endsWith(".svg") }
                .sorted()
            val pageSuffix = if (pageFiles.isEmpty()) "" else "、${pageFiles.joinToString("、")}"
            " 界面实现严格依据 design/tokens.json、design/PAGES.md、design/draft.json、design/preview.svg$pageSuffix 中的动态设计稿，并按 design/UI_REVIEW.md 先截图验证、返修再复测。"
        }

        hasVisualSpecs ->
            " 界面实现严格依据 design/tokens.json、design/PAGES.md 与 design/preview.svg，并按 design/UI_REVIEW.md 先截图验证、返修再复测。"

        else -> ""
    }
    return "阅读当前目录的 $entryDoc 和配套文档，按 TASKS.md 的依赖顺序直接开发。$visualSuffix 完成后构建、逐项测试并修复问题，按 ACCEPTANCE.md 报告产物位置、测试结果和未验证项。"
        .replace("。 ", "。")
}

internal fun describePackFile(path: String): String {
    val normalized = path.replace('\\', '/').lowercase()
    val fileName = normalized.substringAfterLast('/')
    return when {
        normalized == "design/tokens.json" -> "视觉设计令牌 JSON（色板、字号、间距与圆角）"
        normalized == "design/pages.md" -> "逐页面布局、真实功能映射与空错态规范"
        normalized == "design/ui_review.md" -> "先截图验证、返修与复测的界面验收清单"
        normalized == "design/preview.svg" -> "离线静态视觉参考图（与本地静态设计稿一致）"
        normalized == "design/draft.json" -> "结构化动态界面设计稿 JSON（仅页面、布局、块与功能映射）"
        normalized.startsWith("design/page-") && normalized.endsWith(".svg") ->
            "离线静态视觉参考图（动态设计稿内页，与本地静态设计稿一致）"
        normalized == "database.md" -> "数据模型与持久化设计"
        normalized == "api.md" -> "接口定义与数据交互规范"
        normalized == "acceptance.md" -> "验收标准与测试交付清单"
        normalized == "references/readme.md" -> "参考资料目录说明"
        normalized.startsWith("skills/") -> "专项技能与开发规范"
        fileName == "agents.md" -> "Agent 协作总规范与开工入口"
        fileName == "claude.md" -> "Claude 编程助手入口说明"
        fileName == "readme.md" -> "项目概览与目录说明"
        fileName == "design.md" || fileName.contains("design") || fileName.contains("ui") ->
            "配色、布局与界面视觉规范"
        fileName == "plan.md" || fileName == "prd.md" || fileName.contains("plan") || fileName.contains("spec") ->
            "首版功能范围与项目规划书"
        fileName == "tasks.md" || fileName.contains("task") || fileName.contains("todo") ->
            "任务拆解与开发清单"
        fileName.contains("arch") -> "技术栈与架构约束"
        fileName.contains("prompt") || normalized.startsWith("agents/") || normalized.startsWith("roles/") ->
            "Agent 角色分工与提示词"
        normalized.startsWith("docs/") -> "项目补充规划文档"
        else -> "Markdown 协作文档"
    }
}
