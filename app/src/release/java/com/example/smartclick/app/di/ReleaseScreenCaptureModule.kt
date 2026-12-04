package com.example.smartclick.app.di

import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.domain.connection.ScreenCaptureProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ReleaseScreenCaptureModule {
    @Provides
    @Singleton
    fun provideDebugScreenCaptureOverride(): DebugScreenCaptureOverride = object : DebugScreenCaptureOverride {
        override fun providerOrNull(): ScreenCaptureProvider? = null
        override val enabled: Boolean = false
        override val blackImage: Boolean = false
        override fun setBlackImage(enabled: Boolean) = Unit
    }
}
