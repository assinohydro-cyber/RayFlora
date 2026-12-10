package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.TreatmentEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class PlantHealthDiagnosis(
    val detectedPlantName: String,
    val conditionName: String,
    val severity: String,
    val confidencePercent: Int,
    val symptomsObserved: List<String>,
    val likelyCause: String,
    val recommendedTreatmentName: String,
    val matchedTreatmentId: String?,
    val actionSteps: List<String>,
    val preventiveTip: String,
    val isSamplePreview: Boolean = false
)

interface LeafHealthAiRepository {
    suspend fun diagnoseLeaf(
        bitmap: Bitmap,
        plantSpeciesName: String?,
        availableTreatments: List<TreatmentEntity>
    ): PlantHealthDiagnosis
}

class PlantHealthAiRepository(private val appContext: Context) : LeafHealthAiRepository {
    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "detectedPlantName" to Schema.string(
                description = "Detected plant species or common name from the photo, e.g., Tomato, Monstera, Rose, Unknown Plant"
            ),
            "conditionName" to Schema.string(
                description = "Concise diagnosis title, e.g., Leafminer Larvae Trails, Nitrogen Deficiency, Spider Mite Damage, Healthy Foliage"
            ),
            "severity" to Schema.enumeration(
                values = listOf("Healthy", "Mild", "Moderate", "Severe"),
                description = "Severity level of the plant leaf issue"
            ),
            "confidencePercent" to Schema.integer(description = "Diagnostic confidence percentage from 1 to 100"),
            "symptomsObserved" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 visible leaf symptoms observed in the photo"
            ),
            "likelyCause" to Schema.string(
                description = "Detailed explanation of the root biological, pest, nutritional, or environmental cause"
            ),
            "recommendedTreatmentName" to Schema.string(
                description = "Exact name of the best matching treatment from the provided Global Treatment Library, or 'Balanced Care Monitoring' if healthy"
            ),
            "actionSteps" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 clear, actionable remediation steps to fix the issue"
            ),
            "preventiveTip" to Schema.string(description = "One concise practical tip to prevent recurrence")
        )
    )

    private fun createDiagnosisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = diagnosisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = createDiagnosisConfig(level)
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen rejects ThinkingLevel.MINIMAL with HTTP 400; LOW keeps latency bounded safely.
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun ensureFirebaseInitialized() {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(appContext)
            if (initialized == null || FirebaseApp.getApps(appContext).isEmpty()) {
                throw IllegalStateException(
                    "Firebase is not configured in this APK build (google_app_id resource missing). Export/rebuild after Firebase setup so app/google-services.json is included."
                )
            }
        }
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
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) hit transient error; failing over to $FALLBACK_MODEL_NAME", e)
            delay(FAILOVER_BACKOFF_MS)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun diagnoseLeaf(
        bitmap: Bitmap,
        plantSpeciesName: String?,
        availableTreatments: List<TreatmentEntity>
    ): PlantHealthDiagnosis {
        ensureFirebaseInitialized()
        val scaledBitmap = scaleBitmapForUpload(bitmap, maxDim = 1024)
        val librarySummary = if (availableTreatments.isEmpty()) {
            "No custom treatments defined."
        } else {
            availableTreatments.joinToString("\n") {
                "- ${it.name} (${it.treatmentCategory.label}): ${it.notes.ifBlank { it.dosageGuide }}"
            }
        }
        val speciesContext = plantSpeciesName?.let { "The user reports this plant is: $it." }
            ?: "Auto-detect the plant species from the photo and inspect every leaf carefully for pests, trails, spots, nutrient deficiencies, or environmental stress."

        val promptText = """
            You are an expert horticulturist and plant pathologist for RayFlora.
            Analyze the uploaded leaf/plant photograph to identify the plant and detect any pests (such as leafminers, aphids, spider mites, whiteflies), fungal diseases, nutrient deficiencies, watering stress, or light burn.
            $speciesContext

            User's Global Treatment Library:
            $librarySummary

            Provide a thorough explanation of the problem in `likelyCause`, clear visible signs in `symptomsObserved`, practical step-by-step fix instructions in `actionSteps`, and select the SINGLE best matching treatment name from the Global Treatment Library above for `recommendedTreatmentName` whenever an intervention helps. Return strict JSON matching the schema.
        """.trimIndent()

        val promptContent = content {
            image(scaledBitmap)
            text(promptText)
        }

        return try {
            val jsonText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonText.isBlank()) {
                throw IllegalStateException("AI model returned an empty diagnostic response.")
            }

            val json = JSONObject(jsonText)
            val recName = json.optString("recommendedTreatmentName", "Balanced Care Monitoring")
            val matched = availableTreatments.firstOrNull {
                it.name.equals(recName, ignoreCase = true) ||
                    recName.contains(it.name, ignoreCase = true) ||
                    it.name.contains(recName, ignoreCase = true)
            }

            val symptomsArr = json.optJSONArray("symptomsObserved")
            val symptoms = buildList {
                if (symptomsArr != null) {
                    for (i in 0 until symptomsArr.length()) add(symptomsArr.getString(i))
                }
            }
            val stepsArr = json.optJSONArray("actionSteps")
            val steps = buildList {
                if (stepsArr != null) {
                    for (i in 0 until stepsArr.length()) add(stepsArr.getString(i))
                }
            }

            val detectedPlant = json.optString("detectedPlantName", "").trim()
                .ifBlank { plantSpeciesName ?: "Detected Plant" }

            PlantHealthDiagnosis(
                detectedPlantName = detectedPlant,
                conditionName = json.optString("conditionName", "Leaf Diagnostic"),
                severity = json.optString("severity", "Mild"),
                confidencePercent = json.optInt("confidencePercent", 85).coerceIn(1, 100),
                symptomsObserved = symptoms,
                likelyCause = json.optString("likelyCause", ""),
                recommendedTreatmentName = matched?.name ?: recName,
                matchedTreatmentId = matched?.id,
                actionSteps = steps,
                preventiveTip = json.optString("preventiveTip", ""),
                isSamplePreview = false
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Leaf diagnostic timed out after fallback attempt", e)
            throw IllegalStateException("Plant diagnostic timed out while analyzing the photo. Please tap Retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Leaf diagnostic failed", e)
            if (isTransientAiFailure(e)) {
                throw IllegalStateException(
                    "The AI plant diagnostic service is temporarily busy. Please tap Retry in a moment.",
                    e
                )
            }
            throw e
        }
    }

    private fun scaleBitmapForUpload(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDim && h <= maxDim) return source
        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    companion object {
        private const val TAG = "PlantHealthAiRepo"
        private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 34_000L
        private const val FAILOVER_BACKOFF_MS = 600L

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
    }
}
