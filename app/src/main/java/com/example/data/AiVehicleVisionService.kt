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

private const val TAG = "AiVehicleVision"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiVehicleVisionService {

    private val identificationSchema = Schema.obj(
        properties = mapOf(
            "brand" to Schema.string(description = "Identified vehicle brand/make, or 'Not identifiable'"),
            "model" to Schema.string(description = "Identified vehicle model, or 'Not identifiable'"),
            "variant" to Schema.string(description = "Specific trim/variant if identifiable from badges/features, else 'Not identifiable'"),
            "approximateCondition" to Schema.enumeration(
                values = listOf("Excellent", "Good", "Fair", "Needs Attention", "Unable to Assess"),
                description = "Overall approximate visible vehicle condition combining photos and customer notes"
            ),
            "visibleOdometerReading" to Schema.string(description = "Exact km reading visible in odometer photo, or 'Not visible'"),
            "confidence" to Schema.enumeration(
                values = listOf("High", "Medium", "Low"),
                description = "Confidence level of visual vehicle identification"
            ),
            "inspectionNotes" to Schema.string(description = "Concise factual observations of exterior body, glass, tyres, odometer consistency, and missing photo angles. Do NOT invent market prices.")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = identificationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; trying fallback", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; trying fallback", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun identifyVehicle(
        photos: List<Pair<PhotoSlot, Bitmap>>,
        manufacturingYear: Int?,
        kilometresDriven: Int?,
        customerCondition: String?,
        vehicleSummaryHint: String?
    ): Result<AiVehicleIdentificationResult> {
        if (photos.isEmpty()) {
            return Result.failure(IllegalArgumentException("Add at least one vehicle photo to run AI identification."))
        }

        return try {
            val prompt = content {
                text(
                    buildString {
                        appendLine("You are Seagull Enterprise Private Finance's vehicle visual inspection assistant.")
                        appendLine("Analyze the attached vehicle photographs together with customer-entered details.")
                        appendLine("Identify: Vehicle Brand, Vehicle Model, Vehicle Variant (only if visually identifiable), Approximate Vehicle Condition, visible odometer reading (if an odometer image is provided), and factual visual inspection notes.")
                        appendLine("STRICT RULE: Do NOT estimate, guess, or invent any market price, resale value, loan amount, EMI, or interest rate. Only report observable vehicle identity and condition.")
                        appendLine("Customer-entered context (optional hints):")
                        appendLine("- Vehicle summary hint: ${vehicleSummaryHint?.ifBlank { "Not provided" } ?: "Not provided"}")
                        appendLine("- Manufacturing year: ${manufacturingYear?.toString() ?: "Not provided"}")
                        appendLine("- Kilometres driven: ${kilometresDriven?.toString() ?: "Not provided"}")
                        appendLine("- Customer self-reported condition: ${customerCondition?.ifBlank { "Not provided" } ?: "Not provided"}")
                        appendLine("Attached photo slots:")
                        photos.forEachIndexed { idx, (slot, _) ->
                            appendLine("${idx + 1}. ${slot.title}")
                        }
                    }
                )
                photos.take(6).forEach { (slot, bitmap) ->
                    text("Photo slot: ${slot.title}")
                    image(bitmap)
                }
            }

            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(IllegalStateException("AI model returned an empty response."))
            }

            val json = JSONObject(jsonText)
            Result.success(
                AiVehicleIdentificationResult(
                    brand = json.optString("brand", "Not identifiable").ifBlank { "Not identifiable" },
                    model = json.optString("model", "Not identifiable").ifBlank { "Not identifiable" },
                    variant = json.optString("variant", "Not identifiable").ifBlank { "Not identifiable" },
                    approximateCondition = json.optString("approximateCondition", "Unable to Assess"),
                    visibleOdometerReading = json.optString("visibleOdometerReading", "Not visible"),
                    confidence = json.optString("confidence", "Low"),
                    inspectionNotes = json.optString("inspectionNotes", "Visual inspection completed.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI vehicle identification timed out", e)
            Result.failure(Exception("AI analysis timed out. Please try again with fewer or clearer photos.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI vehicle identification failed", e)
            Result.failure(e)
        }
    }
}
