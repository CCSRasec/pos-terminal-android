package dev.ccsrasec.posterminal.acquirer.acmepay.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.ccsrasec.posterminal.acquirer.acmepay.AcmePayTerminal
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePayConfig
import dev.ccsrasec.posterminal.acquirer.acmepay.sdk.AcmePaySdk
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AcmePayModule {
    @Provides
    @Singleton
    fun sdk(): AcmePaySdk = AcmePaySdk(AcmePayConfig(), CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @Provides
    @Singleton
    fun paymentTerminal(sdk: AcmePaySdk): PaymentTerminal = AcmePayTerminal(sdk)
}
