package com.example.data

import android.util.Log
import com.example.model.AiProviderConfig
import com.example.model.AiProviderPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val UNI_TAG = "UniversalAiClient"
private const val STREAM_TIMEOUT_MS = 45_000L
private const val TEST_TIMEOUT_MS = 18_000L

class UniversalAiHttpException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

object UniversalAiRestClient {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(18, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    suspend fun generateStructuredJson(
        config: AiProviderConfig,
        systemInstruction: String,
        promptText: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int = 4096,
        onStreamProgress: (Int) -> Unit
    ): String {
        val cleanedKey = config.apiKey.trim()
        val effectiveBaseUrl = config.baseUrl.trim().ifEmpty { config.provider.defaultBaseUrl }.trimEnd('/')
        val effectiveModel = config.modelName.trim().ifEmpty { config.provider.defaultModel }

        return when (config.provider) {
            AiProviderPreset.GEMINI -> {
                val effectiveKey = GeminiRestClient.resolveApiKey(cleanedKey)
                    ?: throw IllegalStateException("No Gemini API key configured.")
                if (effectiveBaseUrl == AiProviderPreset.GEMINI.defaultBaseUrl &&
                    effectiveModel == AiProviderPreset.GEMINI.defaultModel
                ) {
                    GeminiRestClient.generateStructuredJsonWithFallback(
                        apiKey = effectiveKey,
                        systemInstruction = systemInstruction,
                        promptText = promptText,
                        responseSchema = responseSchema,
                        maxOutputTokens = maxOutputTokens,
                        onStreamProgress = onStreamProgress
                    )
                } else {
                    streamGeminiCustom(
                        baseUrl = effectiveBaseUrl,
                        apiKey = effectiveKey,
                        modelName = effectiveModel,
                        systemInstruction = systemInstruction,
                        promptText = promptText,
                        responseSchema = responseSchema,
                        maxOutputTokens = maxOutputTokens,
                        onStreamProgress = onStreamProgress
                    )
                }
            }

            AiProviderPreset.ANTHROPIC -> {
                if (cleanedKey.isEmpty()) {
                    throw IllegalStateException("Please enter your Anthropic API key in API Key Settings.")
                }
                val raw = withTimeout(STREAM_TIMEOUT_MS) {
                    streamAnthropicMessages(
                        baseUrl = effectiveBaseUrl,
                        apiKey = cleanedKey,
                        modelName = effectiveModel,
                        systemInstruction = systemInstruction,
                        promptText = appendJsonSchemaGuidance(promptText, responseSchema),
                        maxOutputTokens = maxOutputTokens,
                        onStreamProgress = onStreamProgress
                    )
                }
                extractCleanJsonObject(raw)
            }

            AiProviderPreset.OPENAI,
            AiProviderPreset.OPENROUTER,
            AiProviderPreset.GROQ,
            AiProviderPreset.DEEPSEEK,
            AiProviderPreset.CUSTOM_OPENAI -> {
                if (cleanedKey.isEmpty() && config.provider != AiProviderPreset.CUSTOM_OPENAI) {
                    throw IllegalStateException("Please enter your ${config.provider.displayName} API key in API Key Settings.")
                }
                val raw = withTimeout(STREAM_TIMEOUT_MS) {
                    streamOpenAiCompatible(
                        provider = config.provider,
                        baseUrl = effectiveBaseUrl,
                        apiKey = cleanedKey,
                        modelName = effectiveModel,
                        systemInstruction = systemInstruction,
                        promptText = appendJsonSchemaGuidance(promptText, responseSchema),
                        maxOutputTokens = maxOutputTokens,
                        onStreamProgress = onStreamProgress
                    )
                }
                extractCleanJsonObject(raw)
            }
        }
    }

    suspend fun testConnectionAndFetchModels(config: AiProviderConfig): Result<Pair<String, List<String>>> {
        val provider = config.provider
        val cleanedKey = config.apiKey.trim()
        val effectiveBaseUrl = config.baseUrl.trim().ifEmpty { provider.defaultBaseUrl }.trimEnd('/')

        if (cleanedKey.isEmpty() && provider != AiProviderPreset.CUSTOM_OPENAI) {
            return Result.failure(
                IllegalArgumentException("Please enter your ${provider.displayName} API key first.")
            )
        }

        return try {
            withTimeout(TEST_TIMEOUT_MS) {
                when (provider) {
                    AiProviderPreset.GEMINI -> {
                        val url = "$effectiveBaseUrl?pageSize=12"
                        val req = Request.Builder()
                            .url(url)
                            .addHeader("x-goog-api-key", cleanedKey)
                            .get()
                            .build()
                        val body = executeSimpleGet(req)
                        val models = parseGeminiModelIds(body)
                        val msg = if (models.isNotEmpty()) {
                            "${provider.displayName} connected! ${models.size} models available."
                        } else {
                            "${provider.displayName} API key verified."
                        }
                        Result.success(msg to models)
                    }

                    AiProviderPreset.ANTHROPIC -> {
                        val url = "$effectiveBaseUrl/models?limit=12"
                        val req = Request.Builder()
                            .url(url)
                            .addHeader("x-api-key", cleanedKey)
                            .addHeader("anthropic-version", "2023-06-01")
                            .get()
                            .build()
                        val body = executeSimpleGet(req)
                        val models = parseOpenAiStyleModelIds(body)
                        Result.success("${provider.displayName} connected! ${models.size} models found." to models)
                    }

                    AiProviderPreset.OPENAI,
                    AiProviderPreset.OPENROUTER,
                    AiProviderPreset.GROQ,
                    AiProviderPreset.DEEPSEEK,
                    AiProviderPreset.CUSTOM_OPENAI -> {
                        val url = if (effectiveBaseUrl.endsWith("/models")) {
                            effectiveBaseUrl
                        } else {
                            "$effectiveBaseUrl/models"
                        }
                        val builder = Request.Builder().url(url).get()
                        if (cleanedKey.isNotEmpty()) {
                            builder.addHeader("Authorization", "Bearer $cleanedKey")
                        }
                        if (provider == AiProviderPreset.OPENROUTER) {
                            builder.addHeader("HTTP-Referer", "https://terminal-ide.local")
                            builder.addHeader("X-Title", "Terminal IDE")
                        }
                        val body = executeSimpleGet(builder.build())
                        val models = parseOpenAiStyleModelIds(body)
                        val msg = if (models.isNotEmpty()) {
                            "${provider.displayName} connected! Found ${models.size} models."
                        } else {
                            "${provider.displayName} endpoint responded successfully."
                        }
                        Result.success(msg to models)
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(IOException("Connection test timed out for ${provider.displayName}."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun executeSimpleGet(request: Request): String = suspendCancellableCoroutine { cont ->
        val call = httpClient.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    val raw = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                    if (!res.isSuccessful) {
                        if (!cont.isCancelled) {
                            cont.resumeWithException(
                                UniversalAiHttpException(res.code, extractErrorMessage(raw, res.code))
                            )
                        }
                    } else if (!cont.isCancelled) {
                        cont.resume(raw)
                    }
                }
            }
        })
    }

    private suspend fun streamGeminiCustom(
        baseUrl: String,
        apiKey: String,
        modelName: String,
        systemInstruction: String,
        promptText: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int,
        onStreamProgress: (Int) -> Unit
    ): String {
        val cleanModel = modelName.removePrefix("models/")
        val payload = JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                )
            }
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", promptText)))
                )
            )
            put(
                "generationConfig",
                JSONObject()
                    .put("responseMimeType", "application/json")
                    .put("responseSchema", responseSchema)
                    .put("maxOutputTokens", maxOutputTokens)
            )
        }
        val request = Request.Builder()
            .url("$baseUrl/$cleanModel:streamGenerateContent?alt=sse")
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return try {
            withTimeout(STREAM_TIMEOUT_MS) {
                streamSseRequest(request) { jsonLine, buffer ->
                    runCatching {
                        val obj = JSONObject(jsonLine)
                        val parts = obj.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts") ?: return@runCatching
                        for (i in 0 until parts.length()) {
                            val part = parts.optJSONObject(i) ?: continue
                            if (part.optBoolean("thought", false)) continue
                            val delta = part.optString("text", "")
                            if (delta.isNotEmpty()) {
                                buffer.append(delta)
                                onStreamProgress(buffer.length)
                            }
                        }
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            throw IOException("Gemini request timed out using model '$cleanModel'.", e)
        }
    }

    private suspend fun streamOpenAiCompatible(
        provider: AiProviderPreset,
        baseUrl: String,
        apiKey: String,
        modelName: String,
        systemInstruction: String,
        promptText: String,
        maxOutputTokens: Int,
        onStreamProgress: (Int) -> Unit
    ): String {
        val url = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }

        val messages = JSONArray().apply {
            if (systemInstruction.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemInstruction))
            }
            put(JSONObject().put("role", "user").put("content", promptText))
        }

        val payload = JSONObject().apply {
            put("model", modelName)
            put("messages", messages)
            put("stream", true)
            put("max_tokens", maxOutputTokens)
            if (provider == AiProviderPreset.OPENAI ||
                provider == AiProviderPreset.GROQ ||
                provider == AiProviderPreset.DEEPSEEK ||
                provider == AiProviderPreset.OPENROUTER
            ) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }

        val builder = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))

        if (apiKey.isNotEmpty()) {
            builder.addHeader("Authorization", "Bearer $apiKey")
        }
        if (provider == AiProviderPreset.OPENROUTER) {
            builder.addHeader("HTTP-Referer", "https://terminal-ide.local")
            builder.addHeader("X-Title", "Terminal IDE")
        }

        return streamSseRequest(builder.build()) { jsonLine, buffer ->
            runCatching {
                val obj = JSONObject(jsonLine)
                val choice = obj.optJSONArray("choices")?.optJSONObject(0) ?: return@runCatching
                val deltaObj = choice.optJSONObject("delta")
                val deltaText = deltaObj?.optString("content").orEmpty()
                if (deltaText.isNotEmpty()) {
                    buffer.append(deltaText)
                    onStreamProgress(buffer.length)
                } else {
                    val fullMsg = choice.optJSONObject("message")?.optString("content").orEmpty()
                    if (fullMsg.isNotEmpty() && buffer.isEmpty()) {
                        buffer.append(fullMsg)
                        onStreamProgress(buffer.length)
                    }
                }
            }
        }
    }

    private suspend fun streamAnthropicMessages(
        baseUrl: String,
        apiKey: String,
        modelName: String,
        systemInstruction: String,
        promptText: String,
        maxOutputTokens: Int,
        onStreamProgress: (Int) -> Unit
    ): String {
        val url = if (baseUrl.endsWith("/messages")) {
            baseUrl
        } else {
            "$baseUrl/messages"
        }

        val payload = JSONObject().apply {
            put("model", modelName)
            put("max_tokens", maxOutputTokens)
            put("stream", true)
            if (systemInstruction.isNotBlank()) {
                put("system", systemInstruction)
            }
            put(
                "messages",
                JSONArray().put(
                    JSONObject().put("role", "user").put("content", promptText)
                )
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return streamSseRequest(request) { jsonLine, buffer ->
            runCatching {
                val obj = JSONObject(jsonLine)
                val type = obj.optString("type")
                if (type == "content_block_delta") {
                    val deltaText = obj.optJSONObject("delta")?.optString("text").orEmpty()
                    if (deltaText.isNotEmpty()) {
                        buffer.append(deltaText)
                        onStreamProgress(buffer.length)
                    }
                }
            }
        }
    }

    private suspend fun streamSseRequest(
        request: Request,
        onSseDataLine: (String, StringBuilder) -> Unit
    ): String = suspendCancellableCoroutine { cont ->
        val call = httpClient.newCall(request)
        cont.invokeOnCancellation { call.cancel() }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!res.isSuccessful) {
                        val rawErr = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                        if (!cont.isCancelled) {
                            cont.resumeWithException(
                                UniversalAiHttpException(res.code, extractErrorMessage(rawErr, res.code))
                            )
                        }
                        return
                    }

                    val body = res.body
                    if (body == null) {
                        if (!cont.isCancelled) {
                            cont.resumeWithException(IOException("Empty response body from AI server."))
                        }
                        return
                    }

                    try {
                        val contentType = res.header("Content-Type").orEmpty().lowercase()
                        val buffer = StringBuilder()
                        if ("text/event-stream" in contentType) {
                            body.byteStream().bufferedReader(Charsets.UTF_8).use { reader ->
                                var line = reader.readLine()
                                while (line != null && !cont.isCancelled) {
                                    if (line.startsWith("data:")) {
                                        val dataPart = line.removePrefix("data:").trim()
                                        if (dataPart.isNotEmpty() && dataPart != "[DONE]") {
                                            onSseDataLine(dataPart, buffer)
                                        }
                                    }
                                    line = reader.readLine()
                                }
                            }
                        } else {
                            // Fallback if provider returns non-SSE single JSON response
                            val rawText = body.string()
                            val singleExtracted = extractNonStreamText(rawText)
                            buffer.append(singleExtracted)
                        }
                        if (!cont.isCancelled) {
                            cont.resume(buffer.toString())
                        }
                    } catch (e: Exception) {
                        Log.e(UNI_TAG, "Failed reading AI stream", e)
                        if (!cont.isCancelled) {
                            cont.resumeWithException(e)
                        }
                    }
                }
            }
        })
    }

    private fun extractNonStreamText(rawJson: String): String {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return rawJson
        // OpenAI format
        val choices = obj.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val content = choices.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
            if (content.isNotEmpty()) return content
        }
        // Anthropic format
        val contentArr = obj.optJSONArray("content")
        if (contentArr != null && contentArr.length() > 0) {
            val text = contentArr.optJSONObject(0)?.optString("text").orEmpty()
            if (text.isNotEmpty()) return text
        }
        // Gemini non-stream format
        val candidates = obj.optJSONArray("candidates")
        if (candidates != null && candidates.length() > 0) {
            val text = candidates.optJSONObject(0)?.optJSONObject("content")
                ?.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
            if (text.isNotEmpty()) return text
        }
        return rawJson
    }

    private fun appendJsonSchemaGuidance(promptText: String, schema: JSONObject): String = buildString {
        appendLine(promptText)
        appendLine()
        appendLine("=== REQUIRED OUTPUT FORMAT ===")
        appendLine("Return ONLY a valid raw JSON object (no markdown fences, no extra text) strictly matching this JSON Schema:")
        appendLine(schema.toString())
    }

    private fun extractCleanJsonObject(rawText: String): String {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ""
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1)
        }
        return trimmed
    }

    private fun parseGeminiModelIds(rawJson: String): List<String> = runCatching {
        val arr = JSONObject(rawJson).optJSONArray("models") ?: return emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val name = arr.optJSONObject(i)?.optString("name").orEmpty().removePrefix("models/")
                if (name.contains("gemini", ignoreCase = true) && !name.contains("embedding", ignoreCase = true)) {
                    add(name)
                }
            }
        }.distinct().take(12)
    }.getOrDefault(emptyList())

    private fun parseOpenAiStyleModelIds(rawJson: String): List<String> = runCatching {
        val arr = JSONObject(rawJson).optJSONArray("data") ?: return emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val id = arr.optJSONObject(i)?.optString("id").orEmpty().trim()
                if (id.isNotEmpty()) add(id)
            }
        }.distinct().take(15)
    }.getOrDefault(emptyList())

    private fun extractErrorMessage(rawBody: String, statusCode: Int): String {
        val msg = runCatching {
            val json = JSONObject(rawBody)
            json.optJSONObject("error")?.optString("message").orEmpty()
                .ifBlank { json.optString("message").orEmpty() }
        }.getOrDefault("")
        return if (msg.isNotBlank()) {
            "AI API ($statusCode): $msg"
        } else {
            "AI API request failed with HTTP $statusCode."
        }
    }
}
