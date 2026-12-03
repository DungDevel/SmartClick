package com.example.smartclick.app.domain.voice

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.smartclick.BuildConfig
import com.example.smartclick.R
import com.example.smartclick.app.domain.repository.ISettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import java.util.Locale

class AndroidSpeechToText @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: ISettingsRepository
) : SpeechToTextEngine {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<SpeechState>(SpeechState.Idle)
    override val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var cachedAvailable: Boolean? = null
    private var lastCheckTimestamp = 0L
    private val checkThrottleMs = 3_000L

    init {
        (context.applicationContext as? Application)?.registerActivityLifecycleCallbacks(
            object : Application.ActivityLifecycleCallbacks {
                override fun onActivityResumed(activity: android.app.Activity) {
                    if (cachedAvailable == false) {
                        cachedAvailable = null
                    }
                }
                override fun onActivityPaused(activity: android.app.Activity) {}
                override fun onActivityStarted(activity: android.app.Activity) {}
                override fun onActivityDestroyed(activity: android.app.Activity) {}
                override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: Bundle) {}
                override fun onActivityStopped(activity: android.app.Activity) {}
                override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: Bundle?) {}
            }
        )
    }

    override val isAvailable: Boolean
        get() {
            if (cachedAvailable == true) return true
            val now = System.currentTimeMillis()
            if (cachedAvailable == false && (now - lastCheckTimestamp < checkThrottleMs)) {
                return false
            }
            lastCheckTimestamp = now
            val available = SpeechRecognizer.isRecognitionAvailable(context)
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "isRecognitionAvailable = $available")
            }
            if (available) {
                cachedAvailable = true
            } else {
                cachedAvailable = false
            }
            return available
        }

    private var recognizer: SpeechRecognizer? = null
    private var sessionId = 0L
    private var timeout: Runnable? = null
    private var hasRetried = false
    private var hasReceivedReady = false
    private var startListeningTimestamp = 0L
    private var beginSessionJob: Job? = null

    override fun startListening() {
        if (BuildConfig.DEBUG) {
            Log.d("VoiceDebug", "startListening requested")
        }
        mainHandler.post {
            beginSessionJob?.cancel()
            beginSessionJob = sessionScope.launch { beginSession() }
        }
    }

    private fun getVoiceRecognitionServiceInfo(): String {
        try {
            val setting = Settings.Secure.getString(context.contentResolver, "voice_recognition_service")
            if (!setting.isNullOrBlank()) return setting
            val intent = Intent("android.speech.RecognitionService")
            val resolveInfos = context.packageManager.queryIntentServices(intent, 0)
            val serviceInfo = resolveInfos.firstOrNull()?.serviceInfo
            if (serviceInfo != null) {
                return "${serviceInfo.packageName}/${serviceInfo.name}"
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.e("VoiceDebug", "Error getting voice recognition service: ${e.message}")
            }
        }
        return "unknown"
    }

    private suspend fun beginSession() {
        destroyRecognizer()
        _state.value = SpeechState.Idle
        val id = ++sessionId
        hasRetried = false
        hasReceivedReady = false
        startListeningTimestamp = System.currentTimeMillis()

        if (BuildConfig.DEBUG) {
            val serviceInfo = getVoiceRecognitionServiceInfo()
            Log.d("VoiceDebug", "beginSession id=$id, service=$serviceInfo, timestamp=$startListeningTimestamp")
        }

        if (!isAvailable) {
            if (BuildConfig.DEBUG) {
                Log.e("VoiceDebug", "Speech recognition service unavailable")
            }
            _state.value = SpeechState.Error(context.getString(R.string.voice_error_service_unavailable))
            return
        }

        try {
            val listener = SessionListener(id)
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
                it.setRecognitionListener(listener)
            }
            val appLanguageTag = try {
                settingsRepository.settings.first().languageTag
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.w("VoiceDebug", "Unable to read app language tag; using device locale", exception)
                }
                null
            }
            val locale = SpeechLocaleSelector.forDefault(appLanguageTag, Locale.getDefault().toLanguageTag())
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "Recognizer EXTRA_LANGUAGE=$locale (appLanguageTag=${appLanguageTag ?: "unset"})")
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            _state.value = SpeechState.Listening
            scheduleReadyTimeout(id)
            recognizer?.startListening(intent)
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "recognizer.startListening called")
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (e: SecurityException) {
            if (BuildConfig.DEBUG) {
                Log.e("VoiceDebug", "SecurityException starting speech: ${e.message}")
            }
            finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_permission_denied)))
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.e("VoiceDebug", "Exception starting speech: ${e.message}")
            }
            finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_generic)))
        }
    }

    override fun stopListening() {
        if (BuildConfig.DEBUG) {
            Log.d("VoiceDebug", "stopListening requested")
        }
        mainHandler.post {
            beginSessionJob?.cancel()
            val current = recognizer ?: return@post
            try {
                current.stopListening()
                scheduleTimeout(sessionId, STOP_TIMEOUT_MS)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.e("VoiceDebug", "Exception in stopListening: ${e.message}")
                }
                finishSession(sessionId, SpeechState.Error(context.getString(R.string.voice_error_generic)))
            }
        }
    }

    override fun destroy() {
        if (BuildConfig.DEBUG) {
            Log.d("VoiceDebug", "destroy requested / cancel called")
        }
        mainHandler.post {
            beginSessionJob?.cancel()
            sessionId++
            destroyRecognizer()
            _state.value = SpeechState.Idle
        }
    }

    private fun scheduleReadyTimeout(id: Long) {
        timeout?.let(mainHandler::removeCallbacks)
        timeout = Runnable {
            if (id == sessionId && !hasReceivedReady) {
                if (BuildConfig.DEBUG) {
                    Log.w("VoiceDebug", "ready timeout")
                }
                finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_ready_timeout)))
            }
        }.also { mainHandler.postDelayed(it, READY_TIMEOUT_MS) }
    }

    private fun scheduleListeningTimeout(id: Long) {
        timeout?.let(mainHandler::removeCallbacks)
        timeout = Runnable {
            if (id == sessionId) {
                if (BuildConfig.DEBUG) {
                    Log.w("VoiceDebug", "Listening timeout reached (delayMs=$LISTENING_TIMEOUT_MS)")
                }
                finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_no_speech)))
            }
        }.also { mainHandler.postDelayed(it, LISTENING_TIMEOUT_MS) }
    }

    private fun scheduleTimeout(id: Long, delayMs: Long = LISTENING_TIMEOUT_MS) {
        timeout?.let(mainHandler::removeCallbacks)
        timeout = Runnable {
            if (id == sessionId) {
                if (BuildConfig.DEBUG) {
                    Log.w("VoiceDebug", "Listening timeout reached (delayMs=$delayMs)")
                }
                finishSession(id, SpeechState.Error(context.getString(R.string.voice_error_no_speech)))
            }
        }.also { mainHandler.postDelayed(it, delayMs) }
    }

    private fun finishSession(id: Long, finalState: SpeechState) {
        if (id != sessionId) return
        if (BuildConfig.DEBUG) {
            Log.d("VoiceDebug", "finishSession id=$id, state=$finalState")
        }
        destroyRecognizer()
        _state.value = finalState
    }

    private fun destroyRecognizer() {
        if (BuildConfig.DEBUG) {
            Log.d("VoiceDebug", "destroyRecognizer called")
        }
        timeout?.let(mainHandler::removeCallbacks)
        timeout = null
        recognizer?.setRecognitionListener(null)
        try {
            recognizer?.destroy()
        } catch (_: Exception) {}
        recognizer = null
    }

    private inner class SessionListener(private val id: Long) : RecognitionListener {
        private fun active() = id == sessionId

        override fun onReadyForSpeech(params: Bundle?) {
            hasReceivedReady = true
            val latency = System.currentTimeMillis() - startListeningTimestamp
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "onReadyForSpeech, latency=${latency}ms")
            }
            if (active()) {
                _state.value = SpeechState.Listening
                scheduleListeningTimeout(id)
            }
        }

        override fun onBeginningOfSpeech() {
            hasReceivedReady = true
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "onBeginningOfSpeech")
            }
            if (active()) {
                _state.value = SpeechState.Listening
                scheduleListeningTimeout(id)
            }
        }

        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "onEndOfSpeech")
            }
        }

        override fun onError(error: Int) {
            if (!active()) return
            val errName = errorToString(error)
            if (BuildConfig.DEBUG) {
                Log.e("VoiceDebug", "onError code=$error ($errName)")
            }

            val isBusyOrClient = error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY || error == SpeechRecognizer.ERROR_CLIENT
            if (isBusyOrClient && !hasRetried) {
                hasRetried = true
                if (BuildConfig.DEBUG) {
                    Log.d("VoiceDebug", "Retrying session after short delay due to $errName")
                }
                destroyRecognizer()
                mainHandler.postDelayed({
                    if (active()) {
                        beginSessionJob?.cancel()
                        beginSessionJob = sessionScope.launch { beginSession() }
                    }
                }, 500L)
                return
            }

            val messageRes = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_error_permission_denied
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER -> R.string.voice_error_network
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                SpeechRecognizer.ERROR_AUDIO -> R.string.voice_error_no_speech
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> R.string.voice_error_busy
                else -> R.string.voice_error_generic
            }
            finishSession(id, SpeechState.Error(context.getString(messageRes)))
        }

        override fun onResults(results: Bundle?) {
            if (!active()) return
            val result = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "onResults: $result")
            }
            val state = if (result.isNullOrBlank()) {
                SpeechState.Error(context.getString(R.string.voice_error_no_speech))
            } else {
                SpeechState.Result(result)
            }
            finishSession(id, state)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!active()) return
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (BuildConfig.DEBUG) {
                Log.d("VoiceDebug", "onPartialResults: $partial")
            }
            partial?.let { _state.value = SpeechState.Processing(it) }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun errorToString(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT (1)"
        SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK (2)"
        SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO (3)"
        SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER (4)"
        SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT (5)"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT (6)"
        SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH (7)"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY (8)"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS (9)"
        else -> "ERROR_UNKNOWN ($code)"
    }

    private companion object {
        const val READY_TIMEOUT_MS = 6_000L
        const val LISTENING_TIMEOUT_MS = 15_000L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
