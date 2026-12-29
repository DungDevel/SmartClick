package com.example.smartclick.app.di

import com.example.smartclick.app.tvconnection.FakeTvController
import com.example.smartclick.app.tvconnection.FakeDriver
import com.example.smartclick.app.domain.connection.ITvController
import com.example.smartclick.app.domain.connection.IProtocolDriver
import com.example.smartclick.app.domain.connection.DebugScreenCaptureOverride
import com.example.smartclick.app.data.fake.FakeScreenCaptureProvider
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoSet
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DebugModule {
    @Binds
    abstract fun bindFakeController(impl: FakeTvController): ITvController

    @Binds
    abstract fun bindDebugScreenCaptureOverride(impl: FakeScreenCaptureProvider): DebugScreenCaptureOverride

    @Binds
    @IntoSet
    abstract fun bindFakeDriver(impl: FakeDriver): IProtocolDriver
}

