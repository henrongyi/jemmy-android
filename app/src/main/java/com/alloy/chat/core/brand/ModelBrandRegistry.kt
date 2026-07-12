package com.alloy.chat.core.brand

import androidx.compose.ui.graphics.Color
import com.alloy.chat.R

object ModelBrandRegistry {
    val unknown = ModelBrand("unknown", "Unknown", "?", Color(0xFF636366), emptyList(), null)

    private val brands = listOf(
        // === 国际主流 ===
        ModelBrand("openai", "OpenAI", "OpenAI", Color(0xFF10A37F),
            listOf("gpt", "o1", "o3", "o4", "chatgpt", "dall-e", "tts", "whisper", "openai"), R.drawable.ic_brand_openai),
        ModelBrand("anthropic", "Anthropic", "Anthropic", Color(0xFFD97757),
            listOf("claude", "anthropic"), R.drawable.ic_brand_anthropic),
        ModelBrand("deepseek", "DeepSeek", "DS", Color(0xFF4D6BFE),
            listOf("deepseek"), R.drawable.ic_brand_deepseek),
        ModelBrand("google", "Google", "Google", Color(0xFF4285F4),
            listOf("gemini", "google"), R.drawable.ic_brand_google),
        ModelBrand("meta", "Meta", "Meta", Color(0xFF0467DF),
            listOf("llama", "meta"), R.drawable.ic_brand_meta),
        ModelBrand("mistralai", "Mistral", "Mistral", Color(0xFFFF7000),
            listOf("mistral", "mistralai"), R.drawable.ic_brand_mistralai),
        ModelBrand("nvidia", "NVIDIA", "NVIDIA", Color(0xFF76B900),
            listOf("nemotron", "nvidia"), R.drawable.ic_brand_nvidia),
        ModelBrand("microsoft", "Microsoft", "Phi", Color(0xFF0078D4),
            listOf("phi", "microsoft", "wizardlm"), R.drawable.ic_brand_microsoft),
        ModelBrand("perplexity", "Perplexity", "Perplexity", Color(0xFF1DB954),
            listOf("sonar", "perplexity"), R.drawable.ic_brand_perplexity),
        ModelBrand("cohere", "Cohere", "Cohere", Color(0xFFFF8C00),
            listOf("command", "cohere"), null),
        ModelBrand("ai21", "AI21", "AI21", Color(0xFF7C3AED),
            listOf("jamba", "j2", "ai21"), null),
        ModelBrand("x-ai", "Grok", "Grok", Color(0xFF000000),
            listOf("grok", "x-ai", "xai"), R.drawable.ic_brand_x),
        ModelBrand("amazon", "Amazon", "Amazon", Color(0xFFFF9900),
            listOf("nova", "amazon"), R.drawable.ic_brand_amazon),
        ModelBrand("apple", "Apple", "Apple", Color(0xFF555555),
            listOf("apple"), R.drawable.ic_brand_apple),
        ModelBrand("poolside", "Poolside", "Poolside", Color(0xFF6B4CFF),
            listOf("poolside", "laguna"), null),
        ModelBrand("writer", "Writer", "Writer", Color(0xFF2D2D2D),
            listOf("palmyra", "writer"), null),
        ModelBrand("inflection", "Inflection", "Inflection", Color(0xFFFF6B6B),
            listOf("inflection"), null),
        ModelBrand("rekaai", "Reka", "Reka", Color(0xFF9333EA),
            listOf("reka", "rekaai"), null),
        ModelBrand("upstage", "Upstage", "Upstage", Color(0xFF2563EB),
            listOf("upstage", "solar"), null),
        ModelBrand("nousresearch", "Nous", "Nous", Color(0xFF10B981),
            listOf("nous", "nousresearch", "hermes"), null),
        ModelBrand("sao10k", "Sao10K", "Sao10K", Color(0xFFF59E0B),
            listOf("sao10k", "hanami", "euryale"), null),
        ModelBrand("gryphe", "Gryphe", "Gryphe", Color(0xFF8B5CF6),
            listOf("gryphe", "mythomax"), null),
        ModelBrand("thedrummer", "TheDrummer", "Drummer", Color(0xFFEC4899),
            listOf("thedrummer", "cydonia", "skyfall"), null),
        ModelBrand("undi95", "Undi95", "Undi95", Color(0xFF14B8A6),
            listOf("undi95", "remm", "slerp"), null),
        ModelBrand("alpindale", "AlpinDale", "AlpinDale", Color(0xFF3B82F6),
            listOf("alpindale", "goliath"), null),
        ModelBrand("alfredpros", "AlfredPros", "AlfredPros", Color(0xFFF97316),
            listOf("alfredpros"), null),
        ModelBrand("arcee-ai", "Arcee", "Arcee", Color(0xFF6366F1),
            listOf("arcee", "arcee-ai", "trinity"), null),
        ModelBrand("deepcogito", "Deep Cogito", "Cogito", Color(0xFF0EA5E9),
            listOf("deepcogito", "cogito"), null),
        ModelBrand("essentialai", "EssentialAI", "Essential", Color(0xFF84CC16),
            listOf("essentialai", "rnj"), null),
        ModelBrand("inception", "Inception", "Inception", Color(0xFFA855F7),
            listOf("inception", "mercury"), null),
        ModelBrand("inclusionai", "InclusionAI", "Inclusion", Color(0xFFE11D48),
            listOf("inclusionai", "ling"), null),
        ModelBrand("kwaipilot", "Kwaipilot", "Kwaipilot", Color(0xFFF43F5E),
            listOf("kwaipilot", "kat"), null),
        ModelBrand("liquid", "Liquid", "Liquid", Color(0xFF06B6D4),
            listOf("liquid", "lfm"), null),
        ModelBrand("mancer", "Mancer", "Mancer", Color(0xFF8B5CF6),
            listOf("mancer", "weaver"), null),
        ModelBrand("morph", "Morph", "Morph", Color(0xFF10B981),
            listOf("morph"), null),
        ModelBrand("nex-agi", "Nex AGI", "Nex", Color(0xFF3B82F6),
            listOf("nex-agi", "nex"), null),
        ModelBrand("prime-intellect", "Prime Intellect", "Prime", Color(0xFFF59E0B),
            listOf("prime-intellect", "intellect"), null),
        ModelBrand("relace", "Relace", "Relace", Color(0xFFEF4444),
            listOf("relace"), null),
        ModelBrand("switchpoint", "Switchpoint", "Switch", Color(0xFF14B8A6),
            listOf("switchpoint"), null),
        ModelBrand("tngtech", "TNG Tech", "TNG", Color(0xFF6366F1),
            listOf("tngtech", "chimera"), null),
        ModelBrand("aion-labs", "Aion Labs", "Aion", Color(0xFF8B5CF6),
            listOf("aion-labs", "aion"), null),
        ModelBrand("cognitivecomputations", "CogComp", "CogComp", Color(0xFF10B981),
            listOf("cognitivecomputations", "dolphin"), null),
        ModelBrand("anthracite-org", "Anthracite", "Anthracite", Color(0xFF374151),
            listOf("anthracite", "magnum"), null),
        ModelBrand("ibm-granite", "IBM", "IBM", Color(0xFF054ADA),
            listOf("ibm", "granite"), null),
        ModelBrand("openrouter", "OpenRouter", "Router", Color(0xFF7C3AED),
            listOf("openrouter", "owl", "pareto"), R.drawable.ic_brand_openrouter),
        ModelBrand("allenai", "AllenAI", "AllenAI", Color(0xFF2563EB),
            listOf("allenai", "olmo"), null),

        // === 中国厂商 ===
        ModelBrand("alibaba", "通义千问", "Qwen", Color(0xFF615CED),
            listOf("qwen", "tongyi", "alibaba"), R.drawable.ic_brand_alibabacloud),
        ModelBrand("moonshotai", "月之暗面", "Kimi", Color(0xFF7B61FF),
            listOf("moonshot", "kimi", "moonshotai"), R.drawable.ic_brand_moonshotai),
        ModelBrand("zhipu", "智谱", "GLM", Color(0xFF3B5AFE),
            listOf("glm", "chatglm", "zhipu", "z-ai"), null),
        ModelBrand("baichuan", "百川", "Baichuan", Color(0xFFF56535),
            listOf("baichuan"), null),
        ModelBrand("lingyi", "零一万物", "Yi", Color(0xFF6366F1),
            listOf("yi", "lingyi"), null),
        ModelBrand("stepfun", "阶跃星辰", "Step", Color(0xFF2563EB),
            listOf("step", "stepfun"), null),
        ModelBrand("minimax", "MiniMax", "MiniMax", Color(0xFF1A73E8),
            listOf("minimax"), null),
        ModelBrand("internlm", "书生", "InternLM", Color(0xFF3B82F6),
            listOf("internlm"), null),
        ModelBrand("xunfei", "讯飞", "Spark", Color(0xFFFF6B00),
            listOf("spark", "xunfei"), null),
        ModelBrand("tencent", "腾讯", "Hunyuan", Color(0xFF0052D9),
            listOf("hunyuan", "tencent", "hy"), R.drawable.ic_brand_wechat),
        ModelBrand("baidu", "百度", "ERNIE", Color(0xFF2932E1),
            listOf("ernie", "baidu", "qianfan"), R.drawable.ic_brand_baidu),
        ModelBrand("sensetime", "商汤", "SenseChat", Color(0xFF1E88E5),
            listOf("sensechat", "sensetime"), null),
        ModelBrand("bytedance", "字节", "ByteDance", Color(0xFF3C8CFF),
            listOf("bytedance", "seed", "ui-tars"), R.drawable.ic_brand_bytedance),
        ModelBrand("xiaomi", "小米", "Mi", Color(0xFFFF6900),
            listOf("xiaomi", "mimo"), R.drawable.ic_brand_xiaomi),
        ModelBrand("huawei", "华为", "Huawei", Color(0xFFFF0000),
            listOf("huawei", "pangu"), R.drawable.ic_brand_huawei),

        // === 其他 ===
        ModelBrand("ollama", "Ollama", "Ollama", Color(0xFF111111),
            listOf("ollama"), R.drawable.ic_brand_ollama)
    )

    private val brandMap = brands.associateBy { it.brandId }

    /**
     * 解析品牌：优先匹配 ownedBy，其次匹配 modelId + provider 中的关键词
     * OpenRouter 的 provider ID（如 "x-ai"）也会被直接匹配
     */
    fun resolve(modelId: String, ownedBy: String? = null, provider: String = ""): ModelBrand {
        val haystack = (modelId + " " + (ownedBy ?: "") + " " + provider).lowercase()

        // 1. 优先精确匹配 ownedBy
        if (!ownedBy.isNullOrBlank()) {
            val lowerOwned = ownedBy.lowercase()
            // 直接匹配 brandId
            brandMap[lowerOwned]?.let { return it }
            // 匹配关键词
            brands.find { lowerOwned in it.keywords }?.let { return it }
        }

        // 2. 匹配 provider（如 OpenRouter 的 provider ID）
        if (provider.isNotBlank()) {
            val lowerProvider = provider.lowercase()
            brandMap[lowerProvider]?.let { return it }
            brands.find { lowerProvider in it.keywords }?.let { return it }
        }

        // 3. 关键词匹配 modelId
        val byKeyword = brands.find { brand -> brand.keywords.any { it in haystack } }
        return byKeyword ?: customBrand(provider)
    }

    fun getBrand(brandId: String): ModelBrand = brandMap[brandId] ?: customBrand(brandId)

    private fun customBrand(provider: String): ModelBrand {
        val raw = provider
            .removePrefix("CUSTOM_")
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        if (raw.isBlank() || raw.equals("unknown", ignoreCase = true)) return unknown
        val name = raw.split(Regex("\\s+"))
            .joinToString(" ") { it.replaceFirstChar { ch -> ch.uppercaseChar() } }
        val palette = listOf(
            Color(0xFF0A84FF),
            Color(0xFF34C759),
            Color(0xFFFF9F0A),
            Color(0xFFFF3B30),
            Color(0xFF5E5CE6),
            Color(0xFF00A7B5)
        )
        val color = palette[(raw.hashCode() and Int.MAX_VALUE) % palette.size]
        return ModelBrand(
            brandId = "custom-${raw.lowercase()}",
            displayName = name.ifBlank { raw },
            shortName = raw.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
            color = color,
            keywords = emptyList(),
            iconResId = null
        )
    }
}
