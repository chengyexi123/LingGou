package com.linggou.app.feature.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linggou.app.core.designsystem.LingGouColors
import com.linggou.app.core.designsystem.stringersTactilePress
import com.linggou.app.core.network.AiThemeProposalDto

private const val PAD = 20f
private const val GAP_X = 28f
private const val GAP_Y = 10f
private const val ENTRY_SEP = "\u001E"
private const val FIELD_SEP = "\u001F"
private const val MAX_CUSTOM_TEXT_LENGTH = 32
private const val MAX_CUSTOM_NODES = 20

private enum class NodeKind { ROOT, PROPOSAL, HIGHLIGHT, COMPARE, PITFALL, CUSTOM }

private data class CustomEntry(val id: String, val parentId: String, val text: String)

private data class MapNode(
    val id: String,
    val parentId: String?,
    val label: String,
    val detail: String,
    val tag: String,
    val kind: NodeKind,
    val proposalIndex: Int?,
    val children: List<MapNode> = emptyList(),
)

private data class PlacedNode(
    val node: MapNode,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val collapsed: Boolean,
)

@Composable
internal fun IdeaMap(
    result: CollisionResultContext,
    onPlan: (Int) -> Unit,
    onCollect: (String) -> Unit,
    onExpandIdea: (String) -> Unit,
) {
    val mapKey = remember(result) { "${result.generatedKeywords}|${result.proposals.joinToString("|") { it.title }}" }
    var selectedId by rememberSaveable(mapKey) { mutableStateOf("root") }
    var collapsedRaw by rememberSaveable(mapKey) { mutableStateOf("") }
    var customRaw by rememberSaveable(mapKey) { mutableStateOf("") }
    var addingChild by rememberSaveable(mapKey) { mutableStateOf(false) }
    var draftText by rememberSaveable(mapKey) { mutableStateOf("") }
    var scale by rememberSaveable(mapKey) { mutableFloatStateOf(1f) }
    var offsetX by rememberSaveable(mapKey) { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable(mapKey) { mutableFloatStateOf(0f) }
    var hasAutoFit by rememberSaveable(mapKey) { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var pendingFitCheck by remember(mapKey) { mutableStateOf(false) }
    var pendingFocusNodeId by remember(mapKey) { mutableStateOf<String?>(null) }

    val collapsedIds = remember(collapsedRaw) { collapsedRaw.split(ENTRY_SEP).filter { it.isNotBlank() }.toSet() }
    val customEntries = remember(customRaw) { decodeCustomEntries(customRaw) }
    val canAddCustom = customEntries.size < MAX_CUSTOM_NODES
    val root = remember(result, customEntries) { buildIdeaTree(result, customEntries) }
    val allNodes = remember(root) { flattenTree(root) }
    val selectedNode = allNodes[selectedId] ?: root
    val layout = remember(root, collapsedIds) { layoutTree(root, collapsedIds) }
    val placedMap = remember(layout) { layout.first.associateBy { it.node.id } }
    val density = LocalDensity.current.density

    fun setCollapsed(ids: Set<String>) { collapsedRaw = ids.joinToString(ENTRY_SEP) }
    fun toggleCollapse(id: String) {
        setCollapsed(if (id in collapsedIds) collapsedIds - id else collapsedIds + id)
        pendingFitCheck = true
    }

    fun isGraphOffScreen(): Boolean {
        if (viewport.width <= 0 || viewport.height <= 0 || layout.first.isEmpty()) return false
        val vw = viewport.width.toFloat()
        val vh = viewport.height.toFloat()
        val minX = layout.first.minOf { it.x }
        val minY = layout.first.minOf { it.y }
        val maxX = layout.first.maxOf { it.x + it.w }
        val maxY = layout.first.maxOf { it.y + it.h }
        val left = offsetX + minX * density * scale
        val top = offsetY + minY * density * scale
        val right = offsetX + maxX * density * scale
        val bottom = offsetY + maxY * density * scale
        val visibleW = (minOf(right, vw) - maxOf(left, 0f)).coerceAtLeast(0f)
        val visibleH = (minOf(bottom, vh) - maxOf(top, 0f)).coerceAtLeast(0f)
        val graphW = (right - left).coerceAtLeast(1f)
        val graphH = (bottom - top).coerceAtLeast(1f)
        return visibleW < minOf(graphW * 0.25f, vw * 0.25f) || visibleH < minOf(graphH * 0.25f, vh * 0.25f)
    }

    fun ensureNodeVisible(target: PlacedNode) {
        if (viewport.width <= 0 || viewport.height <= 0) return
        val vw = viewport.width.toFloat()
        val vh = viewport.height.toFloat()
        val margin = 24f * density
        val nodeLeft = offsetX + target.x * density * scale
        val nodeRight = offsetX + (target.x + target.w) * density * scale
        val nodeTop = offsetY + target.y * density * scale
        val nodeBottom = offsetY + (target.y + target.h) * density * scale
        val nodeW = nodeRight - nodeLeft
        val nodeH = nodeBottom - nodeTop
        offsetX = when {
            nodeW > vw - margin * 2 -> vw / 2f - (target.x + target.w / 2f) * density * scale
            nodeLeft < margin -> offsetX + (margin - nodeLeft)
            nodeRight > vw - margin -> offsetX - (nodeRight - (vw - margin))
            else -> offsetX
        }
        offsetY = when {
            nodeH > vh - margin * 2 -> vh / 2f - (target.y + target.h / 2f) * density * scale
            nodeTop < margin -> offsetY + (margin - nodeTop)
            nodeBottom > vh - margin -> offsetY - (nodeBottom - (vh - margin))
            else -> offsetY
        }
    }

    fun fitViewport() {
        if (viewport.width <= 0 || viewport.height <= 0) return
        val vw = viewport.width.toFloat()
        val vh = viewport.height.toFloat()
        val worldWPx = layout.second.first * density
        val worldHPx = layout.second.second * density
        val fullScale = minOf(vw / worldWPx, vh / worldHPx)
        if (fullScale >= 0.62f) {
            scale = fullScale.coerceIn(0.62f, 1.05f)
            offsetX = (vw - worldWPx * scale) / 2f
            offsetY = (vh - worldHPx * scale) / 2f
        } else {
            val trunk = layout.first.filter { it.node.kind == NodeKind.ROOT || it.node.kind == NodeKind.PROPOSAL }
            val topPx = (trunk.minOfOrNull { it.y } ?: PAD) * density
            val botPx = (trunk.maxOfOrNull { it.y + it.h } ?: (PAD + 72f)) * density
            val rightPx = (trunk.maxOfOrNull { it.x + it.w } ?: (PAD + 144f)) * density
            scale = minOf(vw / (rightPx + PAD * density), vh / (botPx - topPx + PAD * 2 * density)).coerceIn(0.55f, 1f)
            offsetX = 12f * density
            offsetY = vh / 2f - ((topPx + botPx) / 2f) * scale
        }
    }

    fun zoomBy(factor: Float) {
        val next = (scale * factor).coerceIn(0.45f, 2.2f)
        val ratio = next / scale
        val cx = viewport.width / 2f
        val cy = viewport.height / 2f
        offsetX = cx - (cx - offsetX) * ratio
        offsetY = cy - (cy - offsetY) * ratio
        scale = next
    }

    LaunchedEffect(viewport, mapKey) {
        if (!hasAutoFit && viewport.width > 0 && viewport.height > 0) {
            fitViewport()
            hasAutoFit = true
        }
    }

    LaunchedEffect(pendingFitCheck, layout, viewport) {
        if (!pendingFitCheck || viewport.width <= 0 || viewport.height <= 0) return@LaunchedEffect
        pendingFitCheck = false
        if (isGraphOffScreen()) fitViewport()
    }

    LaunchedEffect(pendingFocusNodeId, placedMap, viewport) {
        val targetId = pendingFocusNodeId ?: return@LaunchedEffect
        if (viewport.width <= 0 || viewport.height <= 0) return@LaunchedEffect
        val target = placedMap[targetId] ?: return@LaunchedEffect
        ensureNodeVisible(target)
        pendingFocusNodeId = null
    }

    val allProposalIds = remember(result) { result.proposals.indices.map { "p_$it" }.toSet() }
    val anyCollapsed = collapsedIds.isNotEmpty()

    Column(modifier = Modifier.fillMaxSize().background(LingGouColors.PorcelainBase)) {
        MapToolbar(
            isAi = result.source == CollisionSource.AI,
            proposalCount = result.proposals.size,
            nodeCount = allNodes.size,
            anyCollapsed = anyCollapsed,
            onToggleAll = {
                setCollapsed(if (anyCollapsed) emptySet() else allProposalIds)
                pendingFitCheck = true
            },
            onZoomOut = { zoomBy(0.84f) },
            onReset = { fitViewport() },
            onZoomIn = { zoomBy(1.2f) },
        )
        HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .background(LingGouColors.PorcelainBase)
                .onSizeChanged { viewport = it }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(0.45f, 2.2f)
                        val ratio = next / scale
                        offsetX = centroid.x - (centroid.x - offsetX) * ratio + pan.x
                        offsetY = centroid.y - (centroid.y - offsetY) * ratio + pan.y
                        scale = next
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        translationX = offsetX
                        translationY = offsetY
                        scaleX = scale
                        scaleY = scale
                    }
                    .size(layout.second.first.dp, layout.second.second.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 24.dp.toPx()
                    var gx = step
                    while (gx < size.width) {
                        var gy = step
                        while (gy < size.height) {
                            drawCircle(LingGouColors.HairlineInk.copy(alpha = 0.28f), 1.dp.toPx(), Offset(gx, gy))
                            gy += step
                        }
                        gx += step
                    }
                    layout.first.forEach { child ->
                        val parent = child.node.parentId?.let { placedMap[it] } ?: return@forEach
                        val start = Offset((parent.x + parent.w).dp.toPx(), (parent.y + parent.h / 2f).dp.toPx())
                        val end = Offset(child.x.dp.toPx(), (child.y + child.h / 2f).dp.toPx())
                        val midX = (start.x + end.x) / 2f
                        val active = child.node.id == selectedId || parent.node.id == selectedId ||
                            (selectedNode.proposalIndex != null && child.node.proposalIndex == selectedNode.proposalIndex)
                        val color = if (active) LingGouColors.JadeSignal else LingGouColors.HairlineInk
                        val path = Path().apply {
                            moveTo(start.x, start.y)
                            cubicTo(midX, start.y, midX, end.y, end.x, end.y)
                        }
                        drawPath(path, color, style = Stroke(if (active) 2.dp.toPx() else 1.25.dp.toPx(), cap = StrokeCap.Round))
                        drawCircle(color, 2.4.dp.toPx(), start)
                        drawCircle(color, 2.4.dp.toPx(), end)
                    }
                }
                layout.first.forEach { item ->
                    MapNodeCard(
                        item = item,
                        selected = item.node.id == selectedId,
                        onSelect = { selectedId = item.node.id; addingChild = false },
                        onToggleCollapse = { toggleCollapse(item.node.id) },
                    )
                }
            }
        }

        HorizontalDivider(color = LingGouColors.HairlineInk, thickness = 1.dp)
        NodeInspector(
            node = selectedNode,
            addingChild = addingChild && canAddCustom,
            canAddChild = canAddCustom,
            draftText = draftText,
            onDraftChange = { draftText = it.take(MAX_CUSTOM_TEXT_LENGTH) },
            onStartAdd = {
                if (canAddCustom) {
                    addingChild = !addingChild
                    draftText = ""
                }
            },
            onConfirmAdd = {
                if (canAddCustom) {
                    val cleaned = draftText.replace(ENTRY_SEP, " ").replace(FIELD_SEP, " ").trim().take(MAX_CUSTOM_TEXT_LENGTH)
                    if (cleaned.isNotEmpty()) {
                        val newId = "c_${customEntries.size + 1}"
                        val nextList = customEntries + CustomEntry(newId, selectedNode.id, cleaned)
                        customRaw = encodeCustomEntries(nextList)
                        val ancestorIds = buildSet {
                            var cur: MapNode? = selectedNode
                            while (cur != null) {
                                add(cur.id)
                                cur = cur.parentId?.let { allNodes[it] }
                            }
                        }
                        if (ancestorIds.any { it in collapsedIds }) setCollapsed(collapsedIds - ancestorIds)
                        selectedId = newId
                        pendingFocusNodeId = newId
                        draftText = ""
                        addingChild = false
                    }
                }
            },
            onPlan = { selectedNode.proposalIndex?.let(onPlan) },
            onCollect = { onCollect(selectedNode.label) },
            onExpandIdea = { onExpandIdea(selectedNode.label) },
        )
    }
}

@Composable
private fun MapToolbar(
    isAi: Boolean,
    proposalCount: Int,
    nodeCount: Int,
    anyCollapsed: Boolean,
    onToggleAll: () -> Unit,
    onZoomOut: () -> Unit,
    onReset: () -> Unit,
    onZoomIn: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (isAi) "AI" else "本地",
                color = if (isAi) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isAi) LingGouColors.JadeWash else LingGouColors.AlmondTile)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Text("${proposalCount}方案 · ${nodeCount}节点", color = LingGouColors.WarmTaupe, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolBtn(if (anyCollapsed) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess, "折叠切换", onToggleAll)
            ToolBtn(Icons.Rounded.Remove, "缩小", onZoomOut)
            ToolBtn(Icons.Rounded.CenterFocusStrong, "复位视图", onReset)
            ToolBtn(Icons.Rounded.Add, "放大", onZoomIn)
        }
    }
}

@Composable
private fun ToolBtn(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .stringersTactilePress(onClick = onClick)
            .clip(CircleShape)
            .background(LingGouColors.AlmondTile)
            .border(1.dp, LingGouColors.HairlineInk, CircleShape),
    ) {
        Icon(icon, contentDescription = desc, tint = LingGouColors.EspressoInk, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun MapNodeCard(
    item: PlacedNode,
    selected: Boolean,
    onSelect: () -> Unit,
    onToggleCollapse: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val bg = when {
        selected -> LingGouColors.ActivePillFill
        item.node.kind == NodeKind.ROOT -> LingGouColors.ActivePillFill.copy(alpha = 0.85f)
        item.node.kind == NodeKind.PROPOSAL -> LingGouColors.CardSolid
        else -> LingGouColors.AlmondTile
    }
    val borderColor = when {
        selected -> LingGouColors.EspressoInk.copy(alpha = 0.65f)
        item.node.kind == NodeKind.ROOT -> LingGouColors.EspressoInk.copy(alpha = 0.35f)
        else -> LingGouColors.HairlineInk
    }
    val tagColor = when {
        selected || item.node.kind == NodeKind.ROOT -> LingGouColors.EspressoInk
        item.node.kind == NodeKind.PROPOSAL || item.node.kind == NodeKind.CUSTOM -> LingGouColors.JadeSignal
        else -> LingGouColors.WarmTaupe
    }
    Column(
        modifier = Modifier
            .offset(item.x.dp, item.y.dp)
            .size(item.w.dp, item.h.dp)
            .clip(shape)
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onSelect)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(item.node.tag, color = tagColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (item.node.children.isNotEmpty()) {
                Text(
                    text = if (item.collapsed) "+${item.node.children.size}" else "−",
                    color = if (item.collapsed) LingGouColors.JadeSignal else LingGouColors.WarmTaupe,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (item.collapsed) LingGouColors.JadeWash else LingGouColors.PorcelainBase.copy(alpha = 0.65f))
                        .clickable(onClick = onToggleCollapse)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        Text(
            text = item.node.label,
            color = LingGouColors.EspressoInk,
            fontSize = if (item.node.kind == NodeKind.ROOT || item.node.kind == NodeKind.PROPOSAL) 12.sp else 11.sp,
            lineHeight = 14.sp,
            fontWeight = if (item.node.kind == NodeKind.PROPOSAL || item.node.kind == NodeKind.ROOT) FontWeight.Medium else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NodeInspector(
    node: MapNode,
    addingChild: Boolean,
    canAddChild: Boolean = true,
    draftText: String,
    onDraftChange: (String) -> Unit,
    onStartAdd: () -> Unit,
    onConfirmAdd: () -> Unit,
    onPlan: () -> Unit,
    onCollect: () -> Unit,
    onExpandIdea: () -> Unit,
) {
    val contentScroll = rememberScrollState()
    LaunchedEffect(node.id) { contentScroll.scrollTo(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(LingGouColors.CardSolid)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 132.dp).verticalScroll(contentScroll),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = node.tag,
                    color = LingGouColors.JadeSignal,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 1.dp).clip(CircleShape).background(LingGouColors.JadeWash).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Text(
                    text = node.label,
                    color = LingGouColors.EspressoInk,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
            if (node.detail.isNotBlank() && node.detail != node.label) {
                Text(
                    text = node.detail,
                    color = LingGouColors.WarmTaupe,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (addingChild && canAddChild) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { onDraftChange(it.take(MAX_CUSTOM_TEXT_LENGTH)) },
                    singleLine = true,
                    placeholder = { Text("输入自定义子节点（最多${MAX_CUSTOM_TEXT_LENGTH}字）", color = LingGouColors.WarmTaupe, fontSize = 12.sp) },
                    textStyle = TextStyle(color = LingGouColors.EspressoInk, fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LingGouColors.EspressoInk.copy(alpha = 0.45f),
                        unfocusedBorderColor = LingGouColors.HairlineInk,
                        focusedContainerColor = LingGouColors.AlmondTile,
                        unfocusedContainerColor = LingGouColors.AlmondTile,
                        cursorColor = LingGouColors.EspressoInk,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .stringersTactilePress(onClick = onConfirmAdd)
                        .clip(CircleShape)
                        .background(LingGouColors.PrimaryApricot),
                ) { Icon(Icons.Rounded.Check, "添加", tint = LingGouColors.OnPrimaryInk, modifier = Modifier.size(18.dp)) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .stringersTactilePress(onClick = onStartAdd)
                        .clip(CircleShape)
                        .background(LingGouColors.AlmondTile)
                        .border(1.dp, LingGouColors.HairlineInk, CircleShape),
                ) { Icon(Icons.Rounded.Close, "取消", tint = LingGouColors.EspressoInk, modifier = Modifier.size(18.dp)) }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = onPlan,
                enabled = node.proposalIndex != null,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = LingGouColors.PrimaryApricot,
                    contentColor = LingGouColors.OnPrimaryInk,
                    disabledContainerColor = LingGouColors.AlmondTile,
                    disabledContentColor = LingGouColors.WarmTaupe,
                ),
                modifier = Modifier.height(48.dp).weight(1.15f),
            ) { Text("进入规划", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = onCollect,
                shape = CircleShape,
                border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = LingGouColors.AlmondTile, contentColor = LingGouColors.EspressoInk),
                modifier = Modifier.height(48.dp).weight(1f),
            ) { Text("灵感篮", fontSize = 12.sp, maxLines = 1, softWrap = false) }
            OutlinedButton(
                onClick = onExpandIdea,
                shape = CircleShape,
                border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = LingGouColors.AlmondTile, contentColor = LingGouColors.EspressoInk),
                modifier = Modifier.height(48.dp).weight(1f),
            ) { Text("继续发散", fontSize = 12.sp, maxLines = 1, softWrap = false) }
            if (canAddChild) {
                OutlinedButton(
                    onClick = onStartAdd,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, LingGouColors.HairlineInk),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = LingGouColors.AlmondTile, contentColor = LingGouColors.EspressoInk),
                    modifier = Modifier.height(48.dp).width(64.dp),
                ) { Text("+节点", fontSize = 12.sp, maxLines = 1, softWrap = false) }
            }
        }
    }
}

private fun buildIdeaTree(result: CollisionResultContext, customEntries: List<CustomEntry>): MapNode {
    val byParent = customEntries.groupBy { it.parentId }
    val visited = mutableSetOf<String>()
    fun attachCustom(parentId: String, proposalIdx: Int?): List<MapNode> =
        byParent[parentId].orEmpty().mapNotNull { e ->
            if (!visited.add(e.id)) return@mapNotNull null
            MapNode(e.id, parentId, e.text, e.text, "自定义", NodeKind.CUSTOM, proposalIdx, attachCustom(e.id, proposalIdx))
        }

    fun proposalNode(idx: Int, p: AiThemeProposalDto): MapNode {
        val pid = "p_$idx"
        val baseChildren = buildList {
            p.highlights.filter { it.isNotBlank() }.forEachIndexed { j, h ->
                val hid = "${pid}_h_$j"
                add(MapNode(hid, pid, h, h, "功能亮点", NodeKind.HIGHLIGHT, idx, attachCustom(hid, idx)))
            }
            if (p.comparison.isNotBlank()) {
                val cid = "${pid}_cmp"
                add(MapNode(cid, pid, p.comparison, p.comparison, "对比建议", NodeKind.COMPARE, idx, attachCustom(cid, idx)))
            }
            if (p.pitfalls.isNotBlank()) {
                val fid = "${pid}_pit"
                add(MapNode(fid, pid, p.pitfalls, p.pitfalls, "避坑提示", NodeKind.PITFALL, idx, attachCustom(fid, idx)))
            }
            addAll(attachCustom(pid, idx))
        }
        val detail = listOfNotNull(
            p.subtitle.takeIf { it.isNotBlank() },
            "${p.platform} · ${durationLabel(p.durationTag)}".takeIf { p.platform.isNotBlank() },
            p.comparison.takeIf { it.isNotBlank() }?.let { "对比：$it" },
            p.pitfalls.takeIf { it.isNotBlank() }?.let { "避坑：$it" },
        ).joinToString("\n")
        return MapNode(pid, "root", p.title.ifBlank { "方案 ${idx + 1}" }, detail, "方案 ${idx + 1}", NodeKind.PROPOSAL, idx, baseChildren)
    }

    val modeTags = buildList {
        if (result.platform.isNotBlank()) add(result.platform)
        add(durationLabel(result.durationTag))
        if (result.reverseMode) add("逆向模式")
        if (result.alternate) add("换一批")
    }.joinToString(" · ")
    val rootChildren = result.proposals.mapIndexed(::proposalNode) + attachCustom("root", null)
    return MapNode("root", null, result.generatedKeywords.ifBlank { "核心灵感" }, modeTags, "根灵感", NodeKind.ROOT, null, rootChildren)
}

private fun nodeSize(kind: NodeKind): Pair<Float, Float> = when (kind) {
    NodeKind.ROOT -> 118f to 66f
    NodeKind.PROPOSAL -> 144f to 70f
    else -> 144f to 54f
}

private fun layoutTree(root: MapNode, collapsedIds: Set<String>): Pair<List<PlacedNode>, Pair<Float, Float>> {
    val heights = mutableMapOf<String, Float>()
    fun measure(n: MapNode): Float {
        val h = nodeSize(n.kind).second
        val res = if (n.id in collapsedIds || n.children.isEmpty()) h else {
            maxOf(h, n.children.sumOf { measure(it).toDouble() }.toFloat() + GAP_Y * (n.children.size - 1))
        }
        heights[n.id] = res
        return res
    }
    val totalH = measure(root)
    val placed = mutableListOf<PlacedNode>()
    var maxX = PAD
    fun place(n: MapNode, x: Float, topY: Float) {
        val (w, h) = nodeSize(n.kind)
        val subH = heights.getValue(n.id)
        val collapsed = n.id in collapsedIds && n.children.isNotEmpty()
        placed += PlacedNode(n, x, topY + (subH - h) / 2f, w, h, collapsed)
        maxX = maxOf(maxX, x + w)
        if (!collapsed && n.children.isNotEmpty()) {
            val childH = n.children.sumOf { heights.getValue(it.id).toDouble() }.toFloat() + GAP_Y * (n.children.size - 1)
            var cy = topY + (subH - childH) / 2f
            n.children.forEach { c ->
                place(c, x + w + GAP_X, cy)
                cy += heights.getValue(c.id) + GAP_Y
            }
        }
    }
    place(root, PAD, PAD)
    return placed to ((maxX + PAD) to (totalH + PAD * 2))
}

private fun flattenTree(root: MapNode): Map<String, MapNode> = buildMap {
    fun walk(n: MapNode) { put(n.id, n); n.children.forEach(::walk) }
    walk(root)
}


private fun encodeCustomEntries(list: List<CustomEntry>): String =
    list.joinToString(ENTRY_SEP) { "${it.id}$FIELD_SEP${it.parentId}$FIELD_SEP${it.text}" }

private fun decodeCustomEntries(raw: String): List<CustomEntry> =
    raw.split(ENTRY_SEP).mapNotNull { row ->
        val parts = row.split(FIELD_SEP)
        if (parts.size == 3 && parts[2].isNotBlank()) CustomEntry(parts[0], parts[1], parts[2].take(MAX_CUSTOM_TEXT_LENGTH)) else null
    }.take(MAX_CUSTOM_NODES)
