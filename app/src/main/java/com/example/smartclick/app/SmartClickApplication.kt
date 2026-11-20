package com.example.smartclick.app

import android.app.Application
import android.util.Log
import dagger.hilt.android.HiltAndroidApp
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.os.Handler
import android.os.Looper
import com.example.smartclick.app.ads.InterstitialAdManager
import com.example.smartclick.app.ads.AppOpenAdManager
import com.example.smartclick.app.ads.AdPreloader
import com.example.smartclick.app.domain.repository.ISettingsRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@HiltAndroidApp
class SmartClickApplication : Application() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ApplicationEntryPoint {
        val subscriptionRepository: ISubscriptionRepository
        val settingsRepository: ISettingsRepository
    }

    override fun onCreate() {
        super.onCreate()
        val entryPoint = EntryPointAccessors.fromApplication(this, ApplicationEntryPoint::class.java)
        AppOpenAdManager.init(this, entryPoint.subscriptionRepository, entryPoint.settingsRepository)

        CoroutineScope(Dispatchers.IO).launch {
            Log.d("AdsDebug", "MobileAds initialize started")
            MobileAds.initialize(this@SmartClickApplication) { status ->
                Log.d("AdsDebug", "MobileAds initialized: adapter status count = ${status.adapterStatusMap.size}")
                Handler(Looper.getMainLooper()).post {
                    InterstitialAdManager.load(this@SmartClickApplication)
                    AppOpenAdManager.load(this@SmartClickApplication)
                    AdPreloader.preload(this@SmartClickApplication, entryPoint.subscriptionRepository)
                }
            }
        }
    }
}
