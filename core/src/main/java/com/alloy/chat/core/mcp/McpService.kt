package com.alloy.chat.core.mcp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/**
 * MCP (Model Context Protocol) 服务
 */
interface McpService {
    suspend fun listTools(): List<McpTool>
    suspend fun callTool(name: String, arguments: JsonObject): McpResult
    suspend fun listResources(): List<McpResource>
    suspend fun readResource(uri: String): McpResourceContent
}

/**
 * MCP 工具定义
 */
@Serializable
data class McpTool(
    val name: String,
    val description: String,
    val inputSchema: JsonObject
)

/**
 * MCP 资源
 */
@Serializable
data class McpResource(
    val uri: String,
    val name: String,
    val description: String? = null,
    val mimeType: String? = null
)

/**
 * MCP 资源内容
 */
@Serializable
data class McpResourceContent(
    val uri: String,
    val mimeType: String,
    val text: String? = null,
    val blob: String? = null // Base64 编码
)

/**
 * MCP 调用结果
 */
@Serializable
data class McpResult(
    val content: List<McpContent>,
    val isError: Boolean = false
)

@Serializable
data class McpContent(
    val type: String, // "text" | "image" | "resource"
    val text: String? = null,
    val data: String? = null,
    val mimeType: String? = null
)

/**
 * MCP 服务器配置
 */
@Serializable
data class McpServerConfig(
    val name: String,
    val command: String,
    val args: List<String> = emptyList(),
    val env: Map<String, String> = emptyMap(),
    val enabled: Boolean = true
)

/**
 * MCP 管理器
 */
class McpManager {

    private val servers = mutableMapOf<String, McpService>()
    private val configs = mutableMapOf<String, McpServerConfig>()

    /**
     * 注册 MCP 服务
     */
    fun registerServer(name: String, service: McpService, config: McpServerConfig) {
        servers[name] = service
        configs[name] = config
    }

    /**
     * 移除服务
     */
    fun unregisterServer(name: String) {
        servers.remove(name)
        configs.remove(name)
    }

    /**
     * 获取服务
     */
    fun getServer(name: String): McpService? {
        return servers[name]
    }

    /**
     * 获取所有服务
     */
    fun getAllServers(): Map<String, McpService> {
        return servers.toMap()
    }

    /**
     * 获取所有配置
     */
    fun getAllConfigs(): Map<String, McpServerConfig> {
        return configs.toMap()
    }

    /**
     * 列出所有工具
     */
    suspend fun listAllTools(): Map<String, List<McpTool>> {
        val result = mutableMapOf<String, List<McpTool>>()
        servers.forEach { (name, service) ->
            try {
                result[name] = service.listTools()
            } catch (e: Exception) {
                // 记录错误但继续
            }
        }
        return result
    }

    /**
     * 调用工具
     */
    suspend fun callTool(serverName: String, toolName: String, arguments: JsonObject): McpResult {
        val server = servers[serverName]
            ?: return McpResult(
                content = listOf(McpContent(type = "text", text = "Server not found: $serverName")),
                isError = true
            )

        return try {
            server.callTool(toolName, arguments)
        } catch (e: Exception) {
            McpResult(
                content = listOf(McpContent(type = "text", text = "Tool call failed: ${e.message}")),
                isError = true
            )
        }
    }

    /**
     * 列出所有资源
     */
    suspend fun listAllResources(): Map<String, List<McpResource>> {
        val result = mutableMapOf<String, List<McpResource>>()
        servers.forEach { (name, service) ->
            try {
                result[name] = service.listResources()
            } catch (e: Exception) {
                // 记录错误但继续
            }
        }
        return result
    }
}

/**
 * 示例：文件系统 MCP 服务
 */
class FileSystemMcpService : McpService {

    override suspend fun listTools(): List<McpTool> {
        return listOf(
            McpTool(
                name = "read_file",
                description = "读取文件内容",
                inputSchema = buildJsonObject {
                    put("type", "object")
                    putJsonObject("properties") {
                        putJsonObject("path") {
                            put("type", "string")
                            put("description", "文件路径")
                        }
                    }
                    putJsonArray("required") {
                        add("path")
                    }
                }
            ),
            McpTool(
                name = "list_directory",
                description = "列出目录内容",
                inputSchema = buildJsonObject {
                    put("type", "object")
                    putJsonObject("properties") {
                        putJsonObject("path") {
                            put("type", "string")
                            put("description", "目录路径")
                        }
                    }
                    putJsonArray("required") {
                        add("path")
                    }
                }
            )
        )
    }

    override suspend fun callTool(name: String, arguments: JsonObject): McpResult {
        return when (name) {
            "read_file" -> {
                val path = arguments["path"]?.jsonPrimitive?.content
                    ?: return McpResult(
                        content = listOf(McpContent(type = "text", text = "Missing path")),
                        isError = true
                    )

                try {
                    val content = java.io.File(path).readText()
                    McpResult(
                        content = listOf(McpContent(type = "text", text = content))
                    )
                } catch (e: Exception) {
                    McpResult(
                        content = listOf(McpContent(type = "text", text = "Failed to read file: ${e.message}")),
                        isError = true
                    )
                }
            }
            "list_directory" -> {
                val path = arguments["path"]?.jsonPrimitive?.content
                    ?: return McpResult(
                        content = listOf(McpContent(type = "text", text = "Missing path")),
                        isError = true
                    )

                try {
                    val files = java.io.File(path).listFiles()
                        ?.joinToString("\n") { it.name } ?: "Empty directory"
                    McpResult(
                        content = listOf(McpContent(type = "text", text = files))
                    )
                } catch (e: Exception) {
                    McpResult(
                        content = listOf(McpContent(type = "text", text = "Failed to list directory: ${e.message}")),
                        isError = true
                    )
                }
            }
            else -> McpResult(
                content = listOf(McpContent(type = "text", text = "Unknown tool: $name")),
                isError = true
            )
        }
    }

    override suspend fun listResources(): List<McpResource> {
        return emptyList()
    }

    override suspend fun readResource(uri: String): McpResourceContent {
        throw NotImplementedError("FileSystem MCP does not support resources")
    }
}
