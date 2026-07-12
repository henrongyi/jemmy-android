package com.alloy.chat.core.search

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 搜索状态
 */
sealed class SearchState {
    object Idle : SearchState()
    data class Searching(val query: String, val progress: Float = 0f) : SearchState()
    data class Success(val results: List<SearchResult>, val query: String) : SearchState()
    data class Error(val message: String, val query: String) : SearchState()
}

/**
 * 搜索结果
 */
data class SearchResult(
    val id: String,
    val title: String,
    val url: String,
    val snippet: String,
    val domain: String,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * 搜索服务接口
 */
interface SearchService {
    val name: String
    val state: StateFlow<SearchState>
    suspend fun search(query: String, maxResults: Int = 10): List<SearchResult>
    fun cancel()
}

/**
 * 搜索管理器 - 支持多个搜索引擎
 */
class SearchManager {
    private val _currentState = MutableStateFlow<SearchState>(SearchState.Idle)
    val currentState: StateFlow<SearchState> = _currentState

    private val services = mutableMapOf<String, SearchService>()
    private var activeService: SearchService? = null

    fun registerService(service: SearchService) {
        services[service.name] = service
    }

    fun getService(name: String): SearchService? = services[name]

    suspend fun search(
        query: String,
        serviceName: String? = null,
        maxResults: Int = 10
    ): List<SearchResult> {
        val service = serviceName?.let { services[it] } ?: services.values.firstOrNull()
            ?: throw IllegalStateException("No search service available")

        activeService = service
        _currentState.value = SearchState.Searching(query)

        return try {
            val results = service.search(query, maxResults)
            _currentState.value = SearchState.Success(results, query)
            results
        } catch (e: Exception) {
            _currentState.value = SearchState.Error(e.message ?: "Unknown error", query)
            emptyList()
        }
    }

    fun cancel() {
        activeService?.cancel()
        _currentState.value = SearchState.Idle
    }
}

/**
 * 默认搜索服务实现（占位符，等待接入真实 API）
 */
class DefaultSearchService : SearchService {
    override val name = "default"

    private val _state = MutableStateFlow<SearchState>(SearchState.Idle)
    override val state: StateFlow<SearchState> = _state

    override suspend fun search(query: String, maxResults: Int): List<SearchResult> {
        _state.value = SearchState.Searching(query)

        // TODO: 接入真实搜索 API（Tavily, Exa, Brave 等）
        // 这里返回模拟结果作为框架示例
        kotlinx.coroutines.delay(500)

        val mockResults = (1..maxResults.coerceAtMost(5)).map { i ->
            SearchResult(
                id = "$i",
                title = "搜索结果 $i: $query",
                url = "https://example.com/result$i",
                snippet = "这是关于 \"$query\" 的搜索结果片段...",
                domain = "example.com"
            )
        }

        _state.value = SearchState.Success(mockResults, query)
        return mockResults
    }

    override fun cancel() {
        _state.value = SearchState.Idle
    }
}
