package com.shmallo.fooddiary.ai

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Nutrition(
    val name: String,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val note: String,
)

/** [retryable] = network trouble or rate limit, worth trying again later. */
class AiException(message: String, val retryable: Boolean = false) : Exception(message)

/** Talks to the OpenAI API (needs an API key from platform.openai.com, not a ChatGPT login). */
object OpenAiClient {
    private const val BASE = "https://api.openai.com/v1"

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(150, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM_PROMPT = """You are a careful nutritionist estimating what a person ate.
You get a photo of the food and/or her description, and possibly the total weight eaten in grams.
Rules:
- If a weight is given, it is the TOTAL weight of food eaten. Scale all numbers to that weight.
- If the description says she ate only part (e.g. "half"), account for it.
- The description wins over the photo when they disagree.
- Without a weight, estimate the portion from the photo (plate size, utensils, hands).
- Include oils, sauces and drinks that are visible or mentioned.
Reply with JSON only, exactly these keys:
{"name": "short dish name, max 5 words", "calories": number, "protein_g": number, "carbs_g": number, "fat_g": number, "note": "one short sentence with your main assumptions"}"""

    suspend fun analyze(
        apiKey: String,
        model: String,
        photo: File?,
        description: String,
        weightGrams: Double?,
    ): Nutrition = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) throw AiException("Add your OpenAI API key in Settings first.")
        if (photo == null && description.isBlank()) throw AiException("Add a photo or a description first.")
        AiUsage.checkBudget()

        val text = buildString {
            append("Description: ").append(description.ifBlank { "(none, use the photo)" }).append('\n')
            append("Total weight eaten: ")
            append(if (weightGrams != null) "${weightGrams} g" else "not given, estimate from the photo")
        }
        val content = JSONArray().put(JSONObject().put("type", "text").put("text", text))
        if (photo != null && photo.exists()) {
            val b64 = Base64.encodeToString(photo.readBytes(), Base64.NO_WRAP)
            content.put(
                JSONObject().put("type", "image_url").put(
                    "image_url",
                    JSONObject().put("url", "data:image/jpeg;base64,$b64").put("detail", "high"),
                ),
            )
        }
        val body = JSONObject()
            .put("model", model.ifBlank { "gpt-5-mini" })
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                    .put(JSONObject().put("role", "user").put("content", content)),
            )
            .put("response_format", JSONObject().put("type", "json_object"))

        val json = post("$BASE/chat/completions", apiKey, body)
        AiUsage.record(json, body.getString("model")) // billed even if the answer below is unusable
        val msg = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            ?: throw AiException("Unexpected reply from OpenAI.")
        val raw = msg.optString("content").ifBlank {
            throw AiException(msg.optString("refusal").ifBlank { "Empty reply from OpenAI." })
        }
        parse(raw)
    }

    /** Returns null if the key works, otherwise a readable error. (Listing models is free.) */
    suspend fun testKey(apiKey: String): String? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE/models").header("Authorization", "Bearer ${apiKey.trim()}").build()
            http.newCall(req).execute().use { r -> if (r.isSuccessful) null else describe(r.code, r.body?.string()) }
        } catch (e: IOException) {
            "No connection: ${e.message}"
        }
    }

    internal fun parse(raw: String): Nutrition {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) throw AiException("Could not read AI answer.")
        val o = JSONObject(raw.substring(start, end + 1))
        fun num(vararg keys: String): Double =
            keys.firstNotNullOfOrNull { k -> o.optDouble(k).takeIf { !it.isNaN() } } ?: 0.0
        return Nutrition(
            name = o.optString("name").take(60),
            calories = num("calories", "kcal"),
            protein = num("protein_g", "protein"),
            carbs = num("carbs_g", "carbs"),
            fat = num("fat_g", "fat"),
            note = o.optString("note"),
        )
    }

    private fun post(url: String, apiKey: String, body: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        try {
            http.newCall(req).execute().use { r ->
                val text = r.body?.string()
                if (!r.isSuccessful) throw AiException(describe(r.code, text), retryable = r.code == 429 || r.code >= 500)
                return JSONObject(text ?: "{}")
            }
        } catch (e: IOException) {
            throw AiException("No connection: ${e.message}", retryable = true)
        }
    }

    private fun describe(code: Int, body: String?): String {
        val apiMsg = runCatching { JSONObject(body ?: "").getJSONObject("error").getString("message") }.getOrNull()
        val hint = when (code) {
            401 -> "The API key is wrong or was revoked."
            429 -> "Rate limit or no credit left. Check billing at platform.openai.com."
            404 -> "Model not found. Check the model name in Settings."
            else -> "OpenAI error $code."
        }
        return if (apiMsg != null) "$hint ($apiMsg)" else hint
    }
}
