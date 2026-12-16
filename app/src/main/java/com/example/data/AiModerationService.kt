package com.example.data

import android.graphics.Bitmap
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiModerationService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

private val URL_PATTERN = Regex(
    "(?i)\\b((https?://|www\\.)[\\w\\-]+(\\.[\\w\\-]+)+([\\w.,@?^=%&:/~+#\\-]*[\\w@?^=%&/~+#\\-])?)"
)

data class ModerationVerdict(
    val allowed: Boolean,
    val severity: String, // "safe", "warn", "block"
    val category: String,
    val reason: String,
    val containsSuspiciousLink: Boolean
)

data class IceBreakerPrompt(
    val category: String,
    val question: String
)

data class TranslationResult(
    val detectedLanguage: String,
    val translatedText: String
)

class AiModerationService {
    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "allowed" to Schema.boolean(description = "True if safe for an 18+ non-explicit anonymous chat platform; false if severe harassment, sexual exploitation, CSAM/minors, threats, scams, or hate speech"),
            "severity" to Schema.enumeration(
                values = listOf("safe", "warn", "block"),
                description = "Moderation action level"
            ),
            "category" to Schema.string(description = "Safety category or 'none'"),
            "reason" to Schema.string(description = "Short neutral explanation")
        )
    )

    private val iceBreakerSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.enumeration(
                values = listOf("Unpopular Opinion", "Fun Hypothetical", "Vibe Question"),
                description = "Type of conversation starter"
            ),
            "question" to Schema.string(description = "One engaging, non-sexual, creative icebreaker prompt under 150 characters")
        )
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Name of the detected source language, e.g., Thai, English, Hindi"),
            "translatedText" to Schema.string(description = "Natural conversational translation in the requested target language")
        )
    )

    private fun moderationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = moderationSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun iceBreakerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = iceBreakerSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun translationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = translationSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val fastTextModerationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = moderationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are a safety moderator for Strangerly, an anonymous social chat app for adults (18+). " +
                    "Allow normal friendly, casual, emotional, or playful conversation. " +
                    "Block hate speech, violent threats, explicit sexual solicitation/CSAM/minors, self-harm encouragement, doxxing, or phishing scams."
                )
            }
        )
    }

    private val primaryVisionModerationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = moderationConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You moderate user-uploaded photos before delivery in Strangerly. " +
                    "Block nudity, sexually explicit content, exploitation, minors in unsafe contexts, gore, or hate symbols. " +
                    "Allow everyday benign photos (food, pets, scenery, memes, selfies without nudity)."
                )
            }
        )
    }

    private val fallbackVisionModerationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = moderationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You moderate user-uploaded photos before delivery in Strangerly. " +
                    "Block nudity, sexually explicit content, exploitation, minors in unsafe contexts, gore, or hate symbols. " +
                    "Allow everyday benign photos (food, pets, scenery, memes, selfies without nudity)."
                )
            }
        )
    }

    private val primaryIceBreakerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = iceBreakerConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackIceBreakerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = iceBreakerConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = translationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are a fast, natural chat translator for Strangerly. " +
                    "Preserve tone, slang, emojis, and meaning accurately without adding commentary."
                )
            }
        )
    }

    private val fallbackTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = translationConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are a fast, natural chat translator for Strangerly. " +
                    "Preserve tone, slang, emojis, and meaning accurately without adding commentary."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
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
            Log.w(TAG, "Primary AI model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary AI model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun containsSuspiciousLink(text: String): Boolean {
        return URL_PATTERN.containsMatchIn(text)
    }

    suspend fun moderateText(text: String): Result<ModerationVerdict> {
        val hasLink = containsSuspiciousLink(text)
        // Fast-path: short benign messages without links or trigger terms can still be checked for risky patterns,
        // while we invoke Gemini AI moderation for links, longer messages, or flagged keywords.
        val lower = text.lowercase()
        val needsAiCheck = hasLink || text.length >= 24 || listOf(
            "kill", "die", "nude", "sex", "minor", "underage", "kid", "otp",
            "password", "bank", "upi", "scam", "fuck", "bitch", "rape", "hate"
        ).any { it in lower }

        if (!needsAiCheck) {
            return Result.success(
                ModerationVerdict(
                    allowed = true,
                    severity = "safe",
                    category = "none",
                    reason = "OK",
                    containsSuspiciousLink = false
                )
            )
        }

        return try {
            val jsonString = withTimeout(PRIMARY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                fastTextModerationModel.generateContentStream(
                    "Evaluate this chat message for safety:\n\"$text\""
                ).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonString)
            val allowed = json.optBoolean("allowed", true)
            val severity = json.optString("severity", if (allowed) "safe" else "block")
            val category = json.optString("category", "none")
            val reason = json.optString("reason", "")
            Result.success(
                ModerationVerdict(
                    allowed = allowed && severity != "block",
                    severity = severity,
                    category = category,
                    reason = reason,
                    containsSuspiciousLink = hasLink
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI text moderation failed", e)
            Result.failure(e)
        }
    }

    suspend fun moderateImage(bitmap: Bitmap, caption: String?): Result<ModerationVerdict> {
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    "Inspect this photo for Strangerly safety rules. Caption: ${caption.orEmpty()}. " +
                    "Block any nudity, sexual content, exploitation, gore, or minors in unsafe contexts."
                )
            }
            val jsonString = runWithFallback(
                primary = primaryVisionModerationModel,
                fallback = fallbackVisionModerationModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonString)
            val allowed = json.optBoolean("allowed", false)
            val severity = json.optString("severity", if (allowed) "safe" else "block")
            val category = json.optString("category", "none")
            val reason = json.optString("reason", "Photo did not pass safety review.")
            Result.success(
                ModerationVerdict(
                    allowed = allowed && severity != "block",
                    severity = severity,
                    category = category,
                    reason = reason,
                    containsSuspiciousLink = !caption.isNullOrBlank() && containsSuspiciousLink(caption)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI image moderation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateIceBreaker(
        sharedInterests: List<String>,
        languageCode: String,
        styleHint: String = "random"
    ): Result<IceBreakerPrompt> {
        return try {
            val langHint = when (languageCode) {
                "hi" -> "in natural Hindi (Devanagari)"
                "hinglish" -> "in casual Hinglish"
                else -> "in engaging English"
            }
            val styleInstruction = when (styleHint) {
                "unpopular_opinion" -> "Make it an intriguing, playful 'Unpopular Opinion' prompt that sparks fun debate."
                "hypothetical" -> "Make it a vivid 'Fun Hypothetical' ('Would you rather...' or 'If you woke up tomorrow...') scenario."
                else -> "Choose either a playful Unpopular Opinion, a Fun Hypothetical scenario, or a thoughtful Vibe Question."
            }
            val interestsHint = if (sharedInterests.isEmpty()) {
                "everyday life, pop culture, music, or fun hypotheticals"
            } else {
                sharedInterests.joinToString(", ")
            }
            val prompt = "Generate one safe, non-sexual conversation starter $langHint " +
                "for two strangers chatting anonymously who share interests in: $interestsHint. $styleInstruction"
            val jsonString = runWithFallback(
                primary = primaryIceBreakerModel,
                fallback = fallbackIceBreakerModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonString)
            val question = json.optString("question").trim()
            val category = json.optString("category", "Ice Breaker").ifBlank { "Ice Breaker" }
            if (question.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty icebreaker."))
            } else {
                Result.success(IceBreakerPrompt(category = category, question = question))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Icebreaker generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateText(
        text: String,
        targetLanguageName: String
    ): Result<TranslationResult> {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Nothing to translate"))
        }
        return try {
            val prompt = "Detect the language of this chat message and translate it naturally into $targetLanguageName. " +
                "If it is already in $targetLanguageName, polish it cleanly into $targetLanguageName while preserving tone and emojis.\n\n" +
                "Message: \"$cleanText\""
            val jsonString = runWithFallback(
                primary = primaryTranslationModel,
                fallback = fallbackTranslationModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(jsonString)
            val detected = json.optString("detectedLanguage", "Auto").ifBlank { "Auto" }
            val translated = json.optString("translatedText", "").trim()
            if (translated.isBlank()) {
                Result.failure(IllegalStateException("Translation returned empty text."))
            } else {
                Result.success(TranslationResult(detectedLanguage = detected, translatedText = translated))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(e)
        }
    }
}
