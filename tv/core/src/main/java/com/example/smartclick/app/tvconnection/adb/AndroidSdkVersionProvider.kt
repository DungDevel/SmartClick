package com.example.smartclick.app.tvconnection.adb

import android.os.Build
import com.example.smartclick.app.domain.connection.SdkVersionProvider
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSdkVersionProvider @Inject constructor() : SdkVersionProvider {
    override val sdkInt: Int get() = Build.VERSION.SDK_INT
}
