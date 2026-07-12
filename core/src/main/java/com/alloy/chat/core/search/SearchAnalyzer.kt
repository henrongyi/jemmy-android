package com.alloy.chat.core.search

/**
 * 搜索分析器 - 判断搜索结果是否充分
 */
class SearchAnalyzer {

    /**
     * 分析结果
     */
    data class AnalysisResult(
        val isSufficient: Boolean,
        val confidence: Float,
        val suggestedQuery: String? = null,
        val reason: String
    )

    /**
     * 分析搜索结果是否充分
     *
     * @param originalQuery 原始查询
     * @param results 搜索结果列表
     * @param userQuestion 用户原始问题
     * @return 分析结果
     */
    fun analyzeResults(
        originalQuery: String,
        results: List<SearchResult>,
        userQuestion: String
    ): AnalysisResult {
        // 规则 1: 没有结果，需要继续搜索
        if (results.isEmpty()) {
            return AnalysisResult(
                isSufficient = false,
                confidence = 1.0f,
                suggestedQuery = reformulateQuery(originalQuery),
                reason = "没有找到相关结果，建议重新搜索"
            )
        }

        // 规则 2: 结果太少（< 3个），可能需要扩展搜索
        if (results.size < 3) {
            return AnalysisResult(
                isSufficient = false,
                confidence = 0.6f,
                suggestedQuery = expandQuery(originalQuery),
                reason = "结果较少，建议扩展搜索范围"
            )
        }

        // 规则 3: 检查结果相关性
        val relevanceScore = calculateRelevance(results, userQuestion)
        if (relevanceScore < 0.5f) {
            return AnalysisResult(
                isSufficient = false,
                confidence = 0.8f,
                suggestedQuery = refineQuery(originalQuery, userQuestion),
                reason = "结果相关性较低，建议优化查询"
            )
        }

        // 规则 4: 结果充分
        return AnalysisResult(
            isSufficient = true,
            confidence = relevanceScore,
            reason = "找到了充分的相关信息"
        )
    }

    /**
     * 重新表述查询（换一种说法）
     */
    private fun reformulateQuery(query: String): String {
        // 简单的同义词替换和重组
        return when {
            query.contains("如何") -> query.replace("如何", "怎么")
            query.contains("什么") -> query.replace("什么", "哪些")
            query.contains("为什么") -> query.replace("为什么", "原因")
            else -> "$query 详细介绍"
        }
    }

    /**
     * 扩展查询（添加相关词）
     */
    private fun expandQuery(query: String): String {
        return "$query 相关信息"
    }

    /**
     * 优化查询（根据用户问题调整）
     */
    private fun refineQuery(query: String, userQuestion: String): String {
        // 从用户问题中提取关键词
        val keywords = extractKeywords(userQuestion)
        return if (keywords.isNotEmpty()) {
            "$query ${keywords.take(2).joinToString(" ")}"
        } else {
            query
        }
    }

    /**
     * 计算结果相关性分数
     */
    private fun calculateRelevance(results: List<SearchResult>, userQuestion: String): Float {
        if (results.isEmpty()) return 0f

        val questionKeywords = extractKeywords(userQuestion)
        if (questionKeywords.isEmpty()) return 0.5f

        val relevantCount = results.count { result ->
            val resultText = "${result.title} ${result.snippet}".lowercase()
            questionKeywords.any { keyword ->
                resultText.contains(keyword.lowercase())
            }
        }

        return relevantCount.toFloat() / results.size
    }

    /**
     * 提取关键词（简化版）
     */
    private fun extractKeywords(text: String): List<String> {
        // 移除常见停用词
        val stopWords = setOf(
            "的", "了", "在", "是", "我", "有", "和", "就", "不", "人",
            "都", "一", "个", "上", "也", "很", "到", "说", "要", "去",
            "你", "会", "着", "没有", "看", "好", "自己", "这"
        )

        return text.split(Regex("[\\s,，.。!！?？;；:：]"))
            .map { it.trim() }
            .filter { it.length >= 2 && it !in stopWords }
            .distinct()
    }
}

/**
 * 多轮搜索管理器
 */
class MultiRoundSearchManager(
    private val searchManager: SearchManager,
    private val analyzer: SearchAnalyzer = SearchAnalyzer(),
    private val maxRounds: Int = 3
) {

    data class SearchRound(
        val round: Int,
        val query: String,
        val results: List<SearchResult>,
        val analysis: SearchAnalyzer.AnalysisResult
    )

    /**
     * 执行多轮搜索
     */
    suspend fun executeMultiRoundSearch(
        initialQuery: String,
        userQuestion: String,
        serviceName: String? = null
    ): List<SearchRound> {
        val rounds = mutableListOf<SearchRound>()
        var currentQuery = initialQuery
        var currentRound = 1

        while (currentRound <= maxRounds) {
            // 执行搜索
            val results = searchManager.search(currentQuery, serviceName)

            // 分析结果
            val analysis = analyzer.analyzeResults(currentQuery, results, userQuestion)

            // 记录本轮
            rounds.add(SearchRound(currentRound, currentQuery, results, analysis))

            // 判断是否需要继续
            if (analysis.isSufficient || analysis.suggestedQuery == null) {
                break
            }

            // 准备下一轮
            currentQuery = analysis.suggestedQuery
            currentRound++

            // 避免重复查询
            if (rounds.any { it.query == currentQuery }) {
                break
            }
        }

        return rounds
    }
}
