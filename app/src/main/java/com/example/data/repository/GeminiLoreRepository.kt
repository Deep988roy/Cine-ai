package com.example.data.repository

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiLoreRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiMoodPick(
    val titleId: String,
    val title: String,
    val reason: String,
    val mediaKind: String
)

class GeminiLoreRepository {

    private val loreSystemInstruction = content {
        text(
            "You are the CinePulse AI Lore Companion. Deliver vivid, concise, spoiler-safe " +
                "world-building lore, character insights, and episode recaps for AI cinema and " +
                "audio dramas. Keep responses engaging, structured in short paragraphs, under 180 words."
        )
    }

    private fun createLoreModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = loreSystemInstruction
        )

    private val primaryLoreModel by lazy {
        createLoreModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackLoreModel by lazy {
        createLoreModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val picksSchema = Schema.obj(
        properties = mapOf(
            "moodSummary" to Schema.string(description = "One-line cinematic mood summary"),
            "picks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "titleId" to Schema.string(description = "Catalog ID from the provided list"),
                        "title" to Schema.string(description = "Exact title"),
                        "reason" to Schema.string(description = "Why this matches the user's mood"),
                        "mediaKind" to Schema.enumeration(listOf("MOVIE", "AUDIO"))
                    )
                ),
                description = "Top 3 curated picks"
            )
        )
    )

    private fun picksConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = picksSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPicksModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = picksConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPicksModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = picksConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamLore(title: String, synopsis: String, question: String?): Flow<String> = flow {
        val promptText = if (question.isNullOrBlank()) {
            "Generate immersive world-building lore, key themes, and a spoiler-free viewing guide for '$title'. Synopsis: $synopsis"
        } else {
            "Regarding '$title' ($synopsis), answer the viewer's question clearly and creatively: $question"
        }

        runWithFallback(primaryLoreModel, fallbackLoreModel) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty lore response.")
            }
        }
    }

    suspend fun getMoodRecommendations(
        moodQuery: String,
        catalogSummary: String
    ): Pair<String, List<AiMoodPick>> {
        val prompt = """
            User mood or request: "$moodQuery"
            Available CinePulse AI catalog items:
            $catalogSummary
            Pick the best 3 matching titles using exact titleId values from the catalog above.
        """.trimIndent()

        val jsonString = runWithFallback(primaryPicksModel, fallbackPicksModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty recommendation payload.")
        }

        val root = JSONObject(jsonString)
        val moodSummary = root.optString("moodSummary", "Curated for your session")
        val picksJson = root.getJSONArray("picks")
        val picks = buildList {
            for (i in 0 until picksJson.length()) {
                val obj = picksJson.getJSONObject(i)
                add(
                    AiMoodPick(
                        titleId = obj.getString("titleId"),
                        title = obj.getString("title"),
                        reason = obj.getString("reason"),
                        mediaKind = obj.optString("mediaKind", "MOVIE")
                    )
                )
            }
        }
        return moodSummary to picks
    }
}
