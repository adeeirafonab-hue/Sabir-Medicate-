package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.db.MedicineEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class DecodedMedicineItem(
    val prescribedName: String,
    val genericSalt: String,
    val dosage: String,
    val frequency: String,
    val duration: String,
    val pharmacistNote: String,
    val matchingInStock: List<MedicineEntity> = emptyList()
)

data class PrescriptionDecodeResult(
    val doctorOrClinic: String,
    val patientSummary: String,
    val medicines: List<DecodedMedicineItem>,
    val safetyWarnings: List<String>
)

data class SaltSubstituteResult(
    val queriedMedicine: String,
    val genericSalt: String,
    val therapeuticClass: String,
    val commonStrengths: String,
    val marketSubstitutes: List<String>,
    val pharmacistAdvice: String,
    val inStockMatches: List<MedicineEntity>
)

class GeminiPharmacyService {

    companion object {
        private const val TAG = "GeminiPharmacyService"
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun resolveApiKey(): String {
        val key = BuildConfig.GEMINI_API_KEY.trim()
        if (key.isBlank() || key == "MY_GEMINI_API_KEY") {
            throw IllegalStateException(
                "Gemini API key is not configured yet. Please add GEMINI_API_KEY in the Secrets panel in AI Studio and rebuild."
            )
        }
        return key
    }

    suspend fun decodePrescription(
        bitmap: Bitmap,
        localInventory: List<MedicineEntity>
    ): Result<PrescriptionDecodeResult> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = resolveApiKey()
            val base64Jpeg = compressBitmapToBase64(bitmap)

            val promptText = """
                You are an expert clinical pharmacist assisting a licensed Indian pharmacy owner at Sabir Medicate.
                Carefully decode this handwritten or printed doctor prescription photo.
                Return ONLY a valid JSON object matching this exact structure:
                {
                  "doctorOrClinic": "Doctor/Clinic name if legible or Unknown",
                  "patientSummary": "Brief summary of prescription intent or age/notes if visible",
                  "medicines": [
                    {
                      "prescribedName": "Brand or drug name written",
                      "genericSalt": "Active pharmaceutical salt composition",
                      "dosage": "Strength e.g. 500mg, 10ml",
                      "frequency": "e.g. 1-0-1 after meals",
                      "duration": "e.g. 5 days",
                      "pharmacistNote": "Any legibility doubt or dispensing tip"
                    }
                  ],
                  "safetyWarnings": ["List any illegible lines, drug interactions, or verification reminders"]
                }
                If any handwriting is ambiguous, explicitly mark it in pharmacistNote and safetyWarnings so the pharmacist verifies before dispensing.
            """.trimIndent()

            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptText))
                put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", base64Jpeg)
                    )
                )
            }

            val rawJson = callGeminiWithFailover(apiKey, parts)
            val parsed = JSONObject(rawJson)
            val medsArr = parsed.optJSONArray("medicines") ?: JSONArray()
            val decodedList = mutableListOf<DecodedMedicineItem>()
            for (i in 0 until medsArr.length()) {
                val obj = medsArr.getJSONObject(i)
                val pName = obj.optString("prescribedName", "Unknown Medicine")
                val salt = obj.optString("genericSalt", "")
                val matches = findLocalMatches(pName, salt, localInventory)
                decodedList.add(
                    DecodedMedicineItem(
                        prescribedName = pName,
                        genericSalt = salt,
                        dosage = obj.optString("dosage", "Verify strength"),
                        frequency = obj.optString("frequency", "As directed"),
                        duration = obj.optString("duration", "—"),
                        pharmacistNote = obj.optString("pharmacistNote", ""),
                        matchingInStock = matches
                    )
                )
            }
            val warnArr = parsed.optJSONArray("safetyWarnings") ?: JSONArray()
            val warnings = (0 until warnArr.length()).map { warnArr.getString(it) }

            PrescriptionDecodeResult(
                doctorOrClinic = parsed.optString("doctorOrClinic", "Not legible"),
                patientSummary = parsed.optString("patientSummary", "Review all decoded items carefully."),
                medicines = decodedList,
                safetyWarnings = warnings
            )
        }
    }

    suspend fun lookupSaltSubstitutes(
        brandQuery: String,
        localInventory: List<MedicineEntity>
    ): Result<SaltSubstituteResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = brandQuery.trim()
            require(cleanQuery.isNotBlank()) { "Enter a medicine brand or salt name." }
            val apiKey = resolveApiKey()

            val promptText = """
                You are an expert Indian pharmacy assistant for Sabir Medicate.
                The owner is looking for exact same-salt substitutes for: "$cleanQuery".
                Return ONLY a valid JSON object matching this exact structure:
                {
                  "queriedMedicine": "$cleanQuery",
                  "genericSalt": "Exact generic salt composition with standard strength",
                  "therapeuticClass": "Clinical category e.g. Antibiotic / Antipyretic / PPI",
                  "commonStrengths": "Available standard strengths e.g. 500mg, 650mg",
                  "marketSubstitutes": ["5 to 8 popular equivalent Indian pharmacy brands with identical salt"],
                  "pharmacistAdvice": "Important dispensing advice, contraindications, or schedule H reminder"
                }
            """.trimIndent()

            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptText))
            }

            val rawJson = callGeminiWithFailover(apiKey, parts)
            val parsed = JSONObject(rawJson)
            val salt = parsed.optString("genericSalt", "")
            val subsArr = parsed.optJSONArray("marketSubstitutes") ?: JSONArray()
            val subs = (0 until subsArr.length()).map { subsArr.getString(it) }
            val inStockMatches = findLocalMatches(cleanQuery, salt, localInventory)

            SaltSubstituteResult(
                queriedMedicine = parsed.optString("queriedMedicine", cleanQuery),
                genericSalt = salt,
                therapeuticClass = parsed.optString("therapeuticClass", "General Medicine"),
                commonStrengths = parsed.optString("commonStrengths", "Check pack"),
                marketSubstitutes = subs,
                pharmacistAdvice = parsed.optString("pharmacistAdvice", "Verify strength & dosage before dispensing."),
                inStockMatches = inStockMatches
            )
        }
    }

    private fun callGeminiWithFailover(apiKey: String, parts: JSONArray): String {
        val primaryAttempt = runCatching {
            executeGeminiRequest(apiKey, PRIMARY_MODEL, "LOW", parts)
        }
        primaryAttempt.onSuccess { return it }

        val primaryErr = primaryAttempt.exceptionOrNull()
        Log.w(TAG, "Primary model $PRIMARY_MODEL failed; trying fallback $FALLBACK_MODEL", primaryErr)
        val msg = primaryErr?.message.orEmpty()
        val isTransient = msg.contains("429") || msg.contains("503") || msg.contains("504") ||
            msg.contains("404") || msg.contains("timeout", ignoreCase = true) ||
            msg.contains("overloaded", ignoreCase = true)
        if (!isTransient && (msg.contains("400") || msg.contains("401") || msg.contains("403"))) {
            throw primaryErr ?: IllegalStateException("Gemini API request failed.")
        }
        return executeGeminiRequest(apiKey, FALLBACK_MODEL, "MINIMAL", parts)
    }

    private fun executeGeminiRequest(
        apiKey: String,
        modelName: String,
        thinkingLevel: String,
        parts: JSONArray
    ): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", parts)
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("maxOutputTokens", 4096)
                    put(
                        "thinkingConfig",
                        JSONObject().put("thinkingLevel", thinkingLevel)
                    )
                }
            )
        }

        val reqBody = bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(url).post(reqBody).build()

        client.newCall(request).execute().use { response ->
            val respStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching {
                    JSONObject(respStr).optJSONObject("error")?.optString("message")
                }.getOrNull() ?: "HTTP ${response.code}"
                throw IllegalStateException("Gemini API error (${response.code}): $errMsg")
            }
            val root = JSONObject(respStr)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Gemini returned no response candidates.")
            val content = candidates.getJSONObject(0).optJSONObject("content")
                ?: throw IllegalStateException("Gemini returned empty content.")
            val respParts = content.optJSONArray("parts")
                ?: throw IllegalStateException("Gemini returned no text parts.")

            val textBuilder = StringBuilder()
            for (i in 0 until respParts.length()) {
                val part = respParts.getJSONObject(i)
                if (!part.optBoolean("thought", false)) {
                    textBuilder.append(part.optString("text", ""))
                }
            }
            val cleaned = textBuilder.toString().trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            if (cleaned.isBlank()) throw IllegalStateException("Gemini returned an empty answer.")
            return cleaned
        }
    }

    private fun compressBitmapToBase64(bitmap: Bitmap): String {
        val maxDim = 1280
        val scaled = if (bitmap.width > maxDim || bitmap.height > maxDim) {
            val ratio = maxDim.toFloat() / maxOf(bitmap.width, bitmap.height)
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun findLocalMatches(
        brand: String,
        salt: String,
        inventory: List<MedicineEntity>
    ): List<MedicineEntity> {
        val tokens = (salt.split("+", ",", "/", " ") + brand.split(" "))
            .map { it.trim().lowercase() }
            .filter { it.length >= 4 && !it.all { ch -> ch.isDigit() } && it !in setOf("tablet", "capsule", "syrup", "strip", "drops", "injection") }
            .distinct()
        if (tokens.isEmpty()) return emptyList()
        return inventory.filter { med ->
            med.quantityStrips > 0 && tokens.any { token ->
                med.saltComposition.lowercase().contains(token) ||
                    med.name.lowercase().contains(token)
            }
        }.take(5)
    }
}
