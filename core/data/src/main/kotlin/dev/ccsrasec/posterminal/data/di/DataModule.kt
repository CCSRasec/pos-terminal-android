package dev.ccsrasec.posterminal.data.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.ccsrasec.posterminal.data.local.PosDatabase
import dev.ccsrasec.posterminal.data.local.RoomTransactionRepository
import dev.ccsrasec.posterminal.data.remote.FakeBackendConfig
import dev.ccsrasec.posterminal.data.remote.FakeSettlementBackend
import dev.ccsrasec.posterminal.data.remote.RetrofitAcquirerGateway
import dev.ccsrasec.posterminal.data.remote.SettlementApi
import dev.ccsrasec.posterminal.data.sync.WorkManagerSyncScheduler
import dev.ccsrasec.posterminal.domain.sync.AcquirerGateway
import dev.ccsrasec.posterminal.domain.sync.SyncScheduler
import dev.ccsrasec.posterminal.domain.transaction.TransactionRepository
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Duration
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataBindings {
    @Binds
    abstract fun transactionRepository(impl: RoomTransactionRepository): TransactionRepository

    @Binds
    abstract fun acquirerGateway(impl: RetrofitAcquirerGateway): AcquirerGateway

    @Binds
    abstract fun syncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler
}

@Module
@InstallIn(SingletonComponent::class)
internal object DataModule {
    // Domínio reservado (.invalid nunca resolve): se o interceptor fake sair da cadeia,
    // a chamada falha em vez de sair para algum host real.
    private const val SETTLEMENT_BASE_URL = "https://settlement.acmepay.invalid/"

    @Provides
    @Singleton
    fun database(
        @ApplicationContext context: Context,
    ): PosDatabase = Room.databaseBuilder(context, PosDatabase::class.java, PosDatabase.NAME).build()

    @Provides
    @Singleton
    fun workManager(
        @ApplicationContext context: Context,
    ): WorkManager = WorkManager.getInstance(context)

    @Provides
    @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun fakeBackend(
        config: FakeBackendConfig,
        json: Json,
    ): FakeSettlementBackend = FakeSettlementBackend(config, json = json)

    @Provides
    @Singleton
    fun okHttp(fakeBackend: FakeSettlementBackend): OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(20))
            .addInterceptor(fakeBackend)
            .build()

    @Provides
    @Singleton
    fun settlementApi(
        client: OkHttpClient,
        json: Json,
    ): SettlementApi =
        Retrofit
            .Builder()
            .baseUrl(SETTLEMENT_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SettlementApi::class.java)
}
