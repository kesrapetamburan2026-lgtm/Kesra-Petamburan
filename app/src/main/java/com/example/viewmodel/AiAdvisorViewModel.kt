package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAdvisorViewModel"
private const val PRIMARY_TIMEOUT_MS = 45_000L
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

sealed interface AiAdvisorUiState {
    data object Idle : AiAdvisorUiState
    data class Loading(val promptTitle: String) : AiAdvisorUiState
    data class Streaming(val promptTitle: String, val text: String) : AiAdvisorUiState
    data class Success(val promptTitle: String, val text: String, val usedFallback: Boolean) : AiAdvisorUiState
    data class Error(val promptTitle: String, val message: String) : AiAdvisorUiState
}

class AiAdvisorViewModel : ViewModel() {

    private val systemPrompt = content {
        text(
            """
            Anda adalah Asisten Ahli Manajemen SDM & Operasional PPSU (Pasukan Oranye / PJLP & PPPK PW) Kelurahan Petamburan, Kecamatan Tanah Abang, Jakarta Pusat.
            Jawab selalu dalam Bahasa Indonesia yang resmi, lugas, praktis, dan terstruktur dengan poin-poin jelas.
            Gunakan data operasional nyata yang diberikan pada prompt untuk menyusun analisis objektif, rekomendasi pembinaan, pemerataan zona RW, evaluasi kontrak, atau draf surat/laporan.
            Jangan pernah mengarang angka yang tidak ada pada ringkasan data; jika data masih kosong, jelaskan langkah awal pengisian data yang disarankan.
            """.trimIndent()
        )
    }

    // High Thinking Mode using gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens
    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = systemPrompt
        )
    }

    // Automatic transient failover model
    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = systemPrompt
        )
    }

    private val _uiState = MutableStateFlow<AiAdvisorUiState>(AiAdvisorUiState.Idle)
    val uiState: StateFlow<AiAdvisorUiState> = _uiState.asStateFlow()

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

    fun analyzeSdm(
        promptTitle: String,
        userQuestion: String,
        operationalContext: String
    ) {
        val fullPrompt = """
            $operationalContext

            PERMINTAAN ANALISIS OPERATOR KELURAHAN PETAMBURAN:
            $userQuestion
        """.trimIndent()

        viewModelScope.launch {
            _uiState.value = AiAdvisorUiState.Loading(promptTitle)
            var usedFallback = false
            try {
                val resultText = try {
                    withTimeout(PRIMARY_TIMEOUT_MS) {
                        streamFromModel(primaryModel, promptTitle, fullPrompt)
                    }
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Primary model (gemini-4-carbon) timed out; failing over to flash-lite", e)
                    usedFallback = true
                    _uiState.value = AiAdvisorUiState.Loading(promptTitle)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        streamFromModel(fallbackModel, promptTitle, fullPrompt)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isTransientAiFailure(e)) throw e
                    Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
                    usedFallback = true
                    _uiState.value = AiAdvisorUiState.Loading(promptTitle)
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        streamFromModel(fallbackModel, promptTitle, fullPrompt)
                    }
                }

                if (resultText.isNotBlank()) {
                    _uiState.value = AiAdvisorUiState.Success(promptTitle, resultText, usedFallback)
                } else {
                    _uiState.value = AiAdvisorUiState.Error(
                        promptTitle,
                        "Asisten AI mengembalikan respons kosong. Silakan coba lagi."
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out after fallback", e)
                _uiState.value = AiAdvisorUiState.Error(
                    promptTitle,
                    "Waktu analisis habis. Periksa koneksi internet Anda lalu coba ulang."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _uiState.value = AiAdvisorUiState.Error(
                    promptTitle,
                    e.localizedMessage ?: "Gagal menjalankan analisis AI SDM."
                )
            }
        }
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        promptTitle: String,
        prompt: String
    ): String {
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                accumulated.append(delta)
                _uiState.value = AiAdvisorUiState.Streaming(promptTitle, accumulated.toString())
            }
        }
        return accumulated.toString()
    }

    fun reset() {
        _uiState.value = AiAdvisorUiState.Idle
    }
}
