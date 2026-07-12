package com.alloy.chat.ai.providers

import com.alloy.chat.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OpenAiCompatibleProvider @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json
) : LlmProvider {
    private data class ToolDelta(
        val index: Int,
        var id: String = "",
        var name: String = "",
        var arguments: StringBuilder = StringBuilder()
    )

    override suspend fun fetchModels(apiKey: String, baseUrl: String): Result<List<ModelEntry>> =
        withContext(Dispatchers.IO) {
            if (baseUrl.isBlank()) {
                return@withContext Result.failure(java.io.IOException("请先配置 API Base URL"))
            }
            runCatching {
                val normalizedBase = baseUrl.trimEnd('/')
                val endpoints = modelEndpoints(normalizedBase)

                var lastError: String = "模型接口无响应"
                for (url in endpoints) {
                    val reqBuilder = Request.Builder().url(url)
                    if (apiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $apiKey")
                    if (normalizedBase.contains("openrouter.ai")) {
                        reqBuilder.header("HTTP-Referer", "https://alloy.local")
                        reqBuilder.header("X-Title", "基米说")
                    }
                    val response = client.newCall(reqBuilder.build()).execute()
                    val body = response.body?.string() ?: ""
                    if (!response.isSuccessful) {
                        lastError = "HTTP ${response.code}: ${body.take(160)}"
                        continue
                    }

                    val element = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: continue
                    val array = when {
                        element is JsonArray -> element
                        element is JsonObject -> {
                            element["data"]?.jsonArray
                                ?: element["models"]?.jsonArray
                                ?: element["list"]?.jsonArray
                                ?: element["items"]?.jsonArray
                        }
                        else -> null
                    } ?: continue

                    val models = array.mapNotNull { item ->
                        if (item !is JsonObject) return@mapNotNull null
                        val id = item["id"]?.jsonPrimitive?.content
                            ?: item["model"]?.jsonPrimitive?.content
                            ?: item["name"]?.jsonPrimitive?.content
                            ?: item["slug"]?.jsonPrimitive?.content
                            ?: return@mapNotNull null
                        val ownedBy = item["owned_by"]?.jsonPrimitive?.content
                            ?: item["ownedBy"]?.jsonPrimitive?.content
                            ?: item["provider"]?.jsonPrimitive?.content
                            ?: item["organization"]?.jsonPrimitive?.content
                            ?: ""
                        ModelEntry(id = id, owned_by = ownedBy)
                    }
                    if (models.isNotEmpty()) return@runCatching models
                }
                throw java.io.IOException(lastError)
            }
        }

    override suspend fun chat(request: ChatRequest, apiKey: String, baseUrl: String): Result<ChatResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                var lastErr = "对话请求失败"
                for (url in completionEndpoints(baseUrl)) {
                    val reqBuilder = Request.Builder()
                        .url(url)
                        .header("Content-Type", "application/json")
                    if (apiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $apiKey")
                    applyProviderHeaders(reqBuilder, baseUrl)
                    val req = reqBuilder
                        .post(buildRequestJson(request.copy(stream = false)).toRequestBody(JSON))
                        .build()
                    val response = client.newCall(req).execute()
                    if (!response.isSuccessful) {
                        lastErr = "HTTP ${response.code}: ${response.body?.string()?.take(180) ?: ""}"
                        continue
                    }
                    val body = response.body?.string() ?: ""
                    return@runCatching json.decodeFromString(body)
                }
                throw java.io.IOException(lastErr)
            }
    }

    override fun chatStream(request: ChatRequest, apiKey: String, baseUrl: String): Flow<StreamEvent> = callbackFlow {
        val endpoints = completionEndpoints(baseUrl)
        var activeCall: Call? = null

        fun enqueueResponsesNonStream(lastError: String? = null, lastCode: Int? = null) {
            val responseEndpoints = responsesEndpoints(baseUrl)
            fun tryEndpoint(
                index: Int,
                compact: Boolean = false,
                carriedError: String? = lastError,
                carriedCode: Int? = lastCode
            ) {
                if (index !in responseEndpoints.indices) {
                    if (!compact) {
                        tryEndpoint(0, compact = true, carriedError = carriedError, carriedCode = carriedCode)
                        return
                    }
                    trySend(StreamEvent.Error(carriedError ?: "对话请求失败", carriedCode))
                    close()
                    return
                }
                val requestBody = buildResponsesRequestJson(request.copy(stream = false), compact = compact).toRequestBody(JSON)
                val requestBuilder = Request.Builder()
                    .url(responseEndpoints[index])
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json,text/event-stream")
                if (apiKey.isNotBlank()) requestBuilder.header("Authorization", "Bearer $apiKey")
                applyProviderHeaders(requestBuilder, baseUrl)
                val call = client.newCall(requestBuilder.post(requestBody).build())
                activeCall = call
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: java.io.IOException) {
                        if (call.isCanceled()) {
                            close()
                            return
                        }
                        tryEndpoint(index + 1, compact, humanNetworkError(e), null)
                    }

                    override fun onResponse(call: Call, response: okhttp3.Response) {
                        if (call.isCanceled()) {
                            response.close()
                            close()
                            return
                        }
                        response.use {
                            if (!it.isSuccessful) {
                                val body = it.body?.string().orEmpty()
                                val (msg, code) = parseApiError(body, it.code)
                                tryEndpoint(index + 1, compact, msg, code)
                                return
                            }
                            val bodyString = it.body?.string().orEmpty()
                            val extracted = extractResponsePayload(bodyString)
                            if (extracted.text.isNotBlank() || extracted.toolCalls.isNotEmpty()) {
                                if (extracted.text.isNotBlank()) trySend(StreamEvent.Token(extracted.text))
                                extracted.toolCalls.forEach { trySend(StreamEvent.ToolCall(it)) }
                                trySend(StreamEvent.Done())
                                close()
                            } else {
                                if (index + 1 < responseEndpoints.size) {
                                    tryEndpoint(index + 1, compact, carriedError, carriedCode)
                                } else if (!compact) {
                                    tryEndpoint(0, compact = true, carriedError = carriedError, carriedCode = carriedCode)
                                } else {
                                    trySend(StreamEvent.Error(carriedError ?: "对话请求失败", carriedCode))
                                    close()
                                }
                            }
                        }
                    }
                })
            }
            tryEndpoint(0)
        }

        fun enqueueNonStream(lastError: String? = null, lastCode: Int? = null) {
            fun tryEndpoint(
                index: Int,
                compact: Boolean = false,
                carriedError: String? = lastError,
                carriedCode: Int? = lastCode
            ) {
                if (index !in endpoints.indices) {
                    if (!compact) {
                        tryEndpoint(0, compact = true, carriedError = carriedError, carriedCode = carriedCode)
                        return
                    }
                    enqueueResponsesNonStream(carriedError, carriedCode)
                    return
                }
                val requestBody = buildRequestJson(request.copy(stream = false), compact = compact).toRequestBody(JSON)
                val requestBuilder = Request.Builder()
                    .url(endpoints[index])
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                if (apiKey.isNotBlank()) requestBuilder.header("Authorization", "Bearer $apiKey")
                applyProviderHeaders(requestBuilder, baseUrl)
                val call = client.newCall(requestBuilder.post(requestBody).build())
                activeCall = call
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: java.io.IOException) {
                        if (call.isCanceled()) {
                            close()
                            return
                        }
                        tryEndpoint(index + 1, compact, humanNetworkError(e), null)
                    }

                    override fun onResponse(call: Call, response: okhttp3.Response) {
                        if (call.isCanceled()) {
                            response.close()
                            close()
                            return
                        }
                        response.use {
                            if (!it.isSuccessful) {
                                val body = it.body?.string().orEmpty()
                                val (msg, code) = parseApiError(body, it.code)
                                tryEndpoint(index + 1, compact, msg, code)
                                return
                            }
                            val bodyString = it.body?.string().orEmpty()
                            val extracted = extractResponsePayload(bodyString)
                            if (extracted.text.isNotBlank() || extracted.toolCalls.isNotEmpty()) {
                                if (extracted.text.isNotBlank()) trySend(StreamEvent.Token(extracted.text))
                                extracted.toolCalls.forEach { trySend(StreamEvent.ToolCall(it)) }
                                trySend(StreamEvent.Done())
                                close()
                            } else {
                                if (index + 1 < endpoints.size) {
                                    tryEndpoint(index + 1, compact, carriedError, carriedCode)
                                } else if (!compact) {
                                    tryEndpoint(0, compact = true, carriedError = carriedError, carriedCode = carriedCode)
                                } else {
                                    enqueueResponsesNonStream(carriedError, carriedCode)
                                }
                            }
                        }
                    }
                })
            }
            tryEndpoint(0)
        }

        fun enqueueEndpoint(index: Int, lastError: String? = null, compact: Boolean = false) {
            if (index !in endpoints.indices) {
                if (!compact) {
                    enqueueEndpoint(0, lastError, compact = true)
                } else {
                    enqueueNonStream(lastError)
                }
                return
            }

            val requestBody = buildRequestJson(request.copy(stream = true), compact = compact).toRequestBody(JSON)
            val requestBuilder = Request.Builder()
                .url(endpoints[index])
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
            if (apiKey.isNotBlank()) requestBuilder.header("Authorization", "Bearer $apiKey")
            applyProviderHeaders(requestBuilder, baseUrl)
            val call = client.newCall(requestBuilder.post(requestBody).build())
            activeCall = call
            call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                if (call.isCanceled()) {
                    close()
                    return
                }
                enqueueEndpoint(index + 1, humanNetworkError(e), compact)
            }

            override fun onResponse(call: Call, response: okhttp3.Response) {
                if (call.isCanceled()) {
                    response.close()
                    close()
                    return
                }
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string() ?: "未知错误"
                    response.body?.close()
                    val (msg, code) = parseApiError(errorBody, response.code)
                    if (index + 1 < endpoints.size) {
                        enqueueEndpoint(index + 1, msg, compact)
                    } else {
                        if (!compact) enqueueEndpoint(0, msg, compact = true) else enqueueNonStream(msg, code)
                    }
                    return
                }

                val body = response.body
                if (body == null) {
                    trySend(StreamEvent.Error("空响应体"))
                    close()
                    return
                }

                var closeChannelWhenDone = true
                try {
                    val contentType = body.contentType()
                    val isSse = contentType?.let {
                        it.type == "text" && it.subtype == "event-stream"
                    } ?: false

                    if (!isSse) {
                        // 非 SSE 回退：尝试解析为普通 JSON 或 NDJSON
                        val bodyString = body.string()
                        val extracted = extractResponsePayload(bodyString)
                        if (extracted.text.isNotEmpty() || extracted.toolCalls.isNotEmpty()) {
                            if (extracted.text.isNotEmpty()) trySend(StreamEvent.Token(extracted.text))
                            extracted.toolCalls.forEach { trySend(StreamEvent.ToolCall(it)) }
                            trySend(StreamEvent.Done())
                            close()
                            return
                        } else {
                            // NDJSON 回退
                            var emittedAny = false
                            val toolDeltas = linkedMapOf<Int, ToolDelta>()
                            bodyString.lineSequence().forEach { line ->
                                val cleaned = line.trim().removePrefix("data:").trim()
                                if (cleaned.isNotBlank()) {
                                    processSseData(cleaned, toolDeltas)?.let { event ->
                                        trySend(event)
                                        if (event is StreamEvent.Token || event is StreamEvent.Thought || event is StreamEvent.ToolCall) emittedAny = true
                                    }
                                }
                            }
                            if (emittedAny) {
                                pendingToolCalls(toolDeltas).forEach { trySend(it) }
                                trySend(StreamEvent.Done())
                                close()
                            } else {
                                closeChannelWhenDone = false
                                if (index + 1 < endpoints.size) {
                                    enqueueEndpoint(index + 1, lastError, compact)
                                } else if (!compact) {
                                    enqueueEndpoint(0, lastError, compact = true)
                                } else {
                                    enqueueNonStream(lastError)
                                }
                            }
                        }
                        return
                    }

                    val stream = body.byteStream()
                    val reader = BufferedReader(InputStreamReader(stream))
                    var dataLine: String? = null
                    var done = false
                    var emittedAny = false
                    val toolDeltas = linkedMapOf<Int, ToolDelta>()
                    var line = reader.readLine()

                    while (!done && line != null) {
                        val trimmed = line.trim()
                        when {
                            trimmed.isEmpty() -> {
                                dataLine?.let { data ->
                                    processSseData(data, toolDeltas)?.let { event ->
                                        when (event) {
                                            is StreamEvent.Token, is StreamEvent.Thought, is StreamEvent.ToolCall -> {
                                                emittedAny = true
                                                trySend(event)
                                            }
                                            is StreamEvent.Done -> {
                                                if (emittedAny) {
                                                    trySend(event)
                                                    done = true
                                                } else {
                                                    done = true
                                                }
                                            }
                                            is StreamEvent.Error -> {
                                                trySend(event)
                                                done = true
                                            }
                                        }
                                    }
                                }
                                dataLine = null
                            }
                            trimmed.startsWith("data:") -> {
                                val chunk = trimmed.removePrefix("data:").trimStart()
                                if (dataLine == null) dataLine = chunk else dataLine += "\n" + chunk
                            }
                            trimmed.startsWith("event:") -> { /* event type stored for Anthropic use, skipped for OpenAI */ }
                            trimmed.startsWith(":") -> { /* SSE comment */ }
                            else -> {
                                // 兼容 NDJSON 或某些非标准 SSE 实现
                                if (trimmed.isNotBlank()) {
                                    processSseData(trimmed, toolDeltas)?.let { event ->
                                        when (event) {
                                            is StreamEvent.Token, is StreamEvent.Thought, is StreamEvent.ToolCall -> {
                                                emittedAny = true
                                                trySend(event)
                                            }
                                            is StreamEvent.Done -> {
                                                if (emittedAny) {
                                                    trySend(event)
                                                    done = true
                                                } else {
                                                    done = true
                                                }
                                            }
                                            is StreamEvent.Error -> {
                                                trySend(event)
                                                done = true
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                    dataLine?.let { data ->
                        processSseData(data, toolDeltas)?.let { event ->
                            when (event) {
                                is StreamEvent.Token, is StreamEvent.Thought, is StreamEvent.ToolCall -> {
                                    emittedAny = true
                                    trySend(event)
                                }
                                is StreamEvent.Done -> {
                                    if (emittedAny) {
                                        trySend(event)
                                        done = true
                                    } else {
                                        done = true
                                    }
                                }
                                is StreamEvent.Error -> {
                                    trySend(event)
                                    done = true
                                }
                            }
                        }
                    }
                    if (emittedAny) {
                        pendingToolCalls(toolDeltas).forEach { trySend(it) }
                        if (!done) trySend(StreamEvent.Done())
                    } else {
                        closeChannelWhenDone = false
                        if (index + 1 < endpoints.size) {
                            enqueueEndpoint(index + 1, lastError, compact)
                            return
                        } else if (!compact) {
                            enqueueEndpoint(0, lastError, compact = true)
                            return
                        } else {
                            enqueueNonStream(lastError)
                            return
                        }
                    }
                } catch (e: Exception) {
                    trySend(StreamEvent.Error("Stream error: ${e.localizedMessage}"))
                } finally {
                    response.close()
                    if (closeChannelWhenDone) close()
                }
            }
        })
        }

        if (request.tools.isNotEmpty() && !request.stream) {
            enqueueNonStream()
        } else {
            enqueueEndpoint(0)
        }
        awaitClose { activeCall?.cancel() }
    }.flowOn(Dispatchers.IO)

    override suspend fun testConnection(apiKey: String, baseUrl: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            if (baseUrl.isBlank()) {
                return@withContext Result.failure(java.io.IOException("请先配置 API Base URL"))
            }
            runCatching {
                val normalizedBase = baseUrl.trimEnd('/')
                val endpoints = modelEndpoints(normalizedBase)
                var ok = false
                var reason = "未能访问模型接口"
                for (url in endpoints) {
                    val reqBuilder = Request.Builder().url(url)
                    if (apiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $apiKey")
                    if (normalizedBase.contains("openrouter.ai")) {
                        reqBuilder.header("HTTP-Referer", "https://alloy.local")
                        reqBuilder.header("X-Title", "基米说")
                    }
                    val response = client.newCall(reqBuilder.build()).execute()
                    if (response.isSuccessful) {
                        ok = true
                        break
                    }
                    reason = "HTTP ${response.code}: ${response.body?.string()?.take(160) ?: ""}"
                }
                if (!ok) throw java.io.IOException(reason)
                true
            }
        }

    private fun buildRequestJson(request: ChatRequest, compact: Boolean = false): String {
        return buildJsonObject {
            put("model", request.model)
            if (request.stream || !compact) put("stream", request.stream)
            if (!compact) {
                put("temperature", request.temperature)
                request.system?.let { put("system", it) }
                request.include_reasoning?.let { put("include_reasoning", it) }
                request.reasoning_effort?.takeIf { it != "auto" }?.let { effort ->
                    put("reasoning_effort", effort)
                    putJsonObject("reasoning") {
                        put("effort", effort)
                    }
                }
            }
            if (request.tools.isNotEmpty()) {
                put("tools", json.encodeToJsonElement(request.tools))
                request.tool_choice?.let { put("tool_choice", it) }
            }
            putJsonArray("messages") {
                for (msg in request.messages) {
                    addJsonObject {
                        put("role", msg.role)
                        msg.name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
                        msg.toolCallId?.takeIf { it.isNotBlank() }?.let { put("tool_call_id", it) }
                        if (msg.toolCalls.isNotEmpty()) {
                            put("tool_calls", json.encodeToJsonElement(msg.toolCalls))
                        }
                        if (msg.role == "assistant" && msg.content.isBlank() && msg.toolCalls.isNotEmpty()) {
                            put("content", JsonNull)
                        } else if (msg.attachments.isEmpty() || compact || msg.role == "tool") {
                            put("content", textContentWithAttachmentNotes(msg, compact))
                        } else {
                            putJsonArray("content") {
                                if (msg.content.isNotBlank()) {
                                    addJsonObject {
                                        put("type", "text")
                                        put("text", msg.content)
                                    }
                                }
                                for (att in msg.attachments) {
                                    addJsonObject {
                                        put("type", "image_url")
                                        putJsonObject("image_url") {
                                            put("url", att)
                                            put("detail", "auto")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }.toString()
    }

    private fun buildResponsesRequestJson(request: ChatRequest, compact: Boolean = false): String {
        return buildJsonObject {
            put("model", request.model)
            put("stream", request.stream)
            if (!compact) {
                put("temperature", request.temperature)
                request.include_reasoning?.let { put("include_reasoning", it) }
                request.reasoning_effort?.takeIf { it != "auto" }?.let { effort ->
                    putJsonObject("reasoning") {
                        put("effort", effort)
                    }
                }
                request.system?.let { put("instructions", it) }
                if (request.max_tokens > 0) put("max_output_tokens", request.max_tokens)
            }
            if (request.tools.isNotEmpty()) {
                put("tools", json.encodeToJsonElement(request.tools))
                request.tool_choice?.let { put("tool_choice", it) }
            }
            putJsonArray("input") {
                for (msg in request.messages) {
                    if (msg.role == "system") continue
                    when {
                        msg.role == "assistant" && msg.toolCalls.isNotEmpty() -> {
                            if (msg.content.isNotBlank()) {
                                addJsonObject {
                                    put("role", "assistant")
                                    put("content", msg.content)
                                }
                            }
                            msg.toolCalls.forEach { call ->
                                addJsonObject {
                                    put("type", "function_call")
                                    put("call_id", call.id)
                                    put("name", call.function.name)
                                    put("arguments", call.function.arguments)
                                }
                            }
                        }
                        msg.role == "tool" -> {
                            addJsonObject {
                                put("type", "function_call_output")
                                put("call_id", msg.toolCallId.orEmpty())
                                put("output", msg.content)
                            }
                        }
                        else -> {
                            addJsonObject {
                                put("role", msg.role)
                                if (msg.attachments.isEmpty() || compact) {
                                    put("content", textContentWithAttachmentNotes(msg, compact))
                                } else {
                                    putJsonArray("content") {
                                        if (msg.content.isNotBlank()) {
                                            addJsonObject {
                                                put("type", "input_text")
                                                put("text", msg.content)
                                            }
                                        }
                                        for (att in msg.attachments) {
                                            addJsonObject {
                                                put("type", "input_image")
                                                put("image_url", att)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }.toString()
    }

    private fun processSseData(data: String, toolDeltas: MutableMap<Int, ToolDelta> = linkedMapOf()): StreamEvent? {
        val trimmed = data.trim()
        if (trimmed == "[DONE]") return pendingToolCall(toolDeltas) ?: StreamEvent.Done()

        val obj = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull() ?: return null
        if ("error" in obj) {
            val err = runCatching { obj["error"]?.jsonObject }.getOrNull()
            val message = runCatching { err?.get("message")?.jsonPrimitive?.content }.getOrNull()
                ?: runCatching { err?.get("code")?.jsonPrimitive?.content }.getOrNull()
                ?: "请求失败"
            return StreamEvent.Error(message)
        }

        val type = obj["type"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
        if (type.endsWith(".done") || type in setOf("message_stop", "content_block_stop", "response.completed")) {
            return pendingToolCall(toolDeltas) ?: StreamEvent.Done()
        }

        fun tokenFrom(value: JsonElement?): StreamEvent? {
            val text = textFromContentElement(value)
            return text?.takeIf { it.isNotBlank() }?.let { StreamEvent.Token(it) }
        }

        if (type.contains("thinking") || type.contains("reason")) {
            (obj["delta"]?.jsonPrimitive?.contentOrNull
                ?: textFromContentElement(obj["delta"])
                ?: textFromContentElement(obj["text"]))?.takeIf { it.isNotBlank() }?.let {
                return StreamEvent.Thought(it)
            }
        }

        obj["delta"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { deltaText ->
            return if (type.contains("reason")) StreamEvent.Thought(deltaText) else StreamEvent.Token(deltaText)
        }
        tokenFrom(obj["output_text"])?.let { return it }
        tokenFrom(obj["text"])?.let { return it }
        tokenFrom(obj["content"])?.let { return it }

        obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.let { choice ->
            choice["finish_reason"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                return pendingToolCall(toolDeltas) ?: StreamEvent.Done(it)
            }

            choice["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                return StreamEvent.Token(it)
            }

            choice["message"]?.jsonObject?.let { msg ->
                extractToolCalls(msg["tool_calls"]).firstOrNull()?.let { return StreamEvent.ToolCall(it) }
                tokenFrom(msg["content"])?.let { return it }
                (msg["reasoning_content"]?.jsonPrimitive?.contentOrNull
                    ?: msg["reasoning"]?.jsonPrimitive?.contentOrNull)?.takeIf { it.isNotBlank() }?.let {
                    return StreamEvent.Thought(it)
                }
            }

            choice["delta"]?.jsonObject?.let { delta ->
                updateToolDeltas(delta["tool_calls"], toolDeltas)?.let { return it }
                (delta["reasoning_content"]?.jsonPrimitive?.contentOrNull
                    ?: delta["reasoning"]?.jsonPrimitive?.contentOrNull)?.takeIf { it.isNotBlank() }?.let {
                    return StreamEvent.Thought(it)
                }
                tokenFrom(delta["content"])?.let { return it }
                delta["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                    return StreamEvent.Token(it)
                }
            }
        }

        obj["delta"]?.jsonObject?.let { delta ->
            (delta["reasoning_content"]?.jsonPrimitive?.contentOrNull
                ?: delta["reasoning"]?.jsonPrimitive?.contentOrNull)?.takeIf { it.isNotBlank() }?.let {
                return StreamEvent.Thought(it)
            }
            tokenFrom(delta["content"])?.let { return it }
            delta["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
                return StreamEvent.Token(it)
            }
        }

        obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject
            ?.get("parts")?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("text")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }?.let { return StreamEvent.Token(it) }

        obj["content_block"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }?.let { return StreamEvent.Token(it) }

        return null
    }

    private data class ExtractedPayload(
        val text: String = "",
        val toolCalls: List<ChatToolCall> = emptyList()
    )

    private fun extractResponsePayload(body: String): ExtractedPayload {
        val trimmed = body.trim()
        if (trimmed.isBlank()) return ExtractedPayload()
        if (trimmed.startsWith("data:") || trimmed.contains("\ndata:")) {
            val text = StringBuilder()
            val toolDeltas = linkedMapOf<Int, ToolDelta>()
            val calls = mutableListOf<ChatToolCall>()
            trimmed.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.startsWith("data:")) {
                    val data = line.removePrefix("data:").trim()
                    val event = processSseData(data, toolDeltas)
                    when (event) {
                        is StreamEvent.Token -> text.append(event.text)
                        is StreamEvent.Thought -> text.append(event.text)
                        is StreamEvent.ToolCall -> calls += event.call
                        else -> Unit
                    }
                }
            }
            pendingToolCalls(toolDeltas).forEach { calls += it.call }
            return ExtractedPayload(text = text.toString().trim(), toolCalls = calls.distinctBy { it.id.ifBlank { "${it.index}:${it.function.name}" } })
        }
        val obj = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull() ?: return ExtractedPayload()
        val calls = mutableListOf<ChatToolCall>()
        extractToolCalls(obj["tool_calls"]).let { calls += it }
        obj["output"]?.jsonArray?.forEach { output ->
            val outputObj = runCatching { output.jsonObject }.getOrNull() ?: return@forEach
            if (outputObj["type"]?.jsonPrimitive?.contentOrNull == "function_call") {
                val id = outputObj["call_id"]?.jsonPrimitive?.contentOrNull
                    ?: outputObj["id"]?.jsonPrimitive?.contentOrNull
                    ?: "call_${calls.size}"
                val name = outputObj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val args = outputObj["arguments"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (name.isNotBlank()) {
                    calls += ChatToolCall(id = id, function = ChatToolCallFunction(name = name, arguments = args), index = calls.size)
                }
            }
        }
        obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.let { choice ->
            choice["message"]?.jsonObject?.let { msg ->
                calls += extractToolCalls(msg["tool_calls"])
            }
        }
        return ExtractedPayload(
            text = extractTextFromResponse(body),
            toolCalls = calls.distinctBy { it.id.ifBlank { "${it.index}:${it.function.name}" } }
        )
    }

    private fun updateToolDeltas(element: JsonElement?, toolDeltas: MutableMap<Int, ToolDelta>): StreamEvent.ToolCall? {
        val array = element as? JsonArray ?: return null
        array.forEach { item ->
            val obj = item as? JsonObject ?: return@forEach
            val index = obj["index"]?.jsonPrimitive?.intOrNull ?: toolDeltas.size
            val current = toolDeltas.getOrPut(index) { ToolDelta(index = index) }
            obj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { current.id = it }
            obj["function"]?.jsonObject?.let { fn ->
                fn["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { current.name = it }
                fn["arguments"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotEmpty() }?.let { current.arguments.append(it) }
            }
        }
        return null
    }

    private fun pendingToolCall(toolDeltas: MutableMap<Int, ToolDelta>): StreamEvent.ToolCall? {
        val entry = toolDeltas.entries.firstOrNull { (_, value) -> value.name.isNotBlank() } ?: return null
        toolDeltas.remove(entry.key)
        val delta = entry.value
        return StreamEvent.ToolCall(
            ChatToolCall(
                id = delta.id.ifBlank { "call_${delta.index}" },
                function = ChatToolCallFunction(
                    name = delta.name,
                    arguments = delta.arguments.toString()
                ),
                index = delta.index
            )
        )
    }

    private fun pendingToolCalls(toolDeltas: MutableMap<Int, ToolDelta>): List<StreamEvent.ToolCall> {
        val calls = mutableListOf<StreamEvent.ToolCall>()
        while (true) {
            val call = pendingToolCall(toolDeltas) ?: break
            calls += call
        }
        return calls
    }

    private fun extractToolCalls(element: JsonElement?): List<ChatToolCall> {
        val array = element as? JsonArray ?: return emptyList()
        return array.mapIndexedNotNull { index, item ->
            val obj = item as? JsonObject ?: return@mapIndexedNotNull null
            val fn = obj["function"]?.jsonObject ?: return@mapIndexedNotNull null
            val name = fn["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (name.isBlank()) return@mapIndexedNotNull null
            ChatToolCall(
                id = obj["id"]?.jsonPrimitive?.contentOrNull?.ifBlank { null } ?: "call_$index",
                type = obj["type"]?.jsonPrimitive?.contentOrNull ?: "function",
                function = ChatToolCallFunction(
                    name = name,
                    arguments = fn["arguments"]?.jsonPrimitive?.contentOrNull.orEmpty()
                ),
                index = obj["index"]?.jsonPrimitive?.intOrNull ?: index
            )
        }
    }

    private fun extractTextFromResponse(body: String): String {
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return ""
        obj["output_text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
        obj["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
        textFromContentElement(obj["content"])?.takeIf { it.isNotBlank() }?.let { return it }

        val choice = runCatching { obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject }.getOrNull() ?: return ""
        choice["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
        choice["message"]?.jsonObject?.let { msg ->
            textFromContentElement(msg["content"])?.takeIf { it.isNotBlank() }?.let { return it }
            msg["reasoning_content"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
        }
        choice["delta"]?.jsonObject?.let { delta ->
            textFromContentElement(delta["content"])?.takeIf { it.isNotBlank() }?.let { return it }
        }

        obj["output"]?.jsonArray?.forEach { output ->
            val outputObj = runCatching { output.jsonObject }.getOrNull() ?: return@forEach
            outputObj["content"]?.jsonArray?.forEach { part ->
                val partObj = runCatching { part.jsonObject }.getOrNull() ?: return@forEach
                partObj["text"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
                partObj["content"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return ""
    }

    private fun extractTextFromAnyResponse(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isBlank()) return ""
        if (trimmed.startsWith("data:") || trimmed.contains("\ndata:")) {
            val accumulator = StringBuilder()
            trimmed.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                if (line.startsWith("data:")) {
                    val data = line.removePrefix("data:").trim()
                    val event = processSseData(data)
                    when (event) {
                        is StreamEvent.Token -> accumulator.append(event.text)
                        is StreamEvent.Thought -> accumulator.append(event.text)
                        else -> Unit
                    }
                }
            }
            val text = accumulator.toString().trim()
            if (text.isNotBlank()) return text
        }
        return extractTextFromResponse(body)
    }

    private fun textFromContentElement(element: JsonElement?): String? {
        return when (element) {
            null -> null
            is JsonPrimitive -> element.contentOrNull
            is JsonArray -> element.joinToString("") { part ->
                val partObj = part as? JsonObject
                partObj?.get("text")?.jsonPrimitive?.contentOrNull
                    ?: partObj?.get("content")?.jsonPrimitive?.contentOrNull
                    ?: ""
            }
            is JsonObject -> element["text"]?.jsonPrimitive?.contentOrNull
                ?: element["content"]?.jsonPrimitive?.contentOrNull
            else -> null
        }
    }

    private fun parseApiError(errorBody: String, httpCode: Int): Pair<String, Int?> {
        val serverMsg = runCatching { json.parseToJsonElement(errorBody).jsonObject }.getOrNull()?.let { obj ->
            val errObj = obj["error"]?.jsonObject
            val msg = runCatching { errObj?.get("message")?.jsonPrimitive?.content }.getOrNull()
            val code = runCatching { errObj?.get("code")?.jsonPrimitive?.content }.getOrNull()
            when {
                !msg.isNullOrBlank() && !code.isNullOrBlank() -> "$msg ($code)"
                !msg.isNullOrBlank() -> msg
                !code.isNullOrBlank() -> code
                else -> null
            }
        } ?: runCatching {
            json.decodeFromString<ErrorResponse>(errorBody).error?.message
        }.getOrNull() ?: errorBody.take(240)
        val humanMsg = when {
            serverMsg.contains("image_url", ignoreCase = true) && serverMsg.contains("expected", ignoreCase = true) ->
                "$serverMsg\n说明：当前上游接口只接受纯文本消息，不接受图片消息格式。应用会尝试用纯文本模式重试；如果仍失败，请换支持图片输入的模型，或删除本轮图片后再发送。"
            serverMsg.contains("deserialize", ignoreCase = true) || serverMsg.contains("unknown variant", ignoreCase = true) ->
                "$serverMsg\n说明：模型服务返回了协议解析错误，通常是这个中转站不支持当前请求格式。可以切换模型/中转站，或减少附件、关闭特殊能力后重试。"
            httpCode == 401 -> "API Key 无效或过期，请检查设置"
            httpCode == 403 -> "权限不足，请检查 API Key 是否有此模型访问权限"
            httpCode == 429 -> "请求频率超限，请稍后重试"
            httpCode in setOf(500, 502, 503) -> "服务器错误 ($httpCode)，请稍后重试"
            else -> serverMsg.ifBlank { "请求失败 ($httpCode)" }
        }
        return humanMsg to httpCode
    }

    private fun textContentWithAttachmentNotes(msg: ChatMessage, compact: Boolean): String {
        if (msg.attachments.isEmpty()) return msg.content
        return buildString {
            append(msg.content)
            if (isNotBlank()) append("\n\n")
            append(if (compact) "附件说明：" else "用户附加图片：")
            append("\n")
            msg.attachments.forEachIndexed { index, _ ->
                append("${index + 1}. 这是一张图片；当前接口使用纯文本兼容模式，无法直接读取图像像素。\n")
            }
        }.trim()
    }

    private fun humanNetworkError(e: java.io.IOException): String = when (e) {
        is java.net.UnknownHostException -> "无法解析服务器地址，请检查网络和 Base URL"
        is java.net.ConnectException -> "无法连接到服务器，请检查 Base URL 和网络"
        is java.net.SocketTimeoutException -> "连接超时，请检查网络"
        is javax.net.ssl.SSLException -> "SSL 证书错误"
        else -> "网络错误: ${e.localizedMessage}"
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }

    private fun completionEndpoints(baseUrl: String): List<String> {
        val normalized = baseUrl.trimEnd('/')
        val stripped = stripKnownCompatSuffix(normalized)
        val candidates = when {
            normalized.endsWith("/chat/completions") -> listOf(normalized)
            normalized.endsWith("/v1") || normalized.endsWith("/api/v1") -> listOf("$normalized/chat/completions")
            else -> listOf(
                "$normalized/v1/chat/completions",
                "$normalized/chat/completions",
                "$normalized/api/v1/chat/completions"
            )
        }.toMutableList()
        if (stripped != null) {
            candidates += "$stripped/v1/chat/completions"
            candidates += "$stripped/chat/completions"
            candidates += "$stripped/api/v1/chat/completions"
        }
        return candidates.distinct()
    }

    private fun responsesEndpoints(baseUrl: String): List<String> {
        val normalized = baseUrl.trimEnd('/')
        if (normalized.isBlank()) return emptyList()
        if (normalized.endsWith("/responses")) {
            val root = normalized.substringBeforeLast("/responses").trimEnd('/')
            return listOf(normalized, "$root/v1/responses").distinct()
        }
        val candidates = mutableListOf<String>()
        if (normalized.endsWith("/v1") || normalized.endsWith("/api/v1")) {
            candidates += "$normalized/responses"
        } else {
            candidates += "$normalized/v1/responses"
            candidates += "$normalized/responses"
            candidates += "$normalized/api/v1/responses"
        }
        stripKnownCompatSuffix(normalized)?.let { root ->
            candidates += "$root/v1/responses"
            candidates += "$root/responses"
        }
        return candidates.distinct()
    }

    private fun applyProviderHeaders(builder: Request.Builder, baseUrl: String) {
        val normalizedBase = baseUrl.trimEnd('/').lowercase()
        builder.header("User-Agent", "KimiShuo/1.0")
        if (normalizedBase.contains("openrouter.ai")) {
            builder.header("HTTP-Referer", "https://alloy.local")
            builder.header("X-Title", "基米说")
        }
    }

    private fun modelEndpoints(baseUrl: String): List<String> {
        val normalized = baseUrl.trimEnd('/')
        if (normalized.isBlank()) return emptyList()
        if (normalized.endsWith("/chat/completions")) {
            val root = normalized.substringBeforeLast("/chat/completions").trimEnd('/')
            return listOf("$root/models", "$root/v1/models").distinct()
        }

        val candidates = mutableListOf<String>()
        if (normalized.endsWith("/v1") || normalized.endsWith("/api/v1")) {
            candidates += "$normalized/models"
        } else {
            candidates += "$normalized/v1/models"
            candidates += "$normalized/models"
            candidates += "$normalized/api/v1/models"
        }

        stripKnownCompatSuffix(normalized)?.let { root ->
            candidates += "$root/v1/models"
            candidates += "$root/models"
        }

        return candidates.distinct()
    }

    private fun stripKnownCompatSuffix(baseUrl: String): String? {
        val suffixes = listOf(
            "/api/claudecode",
            "/api/anthropic",
            "/apps/anthropic",
            "/api/coding",
            "/claudecode",
            "/anthropic",
            "/step_plan",
            "/coding",
            "/claude"
        )
        val matched = suffixes.firstOrNull { baseUrl.endsWith(it) } ?: return null
        val root = baseUrl.removeSuffix(matched).trimEnd('/')
        return root.takeIf { it.contains("://") && it.isNotBlank() }
    }
}
