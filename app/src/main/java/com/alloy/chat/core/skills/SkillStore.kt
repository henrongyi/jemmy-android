package com.alloy.chat.core.skills

import com.alloy.chat.core.datastore.PreferencesManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class SkillStore @Inject constructor(
    private val prefsManager: PreferencesManager,
    private val json: Json
) {
    val skills: Flow<List<KimiSkill>> = combine(
        prefsManager.installedSkillsJson,
        prefsManager.disabledBuiltInSkillIdsJson
    ) { installedJson, disabledIdsJson ->
        val custom = decodeSkills(installedJson).filter { !it.builtIn }
        val disabledBuiltIns = decodeStringSet(disabledIdsJson)
        val builtIns = KimiSkillRegistry.builtInSkills.map {
            it.copy(enabled = it.id !in disabledBuiltIns)
        }
        (builtIns + custom).distinctBy { it.id }.sortedWith(
            compareBy<KimiSkill> { !it.builtIn }.thenBy { it.name.lowercase() }
        )
    }

    suspend fun getEnabledSkills(): List<KimiSkill> = skills.first().filter { it.enabled }

    suspend fun upsertSkill(skill: KimiSkill) {
        val safeSkill = normalize(skill, skill.sourceUrl)
        val current = decodeSkills(prefsManager.installedSkillsJson.first()).filter { it.id != safeSkill.id }
        prefsManager.setInstalledSkillsJson(json.encodeToString(current + safeSkill))
    }

    suspend fun removeSkill(id: String) {
        if (KimiSkillRegistry.builtInSkills.any { it.id == id }) return
        val current = decodeSkills(prefsManager.installedSkillsJson.first()).filter { it.id != id }
        prefsManager.setInstalledSkillsJson(json.encodeToString(current))
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        if (KimiSkillRegistry.builtInSkills.any { it.id == id }) {
            val disabled = decodeStringSet(prefsManager.disabledBuiltInSkillIdsJson.first()).toMutableSet()
            if (enabled) disabled.remove(id) else disabled.add(id)
            prefsManager.setDisabledBuiltInSkillIdsJson(json.encodeToString(disabled.toList()))
            return
        }
        val current = decodeSkills(prefsManager.installedSkillsJson.first())
        val updated = current.map { if (it.id == id) it.copy(enabled = enabled) else it }
        prefsManager.setInstalledSkillsJson(json.encodeToString(updated))
    }

    fun parseInstallText(raw: String, sourceUrl: String = ""): KimiSkill {
        val text = raw.trim().take(MAX_SKILL_CHARS)
        require(text.isNotBlank()) { "Skill 内容为空" }

        val decoded = runCatching { json.decodeFromString<KimiSkill>(text) }.getOrNull()
        if (decoded != null) {
            return normalize(decoded, sourceUrl)
        }

        val arrayDecoded = runCatching { json.decodeFromString<List<KimiSkill>>(text) }.getOrNull()
        if (!arrayDecoded.isNullOrEmpty()) {
            return normalize(arrayDecoded.first(), sourceUrl)
        }

        parseSkillMarkdown(text, sourceUrl)?.let { return it }

        val title = Regex("""(?m)^#\s+(.+)$""").find(text)?.groupValues?.getOrNull(1)
            ?: Regex("""(?m)^name\s*[:：]\s*(.+)$""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.getOrNull(1)
            ?: "自定义 Skill"
        val description = Regex("""(?m)^description\s*[:：]\s*(.+)$""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1).orEmpty()
        val keywords = Regex("""(?m)^keywords?\s*[:：]\s*(.+)$""", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.getOrNull(1)
            ?.split(',', '，', ';', '；')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        return normalize(
            KimiSkill(
                id = title,
                name = title.take(40),
                description = description.ifBlank { "从手机端导入的自定义 Skill。" },
                keywords = keywords.ifEmpty { listOf(title.take(20)) },
                systemPrompt = text,
                sourceUrl = sourceUrl
            ),
            sourceUrl
        )
    }

    private fun normalize(skill: KimiSkill, sourceUrl: String): KimiSkill {
        val cleanName = skill.name.trim().ifBlank { "自定义 Skill" }.take(40)
        val id = safeSkillId(skill.id.ifBlank { cleanName })
        val finalId = if (KimiSkillRegistry.builtInSkills.any { it.id == id }) "custom-$id" else id
        return skill.copy(
            id = finalId,
            name = cleanName,
            description = skill.description.trim().take(160).ifBlank { "自定义 Skill" },
            keywords = skill.keywords.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(24),
            systemPrompt = skill.systemPrompt.trim().take(MAX_SKILL_CHARS),
            sourceUrl = sourceUrl.ifBlank { skill.sourceUrl },
            enabled = true,
            builtIn = false,
            installedAt = System.currentTimeMillis()
        )
    }

    private fun parseSkillMarkdown(text: String, sourceUrl: String): KimiSkill? {
        if (!text.startsWith("---")) return null
        val end = text.indexOf("\n---", startIndex = 3)
        if (end <= 0) return null
        val frontmatter = text.substring(3, end).trim()
        val body = text.substring(end + 4).trim()
        val fields = parseYamlLike(frontmatter)
        val name = fields["name"] ?: Regex("""(?m)^#\s+(.+)$""").find(body)?.groupValues?.getOrNull(1)
        val description = listOfNotNull(fields["description"], fields["when_to_use"], fields["when-to-use"])
            .joinToString("\n")
            .ifBlank { body.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty() }
        if (name.isNullOrBlank() && description.isBlank()) return null
        val keywords = buildList {
            name?.split('-', '_', ' ', '，', ',')?.forEach { if (it.isNotBlank()) add(it.trim()) }
            fields["keywords"]?.split(',', '，', ';', '；')?.forEach { if (it.isNotBlank()) add(it.trim()) }
        }.distinct().take(24)
        return normalize(
            KimiSkill(
                id = name ?: "agent-skill",
                name = (name ?: "Agent Skill").take(40),
                description = description.ifBlank { "Agent Skill" },
                keywords = keywords,
                systemPrompt = text,
                sourceUrl = sourceUrl
            ),
            sourceUrl
        )
    }

    private fun parseYamlLike(frontmatter: String): Map<String, String> {
        val result = linkedMapOf<String, String>()
        var currentKey: String? = null
        frontmatter.lines().forEach { rawLine ->
            val line = rawLine.trimEnd()
            if (line.isBlank() || line.trimStart().startsWith("#")) return@forEach
            if (rawLine.startsWith(" ") || rawLine.startsWith("\t")) {
                currentKey?.let { key ->
                    result[key] = listOf(result[key].orEmpty(), line.trim()).filter { it.isNotBlank() }.joinToString("\n")
                }
                return@forEach
            }
            val idx = line.indexOf(':')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim().lowercase()
            val value = line.substring(idx + 1).trim().trim('"', '\'')
            result[key] = value
            currentKey = key
        }
        return result
    }

    private fun decodeSkills(value: String): List<KimiSkill> =
        runCatching { json.decodeFromString<List<KimiSkill>>(value.ifBlank { "[]" }) }
            .getOrDefault(emptyList())

    private fun decodeStringSet(value: String): Set<String> =
        runCatching { json.decodeFromString<List<String>>(value.ifBlank { "[]" }).toSet() }
            .getOrDefault(emptySet())

    private fun safeSkillId(raw: String): String {
        val slug = raw.lowercase()
            .replace(Regex("[^a-z0-9\\u4e00-\\u9fa5_-]+"), "-")
            .trim('-')
            .take(48)
        return slug.ifBlank { "skill-${System.currentTimeMillis()}" }
    }

    companion object {
        private const val MAX_SKILL_CHARS = 64_000
    }
}
