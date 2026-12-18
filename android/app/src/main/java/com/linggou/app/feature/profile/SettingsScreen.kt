package com.linggou.app.feature.profile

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.LiquidGlassCircleButton
import com.linggou.app.core.designsystem.LiquidGlassSegmentedBar
import com.linggou.app.core.designsystem.LiquidGlassSurface
import com.linggou.app.core.designsystem.PorcelainCard
import com.linggou.app.core.local.SessionState
import com.linggou.app.core.network.LingGouRepository
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    repo: LingGouRepository,
    session: SessionState,
    hazeState: HazeState,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var serverUrlInput by remember(session.baseUrl) { mutableStateOf(session.baseUrl) }
    var showResetDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidGlassCircleButton(
                hazeState = hazeState,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "设置",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = LingGouColors.EspressoInk,
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. AI API Settings Entry
            item {
                PorcelainCard(
                    cornerRadius = 26.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAiSettings),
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
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (session.isAiConfigured) LingGouColors.JadeSignal else LingGouColors.EspressoInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI 大模型 API",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = LingGouColors.EspressoInk,
                            )
                            Text(
                                text = if (session.isAiConfigured) {
                                    "${session.aiProvider} · ${session.aiModel}"
                                } else {
                                    "DeepSeek / OpenAI / 自定义中转"
                                },
                                fontSize = 12.sp,
                                color = LingGouColors.WarmTaupe,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (session.isAiConfigured) LingGouColors.JadeWash else LingGouColors.AlmondTile)
                                    .border(
                                        0.7.dp,
                                        if (session.isAiConfigured) LingGouColors.JadeSignal.copy(alpha = 0.45f) else LingGouColors.HairlineInk,
                                        CircleShape,
                                    )
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (session.isAiConfigured) "已启用" else "未配置",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (session.isAiConfigured) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = LingGouColors.WarmTaupe,
                            )
                        }
                    }
                }
            }

            // 2. Engine Mode Switcher (Online Backend vs Standalone Offline)
            item {
                PorcelainCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (session.offlineMode) Icons.Rounded.PhoneAndroid else Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = LingGouColors.JadeSignal,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "运行模式",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = LingGouColors.EspressoInk,
                                )
                            }
                            Text(
                                text = if (session.offlineMode) "本机运行" else "Node.js + MySQL",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = LingGouColors.JadeSignal,
                            )
                        }

                        LiquidGlassSegmentedBar(
                            hazeState = hazeState,
                            options = listOf("联网协作", "本机模式"),
                            selectedIndex = if (session.offlineMode) 1 else 0,
                            onSelect = { idx ->
                                val nextOffline = idx == 1
                                if (nextOffline != session.offlineMode) {
                                    scope.launch {
                                        repo.sessionStore.setOfflineMode(nextOffline)
                                        onShowMessage(
                                            if (nextOffline) "已切换为本机模式"
                                            else "已切换为联网协作模式",
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            height = 42.dp,
                        )

                        if (!session.offlineMode) {
                            OutlinedTextField(
                                value = serverUrlInput,
                                onValueChange = { serverUrlInput = it },
                                label = { Text("后端地址") },
                                placeholder = { Text("http://10.0.2.2:3000/") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = {
                                    scope.launch {
                                        repo.sessionStore.updateBaseUrl(serverUrlInput)
                                        onShowMessage("已保存后端地址")
                                    }
                                }) {
                                    Text(
                                        text = "保存地址",
                                        color = LingGouColors.EspressoInk,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(LingGouColors.AlmondTile)
                                    .clickable { showResetDialog = true }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        tint = LingGouColors.WarmTaupe,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "恢复本地示例数据",
                                        fontSize = 13.sp,
                                        color = LingGouColors.EspressoInk,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = LingGouColors.WarmTaupe,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("恢复本地示例数据？", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "将重置本地项目与任务清单，不影响已保存的 AI API Key。",
                    fontSize = 13.sp,
                    color = LingGouColors.WarmTaupe,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repo.resetLocalWorkspace()
                        showResetDialog = false
                        onShowMessage("已恢复本地示例数据")
                    }
                }) {
                    Text("确认", color = LingGouColors.JadeSignal, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("取消", color = LingGouColors.WarmTaupe)
                }
            },
        )
    }
}
