package com.example.data

import android.util.Log
import com.example.BuildConfig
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

private const val REST_TAG = "GeminiRestClient"
private const val REST_PRIMARY_TIMEOUT_MS = 25_000L
private const val REST_FALLBACK_TIMEOUT_MS = 35_000L
private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

class GeminiRestHttpException(
    val statusCode: Int,
    override val message: String
) : IOException(message)

object GeminiRestClient {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun getConfiguredApiKey(): String? {
        val raw = BuildConfig.GEMINI_API_KEY.trim()
        if (raw.isEmpty() || raw == "MY_GEMINI_API_KEY" || raw == "YOUR_GEMINI_API_KEY") {
            return null
        }
        return raw
    }

    fun resolveApiKey(customKey: String?): String? {
        val custom = customKey?.trim().orEmpty()
        if (custom.isNotEmpty()) {
            return custom
        }
        return getConfiguredApiKey()
    }

    suspend fun verifyApiKey(apiKey: String): Result<String> {
        val cleaned = apiKey.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter a Gemini API key first."))
        }
        return try {
            withTimeout(15_000L) {
                val request = Request.Builder()
                    .url("$BASE_URL?pageSize=1")
                    .addHeader("x-goog-api-key", cleaned)
                    .get()
                    .build()

                suspendCancellableCoroutine { cont ->
                    val call = httpClient.newCall(request)
                    cont.invokeOnCancellation { call.cancel() }

                    call.enqueue(object : Callback {
                        override fun onFailure(call: Call, e: IOException) {
                            if (!cont.isCancelled) {
                                cont.resume(Result.failure(e))
                            }
                        }

                        override fun onResponse(call: Call, response: Response) {
                            response.use { res ->
                                if (res.isSuccessful) {
                                    if (!cont.isCancelled) {
                                        cont.resume(Result.success("API key verified and ready to use."))
                                    }
                                } else {
                                    val rawErr = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                                    val msg = extractRestErrorMessage(rawErr, res.code)
                                    if (!cont.isCancelled) {
                                        cont.resume(Result.failure(GeminiRestHttpException(res.code, msg)))
                                    }
                                }
                            }
                        }
                    })
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateStructuredJsonWithFallback(
        apiKey: String,
        systemInstruction: String,
        promptText: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int = 4096,
        onStreamProgress: (Int) -> Unit
    ): String {
        try {
            return withTimeout(REST_PRIMARY_TIMEOUT_MS) {
                streamGenerateContent(
                    apiKey = apiKey,
                    modelName = "gemini-4-hydrogen",
                    thinkingLevel = "LOW",
                    systemInstruction = systemInstruction,
                    promptText = promptText,
                    responseSchema = responseSchema,
                    maxOutputTokens = maxOutputTokens,
                    onStreamProgress = onStreamProgress
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(REST_TAG, "Primary REST model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientRestError(e)) {
                throw e
            }
            Log.w(REST_TAG, "Primary REST model transient failure; falling back", e)
        }

        return withTimeout(REST_FALLBACK_TIMEOUT_MS) {
            streamGenerateContent(
                apiKey = apiKey,
                modelName = "gemini-3.5-flash-lite",
                thinkingLevel = "MINIMAL",
                systemInstruction = systemInstruction,
                promptText = promptText,
                responseSchema = responseSchema,
                maxOutputTokens = maxOutputTokens,
                onStreamProgress = onStreamProgress
            )
        }
    }

    private fun isTransientRestError(e: Exception): Boolean {
        if (e is GeminiRestHttpException) {
            return e.statusCode == 429 || e.statusCode == 503 || e.statusCode == 504
        }
        return e is IOException
    }

    private suspend fun streamGenerateContent(
        apiKey: String,
        modelName: String,
        thinkingLevel: String,
        systemInstruction: String,
        promptText: String,
        responseSchema: JSONObject,
        maxOutputTokens: Int,
        onStreamProgress: (Int) -> Unit
    ): String {
        val payload = JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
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
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
            )
        }

        val request = Request.Builder()
            .url("$BASE_URL/$modelName:streamGenerateContent?alt=sse")
            .addHeader("Content-Type", "application/json")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        return suspendCancellableCoroutine { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isCancelled) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            val rawErr = runCatching { res.body?.string().orEmpty() }.getOrDefault("")
                            val parsedMsg = extractRestErrorMessage(rawErr, res.code)
                            if (!cont.isCancelled) {
                                cont.resumeWithException(
                                    GeminiRestHttpException(res.code, parsedMsg)
                                )
                            }
                            return
                        }

                        val bodyStream = res.body?.byteStream()
                        if (bodyStream == null) {
                            if (!cont.isCancelled) {
                                cont.resumeWithException(IOException("Empty response stream from Gemini API."))
                            }
                            return
                        }

                        try {
                            val buffer = StringBuilder()
                            bodyStream.bufferedReader(Charsets.UTF_8).use { reader ->
                                var line = reader.readLine()
                                while (line != null && !cont.isCancelled) {
                                    if (line.startsWith("data:")) {
                                        val jsonPart = line.removePrefix("data:").trim()
                                        if (jsonPart.isNotEmpty() && jsonPart != "[DONE]") {
                                            appendDeltaText(jsonPart, buffer, onStreamProgress)
                                        }
                                    }
                                    line = reader.readLine()
                                }
                            }
                            if (!cont.isCancelled) {
                                cont.resume(buffer.toString())
                            }
                        } catch (e: Exception) {
                            if (!cont.isCancelled) {
                                cont.resumeWithException(e)
                            }
                        }
                    }
                }
            })
        }
    }

    private fun appendDeltaText(
        jsonPart: String,
        buffer: StringBuilder,
        onStreamProgress: (Int) -> Unit
    ) {
        runCatching {
            val obj = JSONObject(jsonPart)
            val candidates = obj.optJSONArray("candidates") ?: return
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return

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

    private fun extractRestErrorMessage(rawBody: String, statusCode: Int): String {
        val apiMsg = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return if (apiMsg.isNotBlank()) {
            "Gemini API ($statusCode): $apiMsg"
        } else {
            "Gemini API request failed with HTTP $statusCode."
        }
    }

    fun schemaObj(
        properties: Map<String, JSONObject>,
        optionalProperties: Set<String> = emptySet()
    ): JSONObject {
        val propsJson = JSONObject()
        val requiredArr = JSONArray()
        properties.forEach { (key, value) ->
            propsJson.put(key, value)
            if (key !in optionalProperties) {
                requiredArr.put(key)
            }
        }
        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", propsJson)
            .put("required", requiredArr)
    }

    fun schemaStr(description: String? = null, nullable: Boolean = false): JSONObject =
        JSONObject().put("type", "STRING").apply {
            if (!description.isNullOrBlank()) put("description", description)
            if (nullable) put("nullable", true)
        }

    fun schemaInt(description: String? = null): JSONObject =
        JSONObject().put("type", "INTEGER").apply {
            if (!description.isNullOrBlank()) put("description", description)
        }

    fun schemaEnum(values: List<String>, description: String? = null): JSONObject =
        JSONObject()
            .put("type", "STRING")
            .put("enum", JSONArray(values))
            .apply {
                if (!description.isNullOrBlank()) put("description", description)
            }

    fun schemaArr(items: JSONObject, description: String? = null): JSONObject =
        JSONObject()
            .put("type", "ARRAY")
            .put("items", items)
            .apply {
                if (!description.isNullOrBlank()) put("description", description)
            }
}
