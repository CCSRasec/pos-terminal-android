package dev.ccsrasec.posterminal.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ccsrasec.posterminal.R
import dev.ccsrasec.posterminal.domain.money.MoneyFormatter
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.domain.transaction.TransactionStatus
import dev.ccsrasec.posterminal.ui.text.labelRes
import dev.ccsrasec.posterminal.ui.text.messageRes
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var confirmRefundId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val text =
            when (message) {
                HistoryMessage.RefundApproved -> resources.getString(R.string.history_refund_done)
                is HistoryMessage.RefundDeclined ->
                    resources.getString(
                        R.string.history_refund_declined,
                        resources.getString(message.reason.messageRes()),
                    )
                is HistoryMessage.RefundNotAllowed -> resources.getString(message.eligibility.messageRes())
                HistoryMessage.NotFound -> resources.getString(R.string.history_refund_not_found)
            }
        snackbarHostState.showSnackbar(text)
        viewModel.onMessageShown()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Summary(state, onRetrySync = viewModel::onRetrySync)
            HorizontalDivider()
            if (state.items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.history_empty))
                }
            } else {
                LazyColumn {
                    items(state.items, key = { it.transaction.id }) { item ->
                        HistoryRow(
                            item = item,
                            refunding = state.refundingId == item.transaction.id,
                            onRefund = { confirmRefundId = item.transaction.id },
                            onReceipt = { viewModel.onShowReceipt(item.transaction.id) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    confirmRefundId?.let { id ->
        val item = state.items.firstOrNull { it.transaction.id == id }
        AlertDialog(
            onDismissRequest = { confirmRefundId = null },
            title = { Text(stringResource(R.string.history_refund_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.history_refund_confirm_text,
                        item?.let { MoneyFormatter.format(it.transaction.amount) }.orEmpty(),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRefundId = null
                    viewModel.onRefund(id)
                }) { Text(stringResource(R.string.history_refund_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRefundId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    state.receipt?.let { receipt ->
        AlertDialog(
            onDismissRequest = viewModel::onDismissReceipt,
            title = { Text(stringResource(R.string.receipt_title)) },
            text = {
                Text(
                    receipt,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::onDismissReceipt,
                ) { Text(stringResource(R.string.close)) }
            },
        )
    }
}

@Composable
private fun Summary(
    state: HistoryUiState,
    onRetrySync: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                stringResource(R.string.history_total_approved, MoneyFormatter.format(state.totalApproved)),
                style = MaterialTheme.typography.titleMedium,
            )
            if (state.pendingSyncCount > 0) {
                Text(
                    pluralStringResource(
                        R.plurals.history_pending_sync,
                        state.pendingSyncCount,
                        state.pendingSyncCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (state.hasFailedSync) {
            TextButton(onClick = onRetrySync) { Text(stringResource(R.string.history_retry_sync)) }
        }
    }
}

@Composable
private fun HistoryRow(
    item: HistoryItem,
    refunding: Boolean,
    onRefund: () -> Unit,
    onReceipt: () -> Unit,
) {
    val transaction = item.transaction
    val time = TIME_FORMAT.format(transaction.createdAt.atZone(ZoneId.systemDefault()))
    val methodLabel =
        when (val method = transaction.method) {
            PaymentMethod.Debit -> stringResource(R.string.method_debit)
            PaymentMethod.CreditFull -> stringResource(R.string.method_credit_full)
            is PaymentMethod.CreditInstallments -> "${stringResource(
                R.string.method_credit_installments,
            )} ${method.installments}x"
        }
    val statusColor =
        when (transaction.status) {
            TransactionStatus.APPROVED -> MaterialTheme.colorScheme.tertiary
            TransactionStatus.DECLINED -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    ListItem(
        headlineContent = {
            Text(
                MoneyFormatter.format(transaction.amount),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        overlineContent = { Text("$time · $methodLabel") },
        supportingContent = {
            Column {
                Text(stringResource(transaction.status.labelRes()), color = statusColor)
                transaction.declineReason?.let {
                    Text(
                        stringResource(it.messageRes()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text(stringResource(transaction.syncStatus.labelRes()), style = MaterialTheme.typography.bodySmall)
            }
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                if (item.hasReceipt) {
                    TextButton(onClick = onReceipt) { Text(stringResource(R.string.history_receipt)) }
                }
                when {
                    refunding -> CircularProgressIndicator(Modifier.size(24.dp))
                    item.canRefund -> TextButton(onClick = onRefund) { Text(stringResource(R.string.history_refund)) }
                }
            }
        },
    )
}
