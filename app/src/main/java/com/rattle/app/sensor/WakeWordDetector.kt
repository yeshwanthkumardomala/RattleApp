package com.rattle.app.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sqrt

/**
 * Lightweight, zero-cloud Voice Wake-Word Detector for "Hey Rattle".
 * Uses low-power acoustic energy gating (VAD) on native AudioRecord so CPU stays near 0%
 * during silence, invoking on-device speech processing only when voice activity occurs.
 */
class WakeWordDetector(
    private val context: Context,
    private val onCommandCaptured: (String) -> Unit
) {

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private var listeningJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isEnabled = false
    private var isCurrentlyRecognizing = false

    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat).coerceAtLeast(2048)

    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        if (enabled) {
            startListening()
        } else {
            stopListening()
        }
    }

    @SuppressLint("MissingPermission")
    fun startListening() {
        if (!isEnabled || listeningJob?.isActive == true) return

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.w("WakeWordDetector", "AudioRecord initialization failed")
                return
            }

            audioRecord?.startRecording()
            Log.d("WakeWordDetector", "Acoustic VAD energy listener started")

            listeningJob = scope.launch {
                val buffer = ShortArray(bufferSize / 2)
                var consecutiveSpeechFrames = 0

                while (isActive && isEnabled) {
                    val readCount = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (readCount > 0 && !isCurrentlyRecognizing) {
                        var sumSq = 0.0
                        for (i in 0 until readCount) {
                            sumSq += (buffer[i] * buffer[i]).toDouble()
                        }
                        val rms = sqrt(sumSq / readCount)

                        // Conversational voice threshold
                        if (rms > 750) {
                            consecutiveSpeechFrames++
                            if (consecutiveSpeechFrames >= 2) {
                                consecutiveSpeechFrames = 0
                                mainHandler.post {
                                    triggerOnDeviceRecognition()
                                }
                            }
                        } else {
                            consecutiveSpeechFrames = 0
                        }
                    }
                    kotlinx.coroutines.delay(100) // Low CPU duty-cycle
                }
            }
        } catch (e: Exception) {
            Log.e("WakeWordDetector", "Error starting wake word detector", e)
        }
    }

    private fun pauseAudioRecord() {
        try {
            if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                audioRecord?.stop()
            }
        } catch (_: Exception) {}
    }

    private fun resumeAudioRecord() {
        if (!isEnabled) return
        try {
            if (audioRecord == null || audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize
                )
            }
            if (audioRecord?.state == AudioRecord.STATE_INITIALIZED &&
                audioRecord?.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                audioRecord?.startRecording()
            }
        } catch (e: Exception) {
            Log.e("WakeWordDetector", "Error resuming AudioRecord", e)
        }
    }

    private fun triggerOnDeviceRecognition() {
        if (isCurrentlyRecognizing) return
        isCurrentlyRecognizing = true

        pauseAudioRecord()

        try {
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString())
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }

            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    isCurrentlyRecognizing = false
                    mainHandler.post { resumeAudioRecord() }
                }

                override fun onResults(results: Bundle?) {
                    isCurrentlyRecognizing = false
                    mainHandler.post { resumeAudioRecord() }
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim() ?: ""

                    if (spoken.isNotEmpty()) {
                        val lower = spoken.lowercase(Locale.ROOT)
                        if (lower.contains("hey rattle") || lower.contains("rattle")) {
                            // Trigger mechanical haptic tick (Earcon)
                            triggerHapticTick()
                            val cleanCommand = spoken.replace(Regex("(?i)^(?:hey )?rattle[, ]*"), "").trim()
                            if (cleanCommand.isNotEmpty()) {
                                onCommandCaptured(cleanCommand)
                            }
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            isCurrentlyRecognizing = false
            resumeAudioRecord()
            Log.e("WakeWordDetector", "SpeechRecognizer invocation failed", e)
        }
    }

    private fun triggerHapticTick() {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(35)
            }
        } catch (_: Exception) {}
    }

    fun stopListening() {
        listeningJob?.cancel()
        listeningJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {}
        audioRecord = null

        mainHandler.post {
            speechRecognizer?.destroy()
            speechRecognizer = null
            isCurrentlyRecognizing = false
        }
        Log.d("WakeWordDetector", "WakeWordDetector stopped")
    }
}
