package com.example.smartclick.app.tvconnection.adb

import com.example.smartclick.app.domain.connection.AdbClient
import com.example.smartclick.app.domain.connection.SdkVersionProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AdbModule {
    @Binds abstract fun bindAdbClient(impl: DadbAdbClient): AdbClient
    @Binds abstract fun bindSdkVersionProvider(impl: AndroidSdkVersionProvider): SdkVersionProvider
}
