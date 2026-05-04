package com.alloy.chat.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alloy.chat.core.skills.KimiSkill
import com.alloy.chat.core.skills.SkillStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class SkillSettingsUiState(
    val skills: List<KimiSkill> = emptyList(),
    val installing: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class SkillSettingsViewModel @Inject constructor(
    private val skillStore: SkillStore,
    private val client: OkHttpClient,
    private val json: Json
) : ViewModel() {
    private val _uiState = MutableStateFlow(SkillSettingsUiState())
    val uiState: StateFlow<SkillSettingsUiState> = _uiState.asStateFlow()
    private val webClient = client.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    init {
        viewModelScope.launch {
            skillStore.skills.collectLatest { skills ->
                _uiState.update { it.copy(skills = skills) }
            }
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { skillStore.setEnabled(id, enabled) }
    }

    fun remove(id: String) {
        viewModelScope.launch { skillStore.removeSkill(id) }
    }

    fun saveManual(name: String, description: String, keywords: String, prompt: String, existingId: String? = null) {
        viewModelScope.launch {
            runCatching {
                val skill = KimiSkill(
                    id = existingId ?: name,
                    name = name,
                    description = description,
                    keywords = keywords.split(',', '，', ';', '；').map { it.trim() }.filter { it.isNotBlank() },
                    systemPrompt = prompt
                )
                skillStore.upsertSkill(skill)
            }.onSuccess {
                _uiState.update { it.copy(message = "Skill 已保存") }
            }.onFailure { error ->
                _uiState.update { it.copy(message = "保存失败：${error.message ?: "未知错误"}") }
            }
        }
    }

    fun installFromText(text: String, source: String = "") {
        viewModelScope.launch {
            runCatching {
                val skill = skillStore.parseInstallText(text, source)
                skillStore.upsertSkill(skill)
            }.onSuccess {
                _uiState.update { it.copy(message = "Skill 已安装") }
            }.onFailure { error ->
                _uiState.update { it.copy(message = "安装失败：${error.message ?: "未知错误"}") }
            }
        }
    }

    fun installFromUrl(url: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            _uiState.update { it.copy(message = "请输入 http 或 https 地址") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(installing = true, message = null) }
            runCatching {
                val skillTexts = withContext(Dispatchers.IO) { fetchSkillTexts(cleanUrl) }
                if (skillTexts.isEmpty()) error("没有找到可安装的 SKILL.md 或 Skill 文本")
                skillTexts.take(MAX_SKILLS_PER_URL).forEach { (text, source) ->
                    val skill = skillStore.parseInstallText(text, source)
                    skillStore.upsertSkill(skill)
                }
            }.onSuccess {
                _uiState.update { it.copy(installing = false, message = "Skill 已从 URL 安装") }
            }.onFailure { error ->
                _uiState.update { it.copy(installing = false, message = "安装失败：${error.message ?: "未知错误"}") }
            }
        }
    }

    private fun fetchSkillTexts(url: String): List<Pair<String, String>> {
        githubRawCandidates(url).forEach { candidate ->
            runCatching { downloadText(candidate) }.getOrNull()?.let { return listOf(it to candidate) }
        }

        val repo = parseGithubRepo(url)
        if (repo != null) {
            val discovered = discoverGithubSkillFiles(repo.owner, repo.repo, repo.branch, repo.path)
            if (discovered.isNotEmpty()) {
                return discovered.take(MAX_SKILLS_PER_URL).mapNotNull { rawUrl ->
                    runCatching { downloadText(rawUrl) to rawUrl }.getOrNull()
                }
            }
        }

        return listOf(downloadText(url) to url)
    }

    private fun downloadText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "text/plain,application/json,*/*;q=0.8")
            .header("User-Agent", "KimiShuo-Skills/1.0")
            .get()
            .build()
        webClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body ?: error("空响应")
            if (body.contentLength() > MAX_DOWNLOAD_BYTES) error("Skill 文件超过 512KB")
            return body.string().take(MAX_DOWNLOAD_BYTES.toInt())
        }
    }

    private data class GithubRepoRef(val owner: String, val repo: String, val branch: String?, val path: String)

    private fun parseGithubRepo(url: String): GithubRepoRef? {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return null
        if (uri.host != "github.com") return null
        val parts = uri.path.trim('/').split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null
        val owner = parts[0]
        val repo = parts[1].removeSuffix(".git")
        if (parts.size >= 5 && parts[2] in setOf("tree", "blob")) {
            return GithubRepoRef(owner, repo, parts[3], parts.drop(4).joinToString("/"))
        }
        return GithubRepoRef(owner, repo, null, "")
    }

    private fun githubRawCandidates(url: String): List<String> {
        if ("raw.githubusercontent.com" in url) return listOf(url)
        val repo = parseGithubRepo(url) ?: return emptyList()
        val path = repo.path.trim('/')
        val branches = listOfNotNull(repo.branch) + listOf("main", "master")
        return branches.flatMap { branch ->
            when {
                path.endsWith("SKILL.md", ignoreCase = true) ->
                    listOf("https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/$path")
                path.isNotBlank() ->
                    listOf(
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/$path/SKILL.md",
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/$path/skill.md"
                    )
                else ->
                    listOf(
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/SKILL.md",
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.repo}/$branch/skill.md"
                    )
            }
        }.distinct()
    }

    private fun discoverGithubSkillFiles(owner: String, repo: String, preferredBranch: String?, pathPrefix: String): List<String> {
        val branches = listOfNotNull(preferredBranch) + listOf("main", "master")
        branches.forEach { branch ->
            val apiUrl = "https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1"
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "KimiShuo-Skills/1.0")
                .build()
            val paths = runCatching {
                webClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching emptyList<String>()
                    val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    obj["tree"]?.jsonArray?.mapNotNull { item ->
                        val entry = item.jsonObject
                        val type = entry["type"]?.jsonPrimitive?.content.orEmpty()
                        val path = entry["path"]?.jsonPrimitive?.content.orEmpty()
                        if (type == "blob" && path.endsWith("SKILL.md", ignoreCase = true)) path else null
                    }.orEmpty()
                }
            }.getOrDefault(emptyList())
            val prefix = pathPrefix.trim('/').takeIf { it.isNotBlank() }
            val filtered = paths.filter { prefix == null || it.startsWith("$prefix/") || it == prefix }
            if (filtered.isNotEmpty()) {
                return filtered.map { "https://raw.githubusercontent.com/$owner/$repo/$branch/$it" }
            }
        }
        return emptyList()
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    companion object {
        private const val MAX_DOWNLOAD_BYTES = 512L * 1024L
        private const val MAX_SKILLS_PER_URL = 32
    }
}
