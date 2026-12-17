package dev.ccsrasec.posterminal.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.ccsrasec.posterminal.domain.receipt.ReceiptFormatter
import dev.ccsrasec.posterminal.domain.terminal.PaymentTerminal
import dev.ccsrasec.posterminal.domain.terminal.TerminalIdentity
import dev.ccsrasec.posterminal.domain.time.BusinessCalendar
import dev.ccsrasec.posterminal.domain.time.IdGenerator
import dev.ccsrasec.posterminal.domain.transaction.RefundPolicy
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemUTC()

    /** O SmartPOS é configurado no fuso do estabelecimento; é ele que define o "dia" das vendas. */
    @Provides
    @Singleton
    fun businessCalendar(): BusinessCalendar = BusinessCalendar(ZoneId.systemDefault())

    @Provides
    fun refundPolicy(calendar: BusinessCalendar): RefundPolicy = RefundPolicy(calendar)

    @Provides
    fun idGenerator(): IdGenerator = IdGenerator.Random

    @Provides
    @Singleton
    fun terminalIdentity(): TerminalIdentity = TerminalIdentity(terminalId = "POS00001", merchantName = "Loja Exemplo")

    @Provides
    fun receiptFormatter(
        identity: TerminalIdentity,
        terminal: PaymentTerminal,
        calendar: BusinessCalendar,
    ): ReceiptFormatter = ReceiptFormatter(identity, terminal.acquirerName, calendar.zone)
}
