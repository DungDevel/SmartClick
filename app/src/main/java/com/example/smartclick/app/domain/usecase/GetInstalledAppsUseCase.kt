package com.example.smartclick.app.domain.usecase

import com.example.smartclick.app.domain.connection.IActiveTvSession
import com.example.smartclick.app.domain.connection.TvConnectionState
import com.example.smartclick.app.domain.model.AppLaunchConfig
import com.example.smartclick.app.domain.model.TvCapability
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeoutException
import javax.inject.Inject

sealed interface InstalledChannelsState {
    data object Loading : InstalledChannelsState
    data class Success(val apps: List<AppLaunchConfig>) : InstalledChannelsState
    data object Empty : InstalledChannelsState
    data object NoActiveDevice : InstalledChannelsState
    data object NotSupported : InstalledChannelsState
    data class Error(val reason: ErrorReason) : InstalledChannelsState
}

enum class ErrorReason { LOST_CONNECTION, TIMEOUT, PARSE, UNKNOWN }

class GetInstalledAppsUseCase @Inject constructor(
    private val activeTvSession: IActiveTvSession
) {
    suspend operator fun invoke(): InstalledChannelsState {
        val controller = activeTvSession.currentController.value
            ?: return InstalledChannelsState.NoActiveDevice
        if (TvCapability.INSTALLED_APPS !in controller.capabilities) return InstalledChannelsState.NotSupported
        if (controller.device == null) return InstalledChannelsState.NoActiveDevice
        if (controller.connectionState.value !is TvConnectionState.Connected) {
            return InstalledChannelsState.Error(ErrorReason.LOST_CONNECTION)
        }

        return try {
            val installedApps = controller.getApps().getOrElse {
                return if (it is UnsupportedOperationException) InstalledChannelsState.NotSupported
                else InstalledChannelsState.Error(classify(it))
            }
            val apps = installedApps.map { AppLaunchConfig(it.id, it.name, it.id) }
            if (apps.isEmpty()) InstalledChannelsState.Empty else InstalledChannelsState.Success(apps)
        } catch (error: Throwable) {
            if (error is TimeoutCancellationException) return InstalledChannelsState.Error(ErrorReason.TIMEOUT)
            if (error is kotlinx.coroutines.CancellationException) throw error
            if (error is UnsupportedOperationException) return InstalledChannelsState.NotSupported
            InstalledChannelsState.Error(classify(error))
        }
    }

    private fun classify(error: Throwable): ErrorReason = when (error) {
        is org.xmlpull.v1.XmlPullParserException -> ErrorReason.PARSE
        is SocketTimeoutException, is TimeoutException, is TimeoutCancellationException -> ErrorReason.TIMEOUT
        is IOException -> ErrorReason.LOST_CONNECTION
        else -> ErrorReason.UNKNOWN
    }
}
