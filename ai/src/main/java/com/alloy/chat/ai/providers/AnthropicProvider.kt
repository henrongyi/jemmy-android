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
class AnthropicProvider @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json
) : LlmProvider {

    override suspend fun fetchModels(apiKey: String, baseUrl: String): Result<List<ModelEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                listOf(
                    ModelEntry("claude-sonnet-4-20250514"),
                    ModelEntry("claude-opus-4-20250514"),
                    ModelEntry("claude-haiku-3.5")
                )
            }
        }

    override suspend fun chat(request: ChatRequest, apiKey: String, baseUrl: String): Result<ChatResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildJsonString(request, stream = false)
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("Content-Type", "application/json")
                    .post(body.toRequestBody(JSON))
                    .build()
                client.newCall(req).execute().body?.string() ?: ""
                ChatResponse(model = request.model, choices = emptyList())
            }
        }

    override fun chatStream(request: ChatRequest, apiKey: String, baseUrl: String): Flow<StreamEvent> = callbackFlow {
        val body = buildJsonString(request, stream = true)
        val httpRequest = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(JSON))
            .build()

        val call = client.newCall(httpRequest)
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {
                if (call.isCanceled()) {
                    close()
                    return
                }
                trySend(StreamEvent.Error("网络错误: ${e.localizedMessage}"))
                close()
            }
            override fun onResponse(call: Call, response: okhttp3.Response) {
                if (call.isCanceled()) {
                    response.close()
                    close()
                    return
                }
                if (!response.isSuccessful) {
                    val errorBody = response.body?.string()?.take(500) ?: "未知错误"
                    response.body?.close()
                    trySend(StreamEvent.Error("API 错误 (${response.code}): $errorBody", response.code))
                    close()
                    return
                }
                try {
                    val stream = response.body?.byteStream() ?: run {
                        trySend(StreamEvent.Error("空响应体")); close(); return
                    }
                    val reader = BufferedReader(InputStreamReader(stream))
                    var eventType: String? = null
                    var dataLine: String? = null
                    var done = false

                    fun dispatch() {
                        val d = dataLine ?: return
                        val parsed = runCatching { json.decodeFromString<StreamChunk>(d.trim()) }.getOrNull() ?: return
                        val event = when (eventType ?: parsed.type) {
                            "content_block_delta" -> parsed.delta?.text?.let { StreamEvent.Token(it) }
                                ?: parsed.delta?.thinking?.let { StreamEvent.Thought(it) }
                                ?: parsed.delta?.reasoning?.let { StreamEvent.Thought(it) }
                            "message_delta" -> parsed.delta?.stop_reason?.let { StreamEvent.Done(it) }
                            "message_stop" -> StreamEvent.Done()
                            "error" -> StreamEvent.Error("Anthropic error")
                            "ping" -> null
                            else -> null
                        }
                        if (event != null) {
                            trySend(event)
                            if (event is StreamEvent.Done) done = true
                        }
                        dataLine = null; eventType = null
                    }

                    var line = reader.readLine()
                    while (!done && line != null) {
                        if (call.isCanceled()) return
                        val trimmed = line.trim()
                        when {
                            trimmed.isEmpty() -> dispatch()
                            trimmed.startsWith("event:") -> eventType = trimmed.removePrefix("event:").trim()
                            trimmed.startsWith("data:") -> {
                                val chunk = trimmed.removePrefix("data:").trimStart()
                                if (dataLine == null) dataLine = chunk else dataLine += "\n" + chunk
                            }
                            trimmed.startsWith(":") -> { /* comment */ }
                        }
                        line = reader.readLine()
                    }
                    dispatch()
                    if (!done) trySend(StreamEvent.Done())
                } catch (e: Exception) {
                    trySend(StreamEvent.Error("Stream error: ${e.localizedMessage}"))
                } finally {
                    response.close(); close()
                }
            }
        })
        awaitClose { call.cancel() }
    }.flowOn(Dispatchers.IO)

    override suspend fun testConnection(apiKey: String, baseUrl: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("Content-Type", "application/json")
                    .post("""{"model":"claude-haiku-3.5","max_tokens":1,"messages":[{"role":"user","content":"hi"}]}""".toRequestBody(JSON))
                    .build()
                client.newCall(req).execute().isSuccessful
            }
        }

    private fun buildJsonString(request: ChatRequest, stream: Boolean): String {
        val obj = buildJsonObject {
            put("model", request.model)
            put("max_tokens", request.max_tokens)
            put("stream", stream)
            request.system?.takeIf { it.isNotBlank() }?.let { put("system", it) }
            request.reasoning_effort?.takeIf { it.isNotBlank() }?.let {
                val budget = (request.max_tokens / 2).coerceIn(1024, 4096)
                putJsonObject("thinking") {
                    put("type", "enabled")
                    put("budget_tokens", budget)
                }
            }
            putJsonArray("messages") {
                for (msg in request.messages) {
                    addJsonObject {
                        put("role", msg.role)
                        if (msg.attachments.isEmpty()) {
                            put("content", msg.content)
                        } else {
                            putJsonArray("content") {
                                if (msg.content.isNotBlank()) {
                                    addJsonObject {
                                        put("type", "text")
                                        put("text", msg.content)
                                    }
                                }
                                for (att in msg.attachments) {
                                    val (mime, data) = parseDataUri(att)
                                    addJsonObject {
                                        put("type", "image")
                                        putJsonObject("source") {
                                            put("type", "base64")
                                            put("media_type", mime ?: "image/jpeg")
                                            put("data", data)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return json.encodeToString(JsonObject.serializer(), obj)
    }

    private fun parseDataUri(dataUri: String): Pair<String?, String> {
        val regex = Regex("""data:([^;]+);base64,(.+)""")
        val match = regex.matchEntire(dataUri)
        return if (match != null) {
            match.groupValues[1] to match.groupValues[2]
        } else {
            null to dataUri
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
