package com.example.smartclick.app.tvconnection.wifi

import android.util.Log
import com.example.smartclick.app.domain.model.RemoteCommand
import com.example.smartclick.app.domain.model.TvApp
import com.example.smartclick.app.domain.model.TvCapability
import com.example.smartclick.app.domain.model.TvDevice
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.ICastController
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.connection.UnsupportedCommandException
import com.example.smartclick.app.domain.cast.CastPlaybackState
import com.example.smartclick.app.domain.cast.CastSessionInfo
import com.example.smartclick.app.domain.cast.CastCommand
import com.example.smartclick.app.domain.model.CastMediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.IOException
import java.io.StringReader
import java.net.InetAddress
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlin.math.abs
import com.example.smartclick.app.tvconnection.utils.NetworkSecurityUtils

class RokuController @Inject constructor(
    client: OkHttpClient
) : ITvController, ICastController {

    internal constructor(client: OkHttpClient, endpointOverride: String) : this(client) {
        this.endpointOverride = endpointOverride.trimEnd('/')
    }

    private val tvClient = client.newBuilder()
        .connectTimeout(1000, TimeUnit.MILLISECONDS)
        .readTimeout(1000, TimeUnit.MILLISECONDS)
        .callTimeout(1500, TimeUnit.MILLISECONDS)
        .build()

    private val _connectionState = MutableStateFlow<TvConnectionState>(TvConnectionState.Idle)
    override val connectionState: StateFlow<TvConnectionState> = _connectionState.asStateFlow()

    private var currentDevice: TvDevice? = null
    private var endpointOverride: String? = null
    override val device: TvDevice? get() = currentDevice

    private val _castPlaybackState = MutableStateFlow(CastPlaybackState.IDLE)
    override val castPlaybackState: StateFlow<CastPlaybackState> = _castPlaybackState.asStateFlow()

    private val _castSessionInfo = MutableStateFlow(CastSessionInfo())
    override val castSessionInfo: StateFlow<CastSessionInfo> = _castSessionInfo.asStateFlow()

    override val capabilities: Set<TvCapability> = RokuDriver.ROKU_CAPABILITIES

    private val emptyBody = "".toRequestBody("text/plain".toMediaType())

    private val commandMutex = Mutex()
    private var cumulativeDx = 0f
    private var cumulativeDy = 0f
    private val swipeThreshold = 50f

    override suspend fun connect(device: TvDevice): Result<Unit> {
        if (!NetworkSecurityUtils.isPrivateLanAddress(device.ipAddress)) {
            val err = "Invalid address: not a private LAN IP"
            _connectionState.value = TvConnectionState.Failed(err)
            Log.w(TAG, "Rejected non-LAN Roku address")
            return Result.failure(Exception(err))
        }

        _connectionState.value = TvConnectionState.Connecting(com.example.smartclick.app.domain.connection.ConnectProgress.CONNECTING_SOCKET)
        currentDevice = device

        return withContext(Dispatchers.IO) {
            try {
                val url = endpoint(device, "/query/device-info")
                val request = Request.Builder().url(url).build()

                tvClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        _connectionState.value = TvConnectionState.Connected(device)
                        Log.d(TAG, "Successfully connected to Roku")
                        Result.success(Unit)
                    } else {
                        val msg = if (response.code == 403) "Mở cấu hình TV: Settings > System > Advanced system settings > Control by mobile apps > Bật 'Default' hoặc 'Permissive'" else "Roku HTTP Error: ${response.code}"
                        _connectionState.value = TvConnectionState.Failed(msg)
                        Result.failure(Exception(msg))
                    }
                }
            } catch (e: IOException) {
                Log.e(TAG, "Roku connection failed (${e::class.simpleName})")
                val msg = "Connection failed: ${e.message}"
                _connectionState.value = TvConnectionState.Failed(msg)
                Result.failure(Exception(msg))
            }
        }
    }

    override suspend fun disconnect() {
        _connectionState.value = TvConnectionState.Idle
        currentDevice = null
    }

    override suspend fun sendCommand(command: RemoteCommand): Result<Unit> {
        val dev = currentDevice ?: return Result.failure(Exception("No active device"))
        if (_connectionState.value !is TvConnectionState.Connected) return Result.failure(Exception("Not connected"))

        return commandMutex.withLock {
            withContext(Dispatchers.IO) {
                try {
                    when (command) {
                        is RemoteCommand.Text -> {
                            var lastResult: Result<Unit> = Result.success(Unit)
                            for (char in command.text) {
                                // encode individual character, replacing '+' with '%20' for spaces
                                val encoded = URLEncoder.encode(char.toString(), "UTF-8").replace("+", "%20")
                                val url = endpoint(dev, "/keypress/Lit_$encoded")
                                val result = postToRoku(url)
                                if (result.isFailure) {
                                    lastResult = result
                                    break
                                }
                            }
                            lastResult
                        }
                        is RemoteCommand.PointerMove -> {
                            cumulativeDx += command.dx
                            cumulativeDy += command.dy

                            val keysToPress = mutableListOf<String>()
                            while (abs(cumulativeDx) > swipeThreshold) {
                                if (cumulativeDx > 0) {
                                    keysToPress.add("Right")
                                    cumulativeDx -= swipeThreshold
                                } else {
                                    keysToPress.add("Left")
                                    cumulativeDx += swipeThreshold
                                }
                            }

                            while (abs(cumulativeDy) > swipeThreshold) {
                                if (cumulativeDy > 0) {
                                    keysToPress.add("Down")
                                    cumulativeDy -= swipeThreshold
                                } else {
                                    keysToPress.add("Up")
                                    cumulativeDy += swipeThreshold
                                }
                            }

                            if (keysToPress.isEmpty()) {
                                Result.success(Unit)
                            } else {
                                var lastRes = Result.success(Unit)
                                for (key in keysToPress) {
                                    val url = endpoint(dev, "/keypress/$key")
                                    lastRes = postToRoku(url)
                                    if (lastRes.isFailure) break
                                }
                                lastRes
                            }
                        }
                        is RemoteCommand.SearchContent -> {
                            val encodedQuery = URLEncoder.encode(command.query, "UTF-8").replace("+", "%20")
                            val url = endpoint(dev, "/search/browse?keyword=$encodedQuery")
                            postToRoku(url)
                        }
                        else -> {
                            val key = mapCommandToRokuKey(command)
                            if (key == null) {
                                Result.failure(UnsupportedCommandException(command))
                            } else {
                                val url = endpoint(dev, "/keypress/$key")
                                postToRoku(url)
                            }
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Roku command request failed (${e::class.simpleName})")
                    Result.failure(e)
                }
            }
        }
    }

    private fun postToRoku(url: String): Result<Unit> {
        val request = Request.Builder()
            .url(url)
            .post(emptyBody)
            .build()
        tvClient.newCall(request).execute().use { response ->
            return if (!response.isSuccessful) {
                Log.w(TAG, "Roku command failed with HTTP ${response.code}")
                Result.failure(Exception("HTTP Error: ${response.code}"))
            } else {
                Result.success(Unit)
            }
        }
    }

    override suspend fun getApps(): Result<List<TvApp>> {
        val dev = currentDevice ?: return Result.failure(Exception("No active device"))
        if (_connectionState.value !is TvConnectionState.Connected) return Result.failure(Exception("Not connected"))

        return withContext(Dispatchers.IO) {
            try {
                val url = endpoint(dev, "/query/apps")
                val request = Request.Builder().url(url).build()

                tvClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(Exception("HTTP Error: ${response.code}"))
                    }

                    val xmlData = response.body?.string()
                        ?: return@withContext Result.failure(IOException("Roku app response had no body"))

                    val appList = mutableListOf<TvApp>()
                    val parser = KXmlParser().apply {
                        setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
                    }
                    parser.setInput(StringReader(xmlData))

                    var eventType = parser.eventType
                    var currentAppId: String? = null
                    var currentAppName: String? = null
                    var appsRootSeen = false
                    var appsRootClosed = false

                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        val tag = parser.name
                        when (eventType) {
                            XmlPullParser.START_TAG -> {
                                if (parser.depth == 1 && tag == "apps") appsRootSeen = true
                                if (tag == "app") {
                                    currentAppId = parser.getAttributeValue(null, "id")
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (currentAppId != null && !parser.isWhitespace) {
                                    currentAppName = parser.text
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.depth == 1 && tag == "apps") appsRootClosed = true
                                if (tag == "app") {
                                    val appId = currentAppId?.takeIf { it.isNotBlank() }
                                    val appName = currentAppName?.trim()?.takeIf { it.isNotEmpty() }
                                    if (appId != null && appName != null) {
                                        if (!appId.all(Char::isDigit)) {
                                            return@withContext Result.failure(XmlPullParserException("Roku app id is not numeric"))
                                        }
                                        val iconUrl = endpoint(dev, "/query/icon/$appId")
                                        appList.add(TvApp(appId, appName, iconUrl))
                                    }
                                    currentAppId = null
                                    currentAppName = null
                                }
                            }
                        }
                        eventType = parser.next()
                    }
                    if (!appsRootSeen || !appsRootClosed || currentAppId != null) {
                        return@withContext Result.failure(XmlPullParserException("Roku app list XML is incomplete"))
                    }
                    Result.success(appList)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to retrieve Roku app list (${e::class.simpleName})")
                Result.failure(e)
            }
        }
    }

    override suspend fun launchApp(appId: String): Result<Unit> {
        val dev = currentDevice ?: return Result.failure(Exception("No active device"))
        if (_connectionState.value !is TvConnectionState.Connected) return Result.failure(Exception("Not connected"))

        return withContext(Dispatchers.IO) {
            try {
                if (appId.isBlank() || !appId.all(Char::isDigit)) {
                    return@withContext Result.failure(IllegalArgumentException("Roku app id must be numeric"))
                }
                val url = endpoint(dev, "/launch/$appId")
                val request = Request.Builder()
                    .url(url)
                    .post(emptyBody)
                    .build()

                tvClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        Result.success(Unit)
                    } else {
                        Result.failure(Exception("HTTP Error: ${response.code}"))
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to launch Roku app (${e::class.simpleName})")
                Result.failure(e)
            }
        }
    }

    private fun endpoint(device: TvDevice, path: String): String =
        "${endpointOverride ?: "http://${device.ipAddress}:8060"}$path"


    override suspend fun castMedia(url: String, mimeType: String, type: CastMediaType, title: String): Result<Unit> {
        val dev = currentDevice ?: return Result.failure(Exception("No active device"))
        if (_connectionState.value !is TvConnectionState.Connected) return Result.failure(Exception("Not connected"))

        return withContext(Dispatchers.IO) {
            try {
                val encodedUrl = URLEncoder.encode(url, "UTF-8")
                val encodedTitle = URLEncoder.encode(title, "UTF-8")
                val t = when (type) {
                    CastMediaType.VIDEO -> "v"
                    CastMediaType.PHOTO -> "p"
                    CastMediaType.AUDIO -> "a"
                }

                val format = mimeType.substringAfterLast("/", "mp4")
                var reqUrl = "http://${dev.ipAddress}:8060/input/15985?t=$t&u=$encodedUrl&videoName=$encodedTitle"

                if (type == CastMediaType.VIDEO) {
                    reqUrl += "&videoFormat=$format"
                } else if (type == CastMediaType.AUDIO) {
                    reqUrl += "&songFormat=$format&songName=$encodedTitle"
                }

                postToRoku(reqUrl).also {
                    if (it.isSuccess) {
                        _castPlaybackState.value = CastPlaybackState.BUFFERING
                        _castSessionInfo.value = CastSessionInfo(currentUrl = url)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Roku cast request failed (${e::class.simpleName})")
                _castPlaybackState.value = CastPlaybackState.ERROR
                Result.failure(e)
            }
        }
    }

    override suspend fun controlCast(command: CastCommand): Result<Unit> {
        return when (command) {
            is CastCommand.Play -> sendCommand(RemoteCommand.PlayPause)
            is CastCommand.Pause -> sendCommand(RemoteCommand.PlayPause) // Roku toggles play/pause with same key
            is CastCommand.Stop -> {
                _castPlaybackState.value = CastPlaybackState.IDLE
                sendCommand(RemoteCommand.Back)
            } // Stops cast by going back
            is CastCommand.SeekBy -> {
                if (command.offsetMs > 0) sendCommand(RemoteCommand.FastForward) else sendCommand(RemoteCommand.Rewind)
            }
            is CastCommand.SetVolume -> {
                // Roku basic ECP does not support direct set volume typically via standard API,
                // but can potentially loop VolumeUp/Down. Not implemented.
                Result.failure(Exception("Unsupported cast command on Roku via ECP basic remote"))
            }
            is CastCommand.Mute -> sendCommand(RemoteCommand.MuteOn)
            is CastCommand.Unmute -> sendCommand(RemoteCommand.MuteOff)
            else -> Result.failure(Exception("Unsupported cast command on Roku via ECP basic remote"))
        }
    }

    override suspend fun teardown(): Result<Unit> {
        _castPlaybackState.value = CastPlaybackState.IDLE
        _castSessionInfo.value = CastSessionInfo()
        return sendCommand(RemoteCommand.Back)
    }

    private fun mapCommandToRokuKey(cmd: RemoteCommand): String? {
        return when (cmd) {
            is RemoteCommand.Power -> "Power"
            is RemoteCommand.PowerOn -> null
            is RemoteCommand.PowerOff -> "PowerOff"
            is RemoteCommand.VolumeUp -> "VolumeUp"
            is RemoteCommand.VolumeDown -> "VolumeDown"
            is RemoteCommand.Mute,
            is RemoteCommand.MuteOn,
            is RemoteCommand.MuteOff -> "VolumeMute"
            is RemoteCommand.DPadUp -> "Up"
            is RemoteCommand.DPadDown -> "Down"
            is RemoteCommand.DPadLeft -> "Left"
            is RemoteCommand.DPadRight -> "Right"
            is RemoteCommand.Ok -> "Select"
            is RemoteCommand.Back -> "Back"
            is RemoteCommand.Home -> "Home"
            is RemoteCommand.Menu -> "Info"
            is RemoteCommand.Input -> "InputTuner"
            is RemoteCommand.PlayPause -> "Play"
            is RemoteCommand.Next -> "Fwd"
            is RemoteCommand.Previous -> "Rev"
            is RemoteCommand.FastForward -> "Fwd"
            is RemoteCommand.Rewind -> "Rev"
            is RemoteCommand.Numpad -> "Lit_${cmd.digit}"
            is RemoteCommand.Backspace -> "Backspace"
            is RemoteCommand.ChannelUp -> "ChannelUp"
            is RemoteCommand.ChannelDown -> "ChannelDown"
            is RemoteCommand.SearchContent -> null // Handled separately
            is RemoteCommand.OpenSearchUi -> "Search"
            is RemoteCommand.Text -> null // Handled separately
            is RemoteCommand.PointerMove -> null // Handled separately
            is RemoteCommand.PointerClick -> "Select"
            is RemoteCommand.Favorites -> null
        }
    }

    companion object {
        private const val TAG = "RokuController"
        private fun Result.Companion.defaultSuccess() = success(emptyList<TvApp>())
    }
}

