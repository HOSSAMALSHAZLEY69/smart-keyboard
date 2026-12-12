package com.hossamalshazly.smartkeyboard

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the Gemini API with the key the user pastes into settings. The key
 * is only used for requests the user starts from the keyboard; nothing is sent
 * in the background and no other endpoint is contacted.
 */
object GeminiClient {

    private const val BASE = "https://generativelanguage.googleapis.com/v1beta"

    class ApiError(message: String) : Exception(message)

    /** Model ids that accept generateContent, newest first as the API lists them. */
    fun listModels(key: String): List<String> {
        if (key.isBlank()) throw ApiError("No API key set")
        val body = request("$BASE/models?pageSize=100&key=$key", "GET", null)
        val models = JSONObject(body).optJSONArray("models") ?: JSONArray()
        val out = ArrayList<String>()
        for (i in 0 until models.length()) {
            val model = models.optJSONObject(i) ?: continue
            val methods = model.optJSONArray("supportedGenerationMethods") ?: continue
            var canGenerate = false
            for (j in 0 until methods.length()) {
                if (methods.optString(j) == "generateContent") canGenerate = true
            }
            if (!canGenerate) continue
            val name = model.optString("name").removePrefix("models/")
            if (name.isNotEmpty()) out.add(name)
        }
        return out
    }

    /**
     * Picks the model to use: the one the user chose, otherwise the first model
     * the API returns, otherwise a documented default. Keeps the app working
     * when Google retires a model name.
     */
    fun resolveModel(prefs: Prefs): String {
        val saved = prefs.model
        if (saved.isNotBlank()) return saved
        val cached = prefs.modelCache.lines().filter { it.isNotBlank() }
        if (cached.isNotEmpty()) return cached.first()
        return try {
            val models = listModels(prefs.geminiKey)
            if (models.isEmpty()) "gemini-1.5-flash" else {
                prefs.modelCache = models.joinToString("\n")
                models.first()
            }
        } catch (e: Exception) {
            "gemini-1.5-flash"
        }
    }

    fun generate(
        key: String,
        model: String,
        prompt: String,
        systemInstruction: String? = null,
        maxOutputTokens: Int = 512
    ): String {
        if (key.isBlank()) throw ApiError("No API key set")
        val payload = JSONObject()
        val contents = JSONArray().put(
            JSONObject().put(
                "parts", JSONArray().put(JSONObject().put("text", prompt))
            )
        )
        payload.put("contents", contents)
        if (!systemInstruction.isNullOrBlank()) {
            payload.put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
        }
        payload.put(
            "generationConfig",
            JSONObject().put("temperature", 0.6).put("maxOutputTokens", maxOutputTokens)
        )

        var attempt = 0
        var lastError: String? = null
        while (attempt < 2) {
            attempt++
            try {
                val body = request(
                    "$BASE/models/$model:generateContent?key=$key",
                    "POST",
                    payload.toString()
                )
                val root = JSONObject(body)
                val candidates = root.optJSONArray("candidates") ?: JSONArray()
                if (candidates.length() == 0) throw ApiError("The model returned no answer")
                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
                val text = StringBuilder()
                for (i in 0 until parts.length()) {
                    text.append(parts.getJSONObject(i).optString("text"))
                }
                val result = text.toString().trim()
                if (result.isEmpty()) throw ApiError("The model returned an empty answer")
                return result
            } catch (e: ApiError) {
                lastError = e.message
                // Retry once on a busy or rate limited model, then give up.
                val retryable = lastError != null &&
                    (lastError.contains("503") || lastError.contains("429") || lastError.contains("busy", true))
                if (!retryable) break
                try {
                    Thread.sleep(1200)
                } catch (ignored: InterruptedException) {
                }
            }
        }
        throw ApiError(lastError ?: "Request failed")
    }

    private fun request(url: String, method: String, body: String?): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 60000
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val text = stream?.let {
            BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
        }.orEmpty()
        connection.disconnect()
        if (code !in 200..299) {
            val message = try {
                JSONObject(text).optJSONObject("error")?.optString("message").orEmpty()
            } catch (e: Exception) {
                ""
            }
            throw ApiError("HTTP $code: " + if (message.isBlank()) text.take(200) else message)
        }
        return text
    }

    /** The assistant actions offered on the panel. */
    enum class Task { TRANSLATE, REWRITE, SUMMARY, REPLY, ASK }

    fun promptFor(task: Task, text: String, extra: String): Pair<String, String> {
        val system = "You are a keyboard assistant. Answer with the requested text only, " +
            "no preamble, no quotes, no markdown formatting."
        val prompt = when (task) {
            Task.TRANSLATE ->
                "Translate the following text. If it is Arabic, translate it to English. " +
                    "If it is English or any other language, translate it to Arabic. " +
                    "Keep the meaning and tone.\n\n$text"
            Task.REWRITE ->
                "Rewrite the following text so it is clear, correct and natural. " +
                    "Keep the same meaning and the same language.\n\n$text"
            Task.SUMMARY ->
                "Summarise the following text in at most three sentences, in the same language.\n\n$text"
            Task.REPLY ->
                "Write one short reply to the following message, in the same language as the message. " +
                    "Return only the reply.\n\n$text"
            Task.ASK ->
                if (extra.isBlank()) text
                else "$extra\n\n$text"
        }
        return system to prompt
    }
}
