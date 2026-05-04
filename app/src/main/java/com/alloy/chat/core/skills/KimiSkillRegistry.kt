package com.alloy.chat.core.skills

import kotlinx.serialization.Serializable

@Serializable
data class KimiSkill(
    val id: String,
    val name: String,
    val description: String = "",
    val keywords: List<String> = emptyList(),
    val systemPrompt: String = "",
    val sourceUrl: String = "",
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val installedAt: Long = System.currentTimeMillis()
)

object KimiSkillRegistry {
    val builtInSkills = listOf(
        KimiSkill(
            id = "skill-help",
            name = "Skills 说明",
            description = "解释基米说当前支持的 Skills、工作目录和安装方式。",
            keywords = listOf("skill", "skills", "技能", "opencode", "插件", "能生成什么格式"),
            builtIn = true,
            systemPrompt = """
                用户正在询问基米说的 Skills 能力。请直接说明：
                1. Skills 在手机端安装、启停和删除，设置页可管理。
                2. 你会自动查看已启用 Skills，并按用户任务选择最合适的 Skill。
                3. 如果现有 Skills 不够，你可以申请安装新 Skill，但必须输出 <skill_install ...> 动作块，用户确认后才会安装。
                4. 你不能执行任意脚本，也不能越权访问工作目录以外路径。
            """.trimIndent()
        ),
        KimiSkill(
            id = "markdown-document",
            name = "Markdown 文档",
            description = "生成计划书、总结、README、说明书、隐私政策等结构化文档。",
            keywords = listOf("markdown", "md", "readme", "计划书", "总结", "文档", "说明书", "隐私政策", "条款"),
            builtIn = true,
            systemPrompt = """
                启用 Markdown 文档 Skill。
                输出要求：结构清楚、标题明确、短段落、表格或清单优先；先给可直接使用的正文。
                如果用户要求保存，请使用 .md 文件名输出 workspace_write 动作块。
            """.trimIndent()
        ),
        KimiSkill(
            id = "html-page",
            name = "HTML 页面",
            description = "生成单文件 HTML 页面、落地页、可预览报告。",
            keywords = listOf("html", "网页", "页面", "landing", "落地页", "单文件"),
            builtIn = true,
            systemPrompt = """
                启用 HTML 页面 Skill。
                输出要求：默认生成单文件 HTML，内联 CSS，结构语义清楚，移动端可读；避免外链依赖。
                如果用户要求保存，请使用 .html 文件名输出 workspace_write 动作块。
            """.trimIndent()
        ),
        KimiSkill(
            id = "csv-table",
            name = "CSV 表格",
            description = "生成可导入电子表格的 CSV、清单、预算、排期。",
            keywords = listOf("csv", "excel", "xlsx", "表格", "预算", "排期", "清单", "数据表"),
            builtIn = true,
            systemPrompt = """
                启用 CSV 表格 Skill。
                输出要求：优先提供 UTF-8 CSV；字段名明确；中文内容需要用双引号包裹，内部双引号转义为两个双引号。
                如果用户要求 xlsx，先生成可导入的 .csv，并说明当前客户端会以文本方式写入，后续可再做真正 xlsx 渲染器。
                如果用户要求保存，请使用 .csv 文件名输出 workspace_write 动作块。
            """.trimIndent()
        ),
        KimiSkill(
            id = "slides-outline",
            name = "幻灯片大纲",
            description = "生成 PPT/Keynote 演示稿结构、讲稿、分镜。",
            keywords = listOf("ppt", "pptx", "keynote", "幻灯片", "演示文稿", "slide", "slides", "路演"),
            builtIn = true,
            systemPrompt = """
                启用幻灯片大纲 Skill。
                输出要求：按页给标题、核心信息、视觉建议、演讲备注；每页控制信息密度。
                如果用户要求 pptx，先生成可转制的 Markdown 幻灯片大纲；当前客户端不直接写二进制 pptx。
                如果用户要求保存，请使用 .md 文件名输出 workspace_write 动作块。
            """.trimIndent()
        ),
        KimiSkill(
            id = "json-data",
            name = "JSON 数据",
            description = "生成配置、结构化数据、接口样例、清单数据。",
            keywords = listOf("json", "schema", "配置", "接口", "结构化", "数据"),
            builtIn = true,
            systemPrompt = """
                启用 JSON 数据 Skill。
                输出要求：优先给合法 JSON；必要时先解释字段含义，再给代码块；不要在 JSON 内写注释。
                如果用户要求保存，请使用 .json 文件名输出 workspace_write 动作块。
            """.trimIndent()
        )
    )

    fun resolve(userText: String, skills: List<KimiSkill>): KimiSkill? {
        val text = userText.lowercase()
        return skills
            .filter { it.enabled }
            .map { skill ->
                skill to skill.keywords.count { it.lowercase() in text } +
                    if (skill.name.lowercase() in text) 2 else 0
            }
            .filter { (_, score) -> score > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    fun summary(skills: List<KimiSkill>): String = skills
        .filter { it.enabled }
        .joinToString("\n") { skill ->
            val kws = skill.keywords.take(8).joinToString(", ")
            "- ${skill.name}: ${skill.description}${if (kws.isNotBlank()) "；触发词：$kws" else ""}"
        }
}
