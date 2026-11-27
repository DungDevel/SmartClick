package com.example.smartclick.app.di

import com.example.smartclick.app.data.fake.FakeAuthRepository
import com.example.smartclick.app.data.fake.FakeSubscriptionRepository
import com.example.smartclick.app.data.repository.FirebaseAuthRepository
import com.example.smartclick.app.data.repository.InMemoryMediaRepository
import com.example.smartclick.app.domain.repository.IAuthRepository
import android.content.Context
import com.google.firebase.FirebaseOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import com.example.smartclick.app.domain.repository.IMediaRepository
import com.example.smartclick.app.domain.repository.ISubscriptionRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FakeRepositoryModule {
    @Provides
    @Singleton
    fun provideAuthRepository(
        @ApplicationContext context: Context,
        firebaseAuthRepository: FirebaseAuthRepository,
        fakeAuthRepository: FakeAuthRepository
    ): IAuthRepository = if (FirebaseOptions.fromResource(context) != null) {
        firebaseAuthRepository
    } else {
        fakeAuthRepository
    }

    @Provides
    @Singleton
    fun provideSubscriptionRepository(): ISubscriptionRepository = FakeSubscriptionRepository()

    @Provides
    @Singleton
    fun provideMediaRepository(repository: InMemoryMediaRepository): IMediaRepository = repository

    @Provides
    @Singleton
    fun provideMediaContentReader(reader: com.example.smartclick.app.data.repository.AndroidMediaContentReader): com.example.smartclick.app.data.repository.MediaContentReader = reader
}
