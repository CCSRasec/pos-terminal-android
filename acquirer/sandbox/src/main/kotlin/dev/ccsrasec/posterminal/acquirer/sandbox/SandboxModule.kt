package dev.ccsrasec.posterminal.acquirer.sandbox

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SandboxModule {
    @Binds
    @Singleton
    abstract fun paymentTerminal(impl: SandboxTerminal): PaymentTerminal
}
