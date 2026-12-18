package com.linggou.app.feature.project

import com.linggou.app.core.local.DesignSkillCatalog
import com.linggou.app.core.network.DYNAMIC_DESIGN_FIELD
import com.linggou.app.core.network.DynamicDraft
import com.linggou.app.core.network.PlanAssistRequest
import com.linggou.app.core.network.ProjectDetailDto
import com.linggou.app.core.network.parseDynamicDraft
import java.security.MessageDigest

internal fun dynamicDraftKey(
    project: ProjectDetailDto,
    features: List<String>,
    styleId: String,
): String {
    val parts = ArrayList<String>()
    fun add(value: String) {
        parts += value
    }

    fun addList(label: String, values: List<String>) {
        add(label)
        add(values.size.toString())
        values.forEach { add(it) }
    }

    add("linggou-dynamic-draft-key-v1")
    add("projectId")
    add(project.id.toString())
    add("name")
    add(project.name.trim())
    add("description")
    add(project.description.trim())
    add("platform")
    add(project.platform.trim().uppercase())
    add("durationTag")
    add(project.durationTag.trim().uppercase())
    add("styleId")
    add(styleId.trim())
    addList("features", features.map { it.trim() })

    val skill = project.pageSkill ?: DesignSkillCatalog.materialDesign3Skill()
    add("skill.slug")
    add(skill.slug.trim().lowercase())
    add("skill.name")
    add(skill.name.trim())
    add("skill.summary")
    add(skill.summary.trim())
    add("skill.custom")
    add(if (skill.isCustom) "1" else "0")
    addList("skill.rules", skill.rules.map { it.trim() })
    addList("skill.antiPatterns", skill.antiPatterns.map { it.trim() })
    add("skill.markdown")
    add(skill.skillMarkdown.trim())

    add("paletteName")
    add(project.paletteName?.trim().orEmpty())
    addList("palette", project.palette.map { it.trim() })

    val layout = project.layoutTemplate
    if (layout == null) {
        add("layout.none")
    } else {
        add("layout.present")
        add(layout.structureCode.trim())
        add(layout.name.trim())
        add(layout.summary.trim())
        add(layout.bestFor.trim())
        addList("layout.components", layout.recommendedComponents.map { it.trim() })
    }

    val digest = MessageDigest.getInstance("SHA-256")
    parts.forEach { part ->
        val bytes = part.toByteArray(Charsets.UTF_8)
        digest.update(bytes.size.toString().toByteArray(Charsets.UTF_8))
        digest.update(58.toByte())
        digest.update(bytes)
        digest.update(0.toByte())
    }
    val hash = digest.digest()
    return buildString(hash.size * 2) {
        hash.forEach { byte ->
            val value = byte.toInt() and 0xFF
            if (value < 0x10) append('0')
            append(value.toString(16))
        }
    }
}

internal fun matchingDynamicDraft(
    project: ProjectDetailDto,
    features: List<String>,
    notes: PlanNotes,
): DynamicDraft? {
    val styleId = notes.visualStyleId.trim()
    if (styleId.isEmpty() || findVisualStyle(styleId) == null) return null
    val savedJson = notes.dynamicDraftJson
    val savedKey = notes.dynamicDraftKey
    if (savedJson.isBlank() || savedKey.isBlank()) return null
    val expectedKey = dynamicDraftKey(project = project, features = features, styleId = styleId)
    if (savedKey != expectedKey) return null
    return parseDynamicDraft(savedJson, features.size)
}

internal fun buildDynamicDraftRequest(
    project: ProjectDetailDto,
    ctx: AgentPackPlanContext,
    styleId: String,
    allowAi: Boolean,
): PlanAssistRequest {
    val cleanStyleId = styleId.trim()
    val style = findVisualStyle(cleanStyleId) ?: VisualDesignPresets.CalmUtility
    val skill = resolveVisualSkillProfile(project.pageSkill)
    val sourceSkill = project.pageSkill ?: DesignSkillCatalog.materialDesign3Skill()
    val skillRules = buildList {
        add(skill.componentSummary)
        addAll(skill.customRules)
        addAll(skill.customAntiPatterns)
        addAll(sourceSkill.rules.take(4))
        addAll(sourceSkill.antiPatterns.take(2))
    }.asSequence()
        .map { clipDynamicField(it, 110) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(6)
        .toList()

    val summary = ctx.briefSummary.trim().ifBlank {
        ctx.selectedProposalSubtitle.trim().ifBlank { project.description.trim() }
    }
    val layout = project.layoutTemplate
    val paletteName = project.paletteName?.trim().orEmpty()
    val paletteColors = project.palette.asSequence()
        .map { clipDynamicField(it, 24) }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(10)
        .toList()

    val alternatives = buildList {
        add("styleId=${style.id}")
        add("styleName=${clipDynamicField(style.name, 40)}")
        add(
            "styleTraits=${
                clipDynamicField(
                    "${style.summary}；${style.layoutName}；${style.composition}；密度:${style.density}",
                    220,
                )
            }",
        )
        add("skillName=${clipDynamicField(skill.displayName, 60)}")
        skillRules.forEach { add("skillRule=$it") }
        add("paletteName=${clipDynamicField(paletteName, 80)}")
        paletteColors.forEach { add("paletteColor=$it") }
        listOf(
            style.colors.background,
            style.colors.surface,
            style.colors.textPrimary,
            style.colors.accent,
            style.colors.onAccent,
            style.colors.textMuted,
        ).forEach { add("styleColor=${clipDynamicField(it, 24)}") }
        if (layout != null) {
            add("layoutCode=${clipDynamicField(layout.structureCode, 60)}")
            add("layoutName=${clipDynamicField(layout.name, 60)}")
            add("layoutSummary=${clipDynamicField(layout.summary, 180)}")
            layout.recommendedComponents.asSequence()
                .map { clipDynamicField(it, 48) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(8)
                .forEach { add("layoutComponent=$it") }
        } else {
            add("layoutCode=")
            add("layoutName=")
            add("layoutSummary=")
        }
        add("platformHint=${clipDynamicField(ctx.platformUiHint, 180)}")
    }

    return PlanAssistRequest(
        field = DYNAMIC_DESIGN_FIELD,
        name = clipDynamicField(ctx.projectName, 60),
        summary = summary,
        platform = project.platform.trim(),
        durationTag = project.durationTag.trim(),
        features = ctx.features,
        alternatives = alternatives,
        current = clipDynamicField(skill.displayName, 60),
        variant = VisualDesignPresets.all.indexOfFirst { it.id == style.id }.coerceAtLeast(0),
        allowAi = allowAi,
    )
}

private fun clipDynamicField(raw: String, maxUnits: Int): String {
    val clean = cleanDesignLine(raw)
    if (maxUnits <= 0 || clean.isEmpty()) return ""
    if (clean.length <= maxUnits) return clean
    var end = maxUnits
    if (end > 0 && clean[end - 1].isHighSurrogate()) end -= 1
    return clean.substring(0, end).trimEnd()
}
