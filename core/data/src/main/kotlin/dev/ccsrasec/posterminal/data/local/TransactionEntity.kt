package dev.ccsrasec.posterminal.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "transactions",
    indices = [Index("created_at"), Index("sync_status")],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    @ColumnInfo(name = "method") val method: String,
    @ColumnInfo(name = "installments") val installments: Int,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "created_at") val createdAtMillis: Long,
    @ColumnInfo(name = "updated_at") val updatedAtMillis: Long,
    @ColumnInfo(name = "card_brand") val cardBrand: String?,
    @ColumnInfo(name = "card_last_four") val cardLastFour: String?,
    @ColumnInfo(name = "authorization_code") val authorizationCode: String?,
    @ColumnInfo(name = "nsu") val nsu: String?,
    @ColumnInfo(name = "decline_reason") val declineReason: String?,
    @ColumnInfo(name = "refunded_at") val refundedAtMillis: Long?,
    @ColumnInfo(name = "sync_status") val syncStatus: String,
)
