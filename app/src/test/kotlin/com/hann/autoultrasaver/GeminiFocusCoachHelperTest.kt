package com.hann.autoultrasaver

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiFocusCoachHelperTest {

  private fun sampleSnapshot() = FocusCoachSnapshot(
    todaySeconds = 4200L, // 70 min
    targetMinutes = 60,
    unlockCountToday = 48,
    streakDays = 5,
    focusScore = 72,
    weekAvgMinutes = 85,
    peakHour = 22,
    topApps = listOf("YouTube" to 32, "Instagram" to 21),
    catName = "Samira"
  )

  @Test
  fun normalizeModel_acceptsCurrentModelsAndReplacesDeprecated() {
    assertEquals("gemini-4-hydrogen", GeminiFocusCoachHelper.normalizeModel("gemini-4-hydrogen"))
    assertEquals("gemini-3.5-flash-lite", GeminiFocusCoachHelper.normalizeModel("gemini-3.5-flash-lite"))
    assertEquals("gemini-4-hydrogen", GeminiFocusCoachHelper.normalizeModel("gemini-2.5-flash"))
    assertEquals("gemini-4-hydrogen", GeminiFocusCoachHelper.normalizeModel("gemini-1.5-pro"))
    assertEquals("gemini-4-hydrogen", GeminiFocusCoachHelper.normalizeModel(""))
    assertEquals("gemini-4-hydrogen", GeminiFocusCoachHelper.normalizeModel(null))
  }

  @Test
  fun buildRequestBodyJson_conformsToInteractionsV1SchemaWithStoreFalse() {
    val jsonStr = GeminiFocusCoachHelper.buildRequestBodyJson(
      model = "gemini-4-hydrogen",
      snapshot = sampleSnapshot(),
      languageName = "Turkish"
    )
    val root = JSONObject(jsonStr)
    assertEquals("gemini-4-hydrogen", root.getString("model"))
    assertFalse(root.getBoolean("store"))
    assertTrue(root.getString("system_instruction").contains("Turkish"))
    assertTrue(root.getString("input").contains("YouTube (32m)"))
    assertTrue(root.getString("input").contains("22:00"))

    val rf = root.getJSONObject("response_format")
    assertEquals("text", rf.getString("type"))
    assertEquals("application/json", rf.getString("mime_type"))
    val required = rf.getJSONObject("schema").getJSONArray("required")
    assertEquals(4, required.length())
  }

  @Test
  fun extractModelOutputText_readsTrailingModelOutputAndIgnoresThoughtSteps() {
    val response = """
      {
        "id": "int_123",
        "status": "completed",
        "steps": [
          {
            "type": "thought",
            "summary": [{"type": "text", "text": "thinking..."}]
          },
          {
            "type": "model_output",
            "content": [
              {"type": "text", "text": "{\"summary\":\"Great job\","},
              {"type": "text", "text": "\"tips\":[\"Tip 1\",\"Tip 2\"],\"recommended_target_minutes\":55,\"motivation_quote\":\"Keep going!\"}"}
            ]
          }
        ]
      }
    """.trimIndent()
    val extracted = GeminiFocusCoachHelper.extractModelOutputText(response)
    assertNotNull(extracted)
    val advice = GeminiFocusCoachHelper.parseCoachAdvice(extracted!!, fallbackTargetMinutes = 60)
    assertNotNull(advice)
    assertEquals("Great job", advice!!.summary)
    assertEquals(listOf("Tip 1", "Tip 2"), advice.tips)
    assertEquals(55, advice.recommendedTargetMinutes)
    assertEquals("Keep going!", advice.motivationQuote)
  }

  @Test
  fun parseCoachAdvice_stripsCodeFencesAndClampsTargetToMultipleOfFive() {
    val fenced = """
      ```json
      {
        "summary": "Balanced day.",
        "tips": ["Mute social apps at 22:00", "Take a 5m break"],
        "recommended_target_minutes": 999,
        "motivation_quote": "Small steps count."
      }
      ```
    """.trimIndent()
    val advice = GeminiFocusCoachHelper.parseCoachAdvice(fenced, fallbackTargetMinutes = 60)
    assertNotNull(advice)
    assertEquals(480, advice!!.recommendedTargetMinutes)
    assertEquals(2, advice.tips.size)
  }

  @Test
  fun parseCoachAdvice_returnsNullOnMalformedOrIncompleteJson() {
    assertNull(GeminiFocusCoachHelper.parseCoachAdvice("not json", 60))
    assertNull(GeminiFocusCoachHelper.parseCoachAdvice("""{"summary":"","tips":[]}""", 60))
  }

  @Test
  fun serializeAndDeserializeAdvice_roundTripsCleanly() {
    val original = FocusCoachAdvice(
      summary = "You beat your 7-day average today.",
      tips = listOf("Keep Mindful Pause on for Instagram", "Enable Wind-Down at 22:00"),
      recommendedTargetMinutes = 65,
      motivationQuote = "Samira is proud of your focus!",
      modelUsed = GeminiFocusCoachHelper.MODEL_FAST
    )
    val json = GeminiFocusCoachHelper.serializeAdviceToJson(original)
    val restored = GeminiFocusCoachHelper.deserializeAdviceFromJson(json, fallbackTargetMinutes = 60)
    assertEquals(original, restored)
  }

  @Test
  fun requestCoaching_missingKeyReturnsMissingApiKeyWithoutNetworkCall() {
    val res = GeminiFocusCoachHelper.requestCoaching(
      apiKey = "   ",
      model = GeminiFocusCoachHelper.MODEL_DEFAULT,
      snapshot = sampleSnapshot(),
      languageName = "English"
    )
    assertEquals(FocusCoachResult.MissingApiKey, res)
  }

  @Test
  fun buildTtsRequestBodyJson_usesGemini38FlashLiteTtsWavAndSpeechMetadata() {
    val jsonStr = GeminiMediaDecisionHelper.buildTtsRequestBodyJson(
      text = "Calculus Exam in Room 204",
      voice = "Kore"
    )
    val root = JSONObject(jsonStr)
    assertEquals("gemini-3.8-flash-lite-tts", root.getString("model"))
    assertFalse(root.getBoolean("store"))
    val rf = root.getJSONObject("response_format")
    assertEquals("audio", rf.getString("type"))
    assertEquals("audio/wav", rf.getString("mime_type"))
    assertEquals(24000, rf.getInt("sample_rate"))
    val speechCfg = root.getJSONObject("generation_config").getJSONArray("speech_config").getJSONObject(0)
    assertEquals("Kore", speechCfg.getString("voice"))
    val textBlock = root.getJSONArray("input").getJSONObject(0).getJSONArray("content").getJSONObject(0)
    assertEquals("Calculus Exam in Room 204", textBlock.getString("text"))
    assertEquals("speech_metadata", textBlock.getJSONArray("annotations").getJSONObject(0).getString("type"))
  }

  @Test
  fun extractAudioBase64_readsAudioFromTrailingModelOutputStep() {
    val resp = """
      {
        "id": "int_tts_1",
        "status": "completed",
        "steps": [
          {
            "type": "model_output",
            "content": [
              {"type": "audio", "mime_type": "audio/wav", "data": "UklGRiQAAABXQVZF"}
            ]
          }
        ]
      }
    """.trimIndent()
    assertEquals("UklGRiQAAABXQVZF", GeminiMediaDecisionHelper.extractAudioBase64(resp))
    assertNull(GeminiMediaDecisionHelper.extractAudioBase64("""{"steps":[]}"""))
  }

  @Test
  fun buildCalendarDecisionRequestAndParseProbability_conformsToDecisionsV1Beta() {
    val req = JSONObject(
      GeminiMediaDecisionHelper.buildCalendarDecisionRequestJson(
        title = "Q4 Architecture Review",
        location = "Room B",
        isBusy = true
      )
    )
    assertEquals("gemini-decision-1", req.getString("model"))
    assertTrue(req.getString("input").contains("Q4 Architecture Review"))
    val q = req.getJSONObject("questions").getJSONObject("needs_focus")
    assertEquals("noul", q.getString("type"))

    val respFocus = """{"answers":{"needs_focus":{"type":"noul","noul":0.92,"confidence":0.92}}}"""
    val probFocus = GeminiMediaDecisionHelper.parseFocusDecisionProbability(respFocus)
    assertNotNull(probFocus)
    assertEquals(true, GeminiMediaDecisionHelper.isFocusedByProbability(probFocus))

    val respCasual = """{"answers":{"needs_focus":{"type":"noul","noul":0.14,"confidence":0.86}}}"""
    val probCasual = GeminiMediaDecisionHelper.parseFocusDecisionProbability(respCasual)
    assertEquals(false, GeminiMediaDecisionHelper.isFocusedByProbability(probCasual))

    val respBlocked = """{"prompt_feedback":{"block_reason":"SAFETY"},"answers":{}}"""
    assertNull(GeminiMediaDecisionHelper.parseFocusDecisionProbability(respBlocked))
  }

  @Test
  fun calendarFocusRule_usesAiDecisionWhenPresentAndRespectsExclusions() {
    val now = 1_700_000_000_000L
    val casualBusy = CalendarEventOccurrence(
      eventId = 1L,
      calendarId = 1L,
      title = "Feed Samira",
      location = "Home",
      calendarName = "Personal",
      calendarColor = 0,
      startMs = now,
      endMs = now + 1_800_000L,
      allDay = false,
      availability = 0, // AVAILABILITY_BUSY
      isDeclined = false
    )
    val key = GeminiMediaDecisionHelper.cacheKeyForEvent("Feed Samira", "Home", true)
    // Without AI, matchBusy=true treats casual busy reminder as focus
    assertTrue(CalendarFocusHelper.matchesFocusRule(casualBusy, matchBusy = true))
    // With Gemini Decision 1 returning false, casual busy reminder is skipped
    assertFalse(
      CalendarFocusHelper.matchesFocusRule(
        casualBusy,
        matchBusy = true,
        aiDecisions = mapOf(key to false)
      )
    )
    // Explicit user exclusion always wins even if AI says true
    assertFalse(
      CalendarFocusHelper.matchesFocusRule(
        casualBusy,
        matchBusy = true,
        excludeKeywords = listOf("samira"),
        aiDecisions = mapOf(key to true)
      )
    )
  }
}
