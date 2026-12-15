package com.hann.autoultrasaver

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class FocusCoachSnapshot(
  val todaySeconds: Long,
  val targetMinutes: Int,
  val unlockCountToday: Int,
  val streakDays: Int,
  val focusScore: Int,
  val weekAvgMinutes: Int,
  val peakHour: Int?,
  val topApps: List<Pair<String, Int>>,
  val catName: String
)

data class FocusCoachAdvice(
  val summary: String,
  val tips: List<String>,
  val recommendedTargetMinutes: Int,
  val motivationQuote: String,
  val modelUsed: String = GeminiFocusCoachHelper.MODEL_DEFAULT
)

sealed class FocusCoachResult {
  data class Success(val advice: FocusCoachAdvice) : FocusCoachResult()
  data object MissingApiKey : FocusCoachResult()
  data object InvalidApiKey : FocusCoachResult()
  data object RateLimited : FocusCoachResult()
  data class Error(val detail: String) : FocusCoachResult()
}

/**
 * Privacy-first on-demand Gemini API client for FocusLock's "Samira AI Focus Coach".
 * Uses the stable Gemini Interactions API (`POST /v1/interactions`) with `store: false`
 * and structured JSON output (`response_format`).
 */
object GeminiFocusCoachHelper {
  const val INTERACTIONS_ENDPOINT = "https://generativelanguage.googleapis.com/v1/interactions"
  const val AI_STUDIO_KEY_URL = "https://aistudio.google.com/apikey"

  const val MODEL_DEFAULT = "gemini-4-hydrogen"
  const val MODEL_FAST = "gemini-3.5-flash-lite"
  val SUPPORTED_MODELS = listOf(MODEL_DEFAULT, MODEL_FAST)

  private const val CONNECT_TIMEOUT_MS = 15_000
  private const val READ_TIMEOUT_MS = 30_000
  private const val MIN_TARGET_MIN = 15
  private const val MAX_TARGET_MIN = 480

  fun normalizeModel(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed in SUPPORTED_MODELS) trimmed else MODEL_DEFAULT
  }

  fun buildSystemInstruction(languageName: String, catName: String): String {
    val mascot = catName.ifBlank { "Samira" }
    return "You are $mascot, the warm, concise AI focus coach inside the FocusLock Android app. " +
      "Analyze the user's screen-time summary and return practical, realistic digital wellbeing advice. " +
      "Respond strictly in $languageName. Never invent metrics not provided. Keep tips short (under 110 characters each) and actionable."
  }

  fun buildUserPrompt(snapshot: FocusCoachSnapshot): String {
    val todayMin = (snapshot.todaySeconds / 60L).toInt()
    val appsText = if (snapshot.topApps.isEmpty()) {
      "none recorded"
    } else {
      snapshot.topApps.take(5).joinToString(", ") { (name, min) -> "$name (${min}m)" }
    }
    val peakText = snapshot.peakHour?.let { String.format("%02d:00", it) } ?: "unknown"
    return buildString {
      appendLine("User FocusLock daily & weekly metrics:")
      appendLine("- Today's screen time: $todayMin min (daily goal: ${snapshot.targetMinutes} min)")
      appendLine("- 7-day average: ${snapshot.weekAvgMinutes} min/day")
      appendLine("- Phone unlocks today: ${snapshot.unlockCountToday}")
      appendLine("- Peak usage hour: $peakText")
      appendLine("- Current streak: ${snapshot.streakDays} days, Focus Score: ${snapshot.focusScore}/100")
      appendLine("- Top apps today: $appsText")
      append("Return a brief 2-sentence summary, 3 tailored actionable tips, a realistic recommended_target_minutes (multiple of 5 between 15 and 480), and a 1-sentence motivation_quote.")
    }
  }

  fun buildRequestBodyJson(
    model: String,
    snapshot: FocusCoachSnapshot,
    languageName: String
  ): String {
    val safeModel = normalizeModel(model)
    val schema = JSONObject().apply {
      put("type", "object")
      put(
        "properties",
        JSONObject().apply {
          put("summary", JSONObject().put("type", "string"))
          put(
            "tips",
            JSONObject().apply {
              put("type", "array")
              put("items", JSONObject().put("type", "string"))
              put("minItems", 2)
              put("maxItems", 4)
            }
          )
          put("recommended_target_minutes", JSONObject().put("type", "integer"))
          put("motivation_quote", JSONObject().put("type", "string"))
        }
      )
      put(
        "required",
        JSONArray().apply {
          put("summary")
          put("tips")
          put("recommended_target_minutes")
          put("motivation_quote")
        }
      )
    }

    val responseFormat = JSONObject().apply {
      put("type", "text")
      put("mime_type", "application/json")
      put("schema", schema)
    }

    val root = JSONObject().apply {
      put("model", safeModel)
      put("system_instruction", buildSystemInstruction(languageName, snapshot.catName))
      put("input", buildUserPrompt(snapshot))
      put("store", false)
      put("response_format", responseFormat)
    }
    return root.toString()
  }

  /**
   * Extracts the trailing `model_output` text from a Gemini Interactions API v1 response JSON,
   * matching the official SDK `output_text` behavior.
   */
  fun extractModelOutputText(interactionJson: String): String? {
    if (interactionJson.isBlank()) return null
    return try {
      val root = JSONObject(interactionJson)
      val steps = root.optJSONArray("steps") ?: return null
      val trailingTexts = mutableListOf<String>()
      for (i in steps.length() - 1 downTo 0) {
        val step = steps.optJSONObject(i) ?: continue
        val stepType = step.optString("type", "")
        if (stepType == "model_output") {
          val content = step.optJSONArray("content") ?: continue
          val stepParts = mutableListOf<String>()
          for (j in 0 until content.length()) {
            val part = content.optJSONObject(j) ?: continue
            if (part.optString("type") == "text") {
              val t = part.optString("text", "")
              if (t.isNotEmpty()) stepParts.add(t)
            }
          }
          if (stepParts.isNotEmpty()) {
            trailingTexts.add(0, stepParts.joinToString(""))
          }
        } else if (trailingTexts.isNotEmpty()) {
          break
        }
      }
      trailingTexts.joinToString("").trim().ifEmpty { null }
    } catch (_: Exception) {
      null
    }
  }

  fun parseCoachAdvice(
    rawText: String,
    fallbackTargetMinutes: Int,
    modelUsed: String = MODEL_DEFAULT
  ): FocusCoachAdvice? {
    val cleaned = stripCodeFences(rawText).trim()
    if (cleaned.isBlank()) return null
    return try {
      val obj = JSONObject(cleaned)
      val summary = obj.optString("summary", "").trim()
      val quote = obj.optString("motivation_quote", "").trim()
      val tipsArr = obj.optJSONArray("tips")
      val tips = mutableListOf<String>()
      if (tipsArr != null) {
        for (i in 0 until tipsArr.length()) {
          val item = tipsArr.optString(i, "").trim()
          if (item.isNotEmpty()) tips.add(item)
        }
      }
      if (summary.isEmpty() || tips.isEmpty()) return null
      val rawTarget = obj.optInt("recommended_target_minutes", fallbackTargetMinutes)
      val clamped = rawTarget.coerceIn(MIN_TARGET_MIN, MAX_TARGET_MIN)
      val roundedTarget = ((clamped + 2) / 5) * 5
      FocusCoachAdvice(
        summary = summary,
        tips = tips.take(4),
        recommendedTargetMinutes = roundedTarget.coerceIn(MIN_TARGET_MIN, MAX_TARGET_MIN),
        motivationQuote = quote,
        modelUsed = normalizeModel(modelUsed)
      )
    } catch (_: Exception) {
      null
    }
  }

  fun serializeAdviceToJson(advice: FocusCoachAdvice): String {
    return JSONObject().apply {
      put("summary", advice.summary)
      put("tips", JSONArray(advice.tips))
      put("recommended_target_minutes", advice.recommendedTargetMinutes)
      put("motivation_quote", advice.motivationQuote)
      put("model_used", advice.modelUsed)
    }.toString()
  }

  fun deserializeAdviceFromJson(jsonStr: String?, fallbackTargetMinutes: Int): FocusCoachAdvice? {
    if (jsonStr.isNullOrBlank()) return null
    return try {
      val obj = JSONObject(jsonStr)
      val modelUsed = obj.optString("model_used", MODEL_DEFAULT)
      parseCoachAdvice(jsonStr, fallbackTargetMinutes, modelUsed)
    } catch (_: Exception) {
      null
    }
  }

  private fun stripCodeFences(raw: String): String {
    val trimmed = raw.trim()
    if (!trimmed.startsWith("```")) return trimmed
    val firstNewline = trimmed.indexOf('\n')
    if (firstNewline < 0) return trimmed
    val body = trimmed.substring(firstNewline + 1)
    return if (body.trimEnd().endsWith("```")) {
      body.trimEnd().removeSuffix("```").trim()
    } else {
      body.trim()
    }
  }

  /**
   * Executes a blocking network call to Gemini Interactions API v1.
   * Must always be called from a background thread (e.g. `Dispatchers.IO` or `BackgroundWork.run`).
   */
  fun requestCoaching(
    apiKey: String,
    model: String,
    snapshot: FocusCoachSnapshot,
    languageName: String
  ): FocusCoachResult {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) return FocusCoachResult.MissingApiKey
    val safeModel = normalizeModel(model)
    val payload = buildRequestBodyJson(safeModel, snapshot, languageName)
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(INTERACTIONS_ENDPOINT).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        doOutput = true
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("x-goog-api-key", cleanKey)
      }
      OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
        writer.write(payload)
        writer.flush()
      }
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val responseText = if (stream != null) {
        BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
      } else {
        ""
      }
      when {
        code == 401 || code == 403 -> FocusCoachResult.InvalidApiKey
        code == 429 -> FocusCoachResult.RateLimited
        code !in 200..299 -> {
          val msg = extractErrorMessage(responseText) ?: "HTTP $code"
          if (code == 400 && msg.contains("API key", ignoreCase = true)) {
            FocusCoachResult.InvalidApiKey
          } else {
            FocusCoachResult.Error(msg)
          }
        }
        else -> {
          val outputText = extractModelOutputText(responseText)
            ?: return FocusCoachResult.Error("Empty model output")
          val advice = parseCoachAdvice(outputText, snapshot.targetMinutes, safeModel)
            ?: return FocusCoachResult.Error("Invalid structured response")
          FocusCoachResult.Success(advice)
        }
      }
    } catch (e: Exception) {
      FocusCoachResult.Error(e.message ?: "Network error")
    } finally {
      conn?.disconnect()
    }
  }

  private fun extractErrorMessage(errorJson: String): String? {
    if (errorJson.isBlank()) return null
    return try {
      val root = JSONObject(errorJson)
      root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
      null
    }
  }
}
