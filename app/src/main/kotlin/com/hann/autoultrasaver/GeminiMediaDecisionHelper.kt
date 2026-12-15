package com.hann.autoultrasaver

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Gemini 3.8 Flash-Lite TTS (`POST /v1beta/interactions` -> `audio/wav`) and
 * Gemini Decision 1 (`POST /v1beta/decisions` -> calibrated `noul` yes/no, 0 output tokens)
 * helpers for FocusLock.
 */
object GeminiMediaDecisionHelper {
  const val INTERACTIONS_V1BETA_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
  const val DECISIONS_V1BETA_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/decisions"

  const val MODEL_TTS = "gemini-3.8-flash-lite-tts"
  const val MODEL_DECISION = "gemini-decision-1"
  const val DEFAULT_TTS_VOICE = "Kore"
  const val QUESTION_ID_FOCUS = "needs_focus"
  const val FOCUS_PROBABILITY_THRESHOLD = 0.65

  private const val TTS_CONNECT_TIMEOUT_MS = 4_000
  private const val TTS_READ_TIMEOUT_MS = 8_000
  private const val DECISION_CONNECT_TIMEOUT_MS = 5_000
  private const val DECISION_READ_TIMEOUT_MS = 8_000

  fun buildTtsRequestBodyJson(
    text: String,
    voice: String = DEFAULT_TTS_VOICE,
    style: String = "warm, calm and friendly"
  ): String {
    val cleanText = text.trim().take(280)
    val annotation = JSONObject().apply {
      put("type", "speech_metadata")
      put("style", style)
    }
    val textBlock = JSONObject().apply {
      put("type", "text")
      put("text", cleanText)
      put("annotations", JSONArray().put(annotation))
    }
    val userStep = JSONObject().apply {
      put("type", "user_input")
      put("content", JSONArray().put(textBlock))
    }
    val responseFormat = JSONObject().apply {
      put("type", "audio")
      put("mime_type", "audio/wav")
      put("sample_rate", 24000)
    }
    val generationConfig = JSONObject().apply {
      put(
        "speech_config",
        JSONArray().put(JSONObject().put("voice", voice.ifBlank { DEFAULT_TTS_VOICE }))
      )
    }
    return JSONObject().apply {
      put("model", MODEL_TTS)
      put("store", false)
      put("input", JSONArray().put(userStep))
      put("response_format", responseFormat)
      put("generation_config", generationConfig)
    }.toString()
  }

  /**
   * Extracts base64-encoded audio data from the trailing `model_output` step of a
   * Gemini 3.8 TTS Interactions API response.
   */
  fun extractAudioBase64(interactionJson: String): String? {
    if (interactionJson.isBlank()) return null
    return try {
      val root = JSONObject(interactionJson)
      val steps = root.optJSONArray("steps") ?: return null
      for (i in steps.length() - 1 downTo 0) {
        val step = steps.optJSONObject(i) ?: continue
        if (step.optString("type") != "model_output") continue
        val content = step.optJSONArray("content") ?: continue
        for (j in content.length() - 1 downTo 0) {
          val item = content.optJSONObject(j) ?: continue
          if (item.optString("type") == "audio") {
            val data = item.optString("data", "").trim()
            if (data.isNotEmpty()) return data
          }
        }
      }
      null
    } catch (_: Exception) {
      null
    }
  }

  /**
   * Synthesizes a complete WAV audio byte array via Gemini 3.8 Flash-Lite TTS.
   * Returns null on missing key, network failure, or API error so caller can fall back to on-device TTS.
   * Must be called on a background thread.
   */
  fun synthesizeWavBytes(
    apiKey: String,
    text: String,
    voice: String = DEFAULT_TTS_VOICE
  ): ByteArray? {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty() || text.isBlank()) return null
    val payload = buildTtsRequestBodyJson(text = text, voice = voice)
    val response = postJson(
      endpoint = INTERACTIONS_V1BETA_ENDPOINT,
      apiKey = cleanKey,
      bodyJson = payload,
      connectTimeoutMs = TTS_CONNECT_TIMEOUT_MS,
      readTimeoutMs = TTS_READ_TIMEOUT_MS
    ) ?: return null
    val b64 = extractAudioBase64(response) ?: return null
    return try {
      val bytes = Base64.getDecoder().decode(b64)
      if (bytes.size >= 44) bytes else null // Valid WAV needs at least 44-byte RIFF header
    } catch (_: Exception) {
      null
    }
  }

  fun cacheKeyForEvent(title: String, location: String, isBusy: Boolean): String {
    val normTitle = title.trim().lowercase().replace(Regex("\\s+"), " ").take(120)
    val normLoc = location.trim().lowercase().replace(Regex("\\s+"), " ").take(60)
    return "$normTitle|$normLoc|${if (isBusy) 1 else 0}"
  }

  fun buildCalendarDecisionRequestJson(
    title: String,
    location: String,
    isBusy: Boolean
  ): String {
    val inputText = buildString {
      appendLine("Calendar event title: ${title.trim().take(160)}")
      if (location.isNotBlank()) appendLine("Location: ${location.trim().take(100)}")
      append("Availability: ${if (isBusy) "Busy" else "Free"}")
    }
    val question = JSONObject().apply {
      put("type", "noul")
      put(
        "instructions",
        "Does this calendar event require uninterrupted focus or silence (such as a meeting, class, lecture, exam, interview, deep work, study session, doctor/appointment, or presentation) where phone distractions should be blocked? Return false for casual reminders, chores, birthdays, shopping, medication/pet reminders, or leisure."
      )
    }
    val questions = JSONObject().put(QUESTION_ID_FOCUS, question)
    return JSONObject().apply {
      put("model", MODEL_DECISION)
      put("input", inputText)
      put("questions", questions)
    }.toString()
  }

  /**
   * Parses `P(true)` (`noul`) from a `POST /v1beta/decisions` response JSON.
   */
  fun parseFocusDecisionProbability(responseJson: String): Double? {
    if (responseJson.isBlank()) return null
    return try {
      val root = JSONObject(responseJson)
      val promptFeedback = root.optJSONObject("prompt_feedback")
      if (promptFeedback != null && promptFeedback.optString("block_reason", "").isNotBlank()) {
        return null
      }
      val answers = root.optJSONObject("answers") ?: return null
      val ans = answers.optJSONObject(QUESTION_ID_FOCUS) ?: return null
      if (ans.optString("type") != "noul") return null
      if (!ans.has("noul")) return null
      val prob = ans.optDouble("noul", Double.NaN)
      if (prob.isNaN() || prob < 0.0 || prob > 1.0) null else prob
    } catch (_: Exception) {
      null
    }
  }

  fun isFocusedByProbability(
    probability: Double?,
    threshold: Double = FOCUS_PROBABILITY_THRESHOLD
  ): Boolean? = probability?.let { it >= threshold }

  /**
   * Classifies a calendar event via `gemini-decision-1` (`POST /v1beta/decisions`).
   * Returns `true` (focus event), `false` (non-focus), or `null` (offline/error -> fallback to rules).
   * Must be called on a background thread.
   */
  fun classifyCalendarEventFocus(
    apiKey: String,
    title: String,
    location: String,
    isBusy: Boolean
  ): Boolean? {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty() || title.isBlank()) return null
    val payload = buildCalendarDecisionRequestJson(title, location, isBusy)
    val response = postJson(
      endpoint = DECISIONS_V1BETA_ENDPOINT,
      apiKey = cleanKey,
      bodyJson = payload,
      connectTimeoutMs = DECISION_CONNECT_TIMEOUT_MS,
      readTimeoutMs = DECISION_READ_TIMEOUT_MS
    ) ?: return null
    val prob = parseFocusDecisionProbability(response)
    return isFocusedByProbability(prob)
  }

  private fun postJson(
    endpoint: String,
    apiKey: String,
    bodyJson: String,
    connectTimeoutMs: Int,
    readTimeoutMs: Int
  ): String? {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = connectTimeoutMs
        readTimeout = readTimeoutMs
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("x-goog-api-key", apiKey)
      }
      OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
        writer.write(bodyJson)
        writer.flush()
      }
      val code = conn.responseCode
      if (code !in 200..299) return null
      val stream = conn.inputStream ?: return null
      BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
    } catch (_: Exception) {
      null
    } finally {
      conn?.disconnect()
    }
  }
}
