package com.alloy.chat.core.tools

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/**
 * 工具定义
 */
@Serializable
data class ToolDefinition(
    val name: String,
    val description: String,
    val parameters: JsonObject,
    val function: suspend (JsonObject) -> ToolResult
) {
    // 注意：function 不参与序列化
}

/**
 * 工具调用
 */
@Serializable
data class ToolCall(
    val id: String,
    val name: String,
    val arguments: JsonObject
)

/**
 * 工具结果
 */
@Serializable
data class ToolResult(
    val success: Boolean,
    val data: JsonElement? = null,
    val error: String? = null
)

/**
 * 工具注册表
 */
class ToolRegistry {

    private val tools = mutableMapOf<String, ToolDefinition>()

    /**
     * 注册工具
     */
    fun register(tool: ToolDefinition) {
        tools[tool.name] = tool
    }

    /**
     * 注册多个工具
     */
    fun registerAll(vararg tools: ToolDefinition) {
        tools.forEach { register(it) }
    }

    /**
     * 获取工具
     */
    fun getTool(name: String): ToolDefinition? {
        return tools[name]
    }

    /**
     * 获取所有工具
     */
    fun getAllTools(): List<ToolDefinition> {
        return tools.values.toList()
    }

    /**
     * 执行工具调用
     */
    suspend fun execute(call: ToolCall): ToolResult {
        val tool = tools[call.name]
            ?: return ToolResult(
                success = false,
                error = "Tool '${call.name}' not found"
            )

        return try {
            tool.function(call.arguments)
        } catch (e: Exception) {
            ToolResult(
                success = false,
                error = "Tool execution failed: ${e.message}"
            )
        }
    }

    /**
     * 检查工具是否存在
     */
    fun hasTool(name: String): Boolean {
        return tools.containsKey(name)
    }

    /**
     * 移除工具
     */
    fun unregister(name: String) {
        tools.remove(name)
    }

    /**
     * 清空所有工具
     */
    fun clear() {
        tools.clear()
    }
}

/**
 * 内置工具
 */
object BuiltinTools {

    /**
     * 计算器工具
     */
    fun calculator(): ToolDefinition {
        return ToolDefinition(
            name = "calculator",
            description = "执行数学计算。支持基本算术运算。",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("expression") {
                        put("type", "string")
                        put("description", "数学表达式，例如：2 + 2, 10 * 5")
                    }
                }
                putJsonArray("required") {
                    add("expression")
                }
            },
            function = { args ->
                try {
                    val expression = args["expression"]?.jsonPrimitive?.content
                        ?: return@ToolDefinition ToolResult(false, error = "Missing expression")

                    // 简单的表达式计算（实际应用中应使用更安全的库）
                    val result = evaluateExpression(expression)

                    ToolResult(
                        success = true,
                        data = JsonPrimitive(result)
                    )
                } catch (e: Exception) {
                    ToolResult(success = false, error = "计算错误: ${e.message}")
                }
            }
        )
    }

    /**
     * 获取当前时间工具
     */
    fun getCurrentTime(): ToolDefinition {
        return ToolDefinition(
            name = "get_current_time",
            description = "获取当前日期和时间",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("format") {
                        put("type", "string")
                        put("description", "时间格式，如 'yyyy-MM-dd HH:mm:ss'")
                    }
                }
            },
            function = { args ->
                val format = args["format"]?.jsonPrimitive?.content ?: "yyyy-MM-dd HH:mm:ss"
                val formatter = java.text.SimpleDateFormat(format, java.util.Locale.getDefault())
                val time = formatter.format(java.util.Date())

                ToolResult(
                    success = true,
                    data = buildJsonObject {
                        put("time", time)
                        put("timestamp", System.currentTimeMillis())
                    }
                )
            }
        )
    }

    /**
     * 天气查询工具（模拟）
     */
    fun getWeather(): ToolDefinition {
        return ToolDefinition(
            name = "get_weather",
            description = "获取指定城市的天气信息",
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("city") {
                        put("type", "string")
                        put("description", "城市名称")
                    }
                }
                putJsonArray("required") {
                    add("city")
                }
            },
            function = { args ->
                val city = args["city"]?.jsonPrimitive?.content
                    ?: return@ToolDefinition ToolResult(false, error = "Missing city")

                // 模拟天气数据
                ToolResult(
                    success = true,
                    data = buildJsonObject {
                        put("city", city)
                        put("temperature", "${15 + (Math.random() * 15).toInt()}°C")
                        put("condition", listOf("晴", "多云", "阴", "小雨").random())
                        put("humidity", "${40 + (Math.random() * 40).toInt()}%")
                    }
                )
            }
        )
    }

    /**
     * 简单的表达式计算
     */
    private fun evaluateExpression(expr: String): Double {
        // 这是一个非常简化的实现，实际应用中应使用专业的表达式解析库
        val sanitized = expr.replace(" ", "")

        return when {
            "+" in sanitized -> {
                val parts = sanitized.split("+")
                parts.sumOf { it.toDouble() }
            }
            "-" in sanitized -> {
                val parts = sanitized.split("-")
                parts.first().toDouble() - parts.drop(1).sumOf { it.toDouble() }
            }
            "*" in sanitized -> {
                val parts = sanitized.split("*")
                parts.fold(1.0) { acc, s -> acc * s.toDouble() }
            }
            "/" in sanitized -> {
                val parts = sanitized.split("/")
                parts.drop(1).fold(parts.first().toDouble()) { acc, s -> acc / s.toDouble() }
            }
            else -> sanitized.toDouble()
        }
    }

    /**
     * 获取所有内置工具
     */
    fun getAllBuiltinTools(): List<ToolDefinition> {
        return listOf(
            calculator(),
            getCurrentTime(),
            getWeather()
        )
    }
}

/**
 * 工具调用管理器
 */
class ToolCallManager(
    private val registry: ToolRegistry = ToolRegistry()
) {

    init {
        // 注册内置工具
        registry.registerAll(*BuiltinTools.getAllBuiltinTools().toTypedArray())
    }

    /**
     * 执行工具调用
     */
    suspend fun executeToolCall(call: ToolCall): ToolResult {
        return registry.execute(call)
    }

    /**
     * 执行多个工具调用
     */
    suspend fun executeToolCalls(calls: List<ToolCall>): List<Pair<ToolCall, ToolResult>> {
        return calls.map { call ->
            call to executeToolCall(call)
        }
    }

    /**
     * 获取工具定义（用于发送给 AI）
     */
    fun getToolDefinitions(): List<Map<String, Any>> {
        return registry.getAllTools().map { tool ->
            mapOf(
                "type" to "function",
                "function" to mapOf(
                    "name" to tool.name,
                    "description" to tool.description,
                    "parameters" to tool.parameters
                )
            )
        }
    }

    /**
     * 注册自定义工具
     */
    fun registerTool(tool: ToolDefinition) {
        registry.register(tool)
    }
}
