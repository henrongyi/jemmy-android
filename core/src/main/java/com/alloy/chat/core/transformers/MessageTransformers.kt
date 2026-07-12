package com.alloy.chat.core.transformers

import com.alloy.chat.domain.model.Message

/**
 * 消息转换器接口
 * 用于在发送前或接收后对消息进行转换
 */
interface MessageTransformer {
    /**
     * 转换消息
     */
    suspend fun transform(message: Message): Message
}

/**
 * 输入消息转换器（发送给 AI 前）
 */
interface InputMessageTransformer : MessageTransformer

/**
 * 输出消息转换器（从 AI 接收后）
 */
interface OutputMessageTransformer : MessageTransformer {
    /**
     * 可视化转换（用于流式显示）
     */
    fun visualTransform(text: String): String = text

    /**
     * 生成完成后的最终处理
     */
    suspend fun onGenerationFinish(message: Message): Message = message
}

/**
 * 模板转换器
 * 支持 {{变量}} 替换
 */
class TemplateTransformer : InputMessageTransformer {

    override suspend fun transform(message: Message): Message {
        val variables = mapOf(
            "date" to getCurrentDate(),
            "time" to getCurrentTime(),
            "datetime" to getCurrentDateTime(),
            "year" to getCurrentYear(),
            "month" to getCurrentMonth(),
            "day" to getCurrentDay()
        )

        var content = message.content
        variables.forEach { (key, value) ->
            content = content.replace("{{$key}}", value)
            content = content.replace("{{{$key}}}", value) // 也支持三括号
        }

        return message.copy(content = content)
    }

    private fun getCurrentDate(): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        return format.format(java.util.Date())
    }

    private fun getCurrentTime(): String {
        val format = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        return format.format(java.util.Date())
    }

    private fun getCurrentDateTime(): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        return format.format(java.util.Date())
    }

    private fun getCurrentYear() = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR).toString()
    private fun getCurrentMonth() = (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1).toString()
    private fun getCurrentDay() = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH).toString()
}

/**
 * Think 标签转换器
 * 提取 <think>...</think> 标签内容作为推理过程
 */
class ThinkTagTransformer : OutputMessageTransformer {

    override suspend fun transform(message: Message): Message {
        val content = message.content
        val thinkRegex = "<think>(.*?)</think>".toRegex(RegexOption.DOT_MATCHES_ALL)

        val thoughts = mutableListOf<String>()
        var cleanContent = content

        thinkRegex.findAll(content).forEach { match ->
            thoughts.add(match.groupValues[1].trim())
            cleanContent = cleanContent.replace(match.value, "")
        }

        return if (thoughts.isNotEmpty()) {
            message.copy(
                content = cleanContent.trim(),
                metadata = message.metadata + mapOf(
                    "thoughts" to thoughts,
                    "hasThinking" to true
                )
            )
        } else {
            message
        }
    }

    override fun visualTransform(text: String): String {
        // 在流式显示时隐藏 think 标签
        return text.replace("<think>.*?</think>".toRegex(RegexOption.DOT_MATCHES_ALL), "")
    }
}

/**
 * 正则表达式输出转换器
 * 根据配置的正则表达式替换输出内容
 */
class RegexOutputTransformer(
    private val patterns: List<Pair<Regex, String>>
) : OutputMessageTransformer {

    constructor(vararg patterns: Pair<String, String>) : this(
        patterns.map { (pattern, replacement) ->
            pattern.toRegex() to replacement
        }
    )

    override suspend fun transform(message: Message): Message {
        var content = message.content
        patterns.forEach { (regex, replacement) ->
            content = regex.replace(content, replacement)
        }
        return message.copy(content = content)
    }

    override fun visualTransform(text: String): String {
        var result = text
        patterns.forEach { (regex, replacement) ->
            result = regex.replace(result, replacement)
        }
        return result
    }
}

/**
 * 占位符转换器
 * 替换特殊占位符
 */
class PlaceholderTransformer : InputMessageTransformer {

    override suspend fun transform(message: Message): Message {
        var content = message.content

        // 系统信息占位符
        content = content.replace("[TIME]", getCurrentTime())
        content = content.replace("[DATE]", getCurrentDate())
        content = content.replace("[DATETIME]", getCurrentDateTime())

        // 用户信息占位符（如果有的话）
        // content = content.replace("[USERNAME]", getUserName())

        return message.copy(content = content)
    }

    private fun getCurrentTime(): String {
        val format = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
        return format.format(java.util.Date())
    }

    private fun getCurrentDate(): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        return format.format(java.util.Date())
    }

    private fun getCurrentDateTime(): String {
        val format = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
        return format.format(java.util.Date())
    }
}

/**
 * 转换器链
 * 按顺序执行多个转换器
 */
class TransformerChain(
    private val transformers: List<MessageTransformer>
) : MessageTransformer {

    override suspend fun transform(message: Message): Message {
        var result = message
        transformers.forEach { transformer ->
            result = transformer.transform(result)
        }
        return result
    }

    companion object {
        fun input(vararg transformers: InputMessageTransformer): TransformerChain {
            return TransformerChain(transformers.toList())
        }

        fun output(vararg transformers: OutputMessageTransformer): TransformerChain {
            return TransformerChain(transformers.toList())
        }
    }
}

/**
 * 转换器管理器
 */
class TransformerManager {

    private val inputTransformers = mutableListOf<InputMessageTransformer>()
    private val outputTransformers = mutableListOf<OutputMessageTransformer>()

    /**
     * 添加输入转换器
     */
    fun addInputTransformer(transformer: InputMessageTransformer) {
        inputTransformers.add(transformer)
    }

    /**
     * 添加输出转换器
     */
    fun addOutputTransformer(transformer: OutputMessageTransformer) {
        outputTransformers.add(transformer)
    }

    /**
     * 转换输入消息
     */
    suspend fun transformInput(message: Message): Message {
        var result = message
        inputTransformers.forEach { transformer ->
            result = transformer.transform(result)
        }
        return result
    }

    /**
     * 转换输出消息
     */
    suspend fun transformOutput(message: Message): Message {
        var result = message
        outputTransformers.forEach { transformer ->
            result = transformer.transform(result)
        }
        return result
    }

    /**
     * 可视化转换（流式显示）
     */
    fun visualTransform(text: String): String {
        var result = text
        outputTransformers.forEach { transformer ->
            result = transformer.visualTransform(result)
        }
        return result
    }

    /**
     * 清空所有转换器
     */
    fun clear() {
        inputTransformers.clear()
        outputTransformers.clear()
    }

    /**
     * 获取默认转换器集合
     */
    companion object {
        fun createDefault(): TransformerManager {
            return TransformerManager().apply {
                // 输入转换器
                addInputTransformer(TemplateTransformer())
                addInputTransformer(PlaceholderTransformer())

                // 输出转换器
                addOutputTransformer(ThinkTagTransformer())
            }
        }
    }
}
