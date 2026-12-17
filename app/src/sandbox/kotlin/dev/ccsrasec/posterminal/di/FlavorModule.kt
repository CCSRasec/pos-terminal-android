package dev.ccsrasec.posterminal.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.ccsrasec.posterminal.data.remote.FakeBackendConfig

@Module
@InstallIn(SingletonComponent::class)
object FlavorModule {
    @Provides
    fun fakeBackendConfig(): FakeBackendConfig = FakeBackendConfig()
}
