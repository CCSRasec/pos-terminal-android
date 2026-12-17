package dev.ccsrasec.posterminal.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.ccsrasec.posterminal.data.remote.FakeBackendConfig

@Module
@InstallIn(SingletonComponent::class)
object FlavorModule {
    /** Falhas de propósito para ver retry, backoff e Retry-After funcionando. */
    @Provides
    fun fakeBackendConfig(): FakeBackendConfig =
        FakeBackendConfig(networkFailureRate = 0.1, rateLimitRate = 0.1, serverErrorRate = 0.05, retryAfterSeconds = 20)
}
