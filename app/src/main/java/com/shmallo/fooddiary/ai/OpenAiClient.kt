package com.shmallo.fooddiary.ai

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.shmallo.fooddiary.data.Prefs
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class Nutrition(
    val name: String,
    val calories: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val note: String,
)

/**
 * [retryable] = worth trying again later at no cost: the request never reached OpenAI,
 * or OpenAI refused it (rate limit, server error) without charging.
 */
class AiException(message: String, val retryable: Boolean = false) : Exception(message)

/** Talks to the OpenAI API (needs an API key from platform.openai.com, not a ChatGPT login). */
object OpenAiClient {
    private const val BASE = "https://api.openai.com/v1"

    /** Upper bound for one answer (reasoning + JSON). A normal answer needs a few hundred tokens. */
    private const val MAX_COMPLETION_TOKENS = 2000

    /** gpt-5, gpt-5-mini, gpt-5-nano (optionally dated) accept reasoning_effort; gpt-4.x rejects it. */
    private val reasoningModel = Regex("^gpt-5(-mini|-nano)?(-\\d{4}-\\d{2}-\\d{2})?$")

    /** One AI call at a time, so parallel background jobs can't all pass the budget check at once. */
    private val oneAtATime = Mutex()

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
        val modelName = model.trim().ifBlank { Prefs.DEFAULT_MODEL }
        val body = JSONObject()
            .put("model", modelName)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                    .put(JSONObject().put("role", "user").put("content", content)),
            )
            .put("response_format", JSONObject().put("type", "json_object"))
            .put("max_completion_tokens", MAX_COMPLETION_TOKENS)
        if (reasoningModel.matches(modelName.lowercase())) body.put("reasoning_effort", "low")

        val json = oneAtATime.withLock {
            AiUsage.checkBudget()
            post("$BASE/chat/completions", apiKey, body).also {
                AiUsage.record(it, modelName) // billed even if the answer below is unusable
            }
        }
        val choice = json.optJSONArray("choices")?.optJSONObject(0)
        val msg = choice?.optJSONObject("message") ?: throw AiException("Unexpected reply from OpenAI.")
        val raw = msg.optString("content").ifBlank {
            if (choice.optString("finish_reason") == "length") {
                throw AiException("The AI ran out of room before it finished answering. Try again, or shorten the description.")
            }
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
        val o = try {
            JSONObject(raw.substring(start, end + 1))
        } catch (e: JSONException) {
            throw AiException("Could not read AI answer.")
        }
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
        // Remembers whether the request reached OpenAI, to tell "never sent" (free to retry)
        // from "sent, then timed out" (OpenAI may already be working on it, and charging).
        val sent = AtomicBoolean(false)
        val client = http.newBuilder().eventListener(object : EventListener() {
            override fun requestBodyEnd(call: Call, byteCount: Long) = sent.set(true)
        }).build()
        try {
            client.newCall(req).execute().use { r ->
                val text = r.body?.string()
                if (!r.isSuccessful) throw AiException(describe(r.code, text), retryable = r.code == 429 || r.code >= 500)
                return try {
                    JSONObject(text ?: "{}")
                } catch (e: JSONException) {
                    throw AiException("Unexpected reply from OpenAI.")
                }
            }
        } catch (e: IOException) {
            if (sent.get()) {
                throw AiException(
                    "No answer from OpenAI (timed out or the connection dropped after sending). " +
                        "It may still have charged for this one, so it won't retry by itself. Tap Estimate with AI to try again.",
                )
            }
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
