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
class GeminiProvider @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json
) : LlmProvider {

    override suspend fun fetchModels(apiKey: String, baseUrl: String): Result<List<ModelEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                listOf(
                    ModelEntry("gemini-2.5-pro-exp-03-25"),
                    ModelEntry("gemini-2.5-flash-lite"),
                    ModelEntry("gemini-2.0-flash")
                )
            }
        }

    override suspend fun chat(request: ChatRequest, apiKey: String, baseUrl: String): Result<ChatResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fullUrl = "${baseUrl.trimEnd('/')}/models/${request.model}:generateContent?key=$apiKey"
                val body = buildJsonString(request)
                val req = Request.Builder().url(fullUrl)
                    .header("Content-Type", "application/json")
                    .post(body.toRequestBody(JSON))
                    .build()
                client.newCall(req).execute().body?.string() ?: ""
                ChatResponse(model = request.model)
            }
        }

    override fun chatStream(request: ChatRequest, apiKey: String, baseUrl: String): Flow<StreamEvent> = callbackFlow {
        val fullUrl = "${baseUrl.trimEnd('/')}/models/${request.model}:streamGenerateContent?alt=sse&key=$apiKey"
        val body = buildJsonString(request)
        val httpRequest = Request.Builder().url(fullUrl)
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
                    var done = false
                    var line = reader.readLine()
                    while (!done && line != null) {
                        if (call.isCanceled()) return
                        val trimmed = line.trim()
                        when {
                            trimmed.startsWith("data:") -> {
                                val chunk = trimmed.removePrefix("data:").trimStart()
                                val parsed = runCatching { json.decodeFromString<StreamChunk>(chunk) }.getOrNull()
                                if (parsed != null) {
                                    val text = parsed.candidates?.firstOrNull()
                                        ?.content?.parts?.joinToString("") { it.text ?: "" } ?: ""
                                    if (text.isNotEmpty()) trySend(StreamEvent.Token(text))
                                }
                            }
                        }
                        line = reader.readLine()
                    }
                    trySend(StreamEvent.Done())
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
                val url = "${baseUrl.trimEnd('/')}/models/gemini-2.0-flash:generateContent?key=$apiKey"
                val body = """{"contents":[{"parts":[{"text":"hi"}]}]}"""
                val req = Request.Builder().url(url)
                    .header("Content-Type", "application/json")
                    .post(body.toRequestBody(JSON)).build()
                client.newCall(req).execute().isSuccessful
            }
        }

    private fun buildJsonString(request: ChatRequest): String {
        val obj = buildJsonObject {
            request.system?.takeIf { it.isNotBlank() }?.let { systemText ->
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        addJsonObject { put("text", systemText) }
                    }
                }
            }
            request.reasoning_effort?.takeIf { it.isNotBlank() }?.let {
                putJsonObject("generationConfig") {
                    putJsonObject("thinkingConfig") {
                        put("thinkingBudget", 4096)
                    }
                }
            }
            putJsonArray("contents") {
                for (msg in request.messages) {
                    addJsonObject {
                        put("role", if (msg.role == "assistant") "model" else "user")
                        putJsonArray("parts") {
                            if (msg.content.isNotBlank()) {
                                addJsonObject { put("text", msg.content) }
                            }
                            for (att in msg.attachments) {
                                val (mime, data) = parseDataUri(att)
                                addJsonObject {
                                    putJsonObject("inline_data") {
                                        put("mime_type", mime ?: "image/jpeg")
                                        put("data", data)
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
