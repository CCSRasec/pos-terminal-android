package dev.ccsrasec.posterminal.feature.payment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ccsrasec.posterminal.R
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.money.MoneyFormatter
import dev.ccsrasec.posterminal.domain.transaction.DeclineReason
import dev.ccsrasec.posterminal.ui.components.ReceiptCard
import dev.ccsrasec.posterminal.ui.text.messageRes
import dev.ccsrasec.posterminal.ui.theme.PosTheme

@Composable
fun PaymentScreen(
    onNewSale: () -> Unit,
    onBack: () -> Unit,
    viewModel: PaymentViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler {
        if (!state.isInProgress) onBack()
    }
    PaymentContent(state, onRetry = viewModel::onRetry, onNewSale = onNewSale)
}

@Composable
private fun PaymentContent(
    state: PaymentUiState,
    onRetry: () -> Unit,
    onNewSale: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(MoneyFormatter.format(state.amount), style = MaterialTheme.typography.displaySmall)
            when (state) {
                is PaymentUiState.WaitingCard -> Progress(stringResource(R.string.payment_waiting_card))
                is PaymentUiState.Processing -> {
                    state.card?.let { card ->
                        Text(stringResource(R.string.payment_card_detected, card.brand.label, card.maskedPan))
                    }
                    Progress(stringResource(R.string.payment_processing))
                }
                is PaymentUiState.Approved -> {
                    Headline(stringResource(R.string.payment_approved), MaterialTheme.colorScheme.tertiary)
                    Text(stringResource(R.string.receipt_title), style = MaterialTheme.typography.titleSmall)
                    ReceiptCard(state.receipt, Modifier.fillMaxWidth())
                    PrimaryAction(stringResource(R.string.payment_new_sale), onNewSale)
                }
                is PaymentUiState.Declined -> {
                    Headline(stringResource(R.string.payment_declined), MaterialTheme.colorScheme.error)
                    Text(stringResource(state.reason.messageRes()), textAlign = TextAlign.Center)
                    PrimaryAction(stringResource(R.string.payment_retry), onRetry)
                    SecondaryAction(stringResource(R.string.payment_new_sale), onNewSale)
                }
                is PaymentUiState.Failed -> {
                    Headline(stringResource(R.string.payment_failed), MaterialTheme.colorScheme.error)
                    PrimaryAction(stringResource(R.string.payment_retry), onRetry)
                    SecondaryAction(stringResource(R.string.payment_new_sale), onNewSale)
                }
            }
        }
    }
}

@Composable
private fun Progress(message: String) {
    Spacer(Modifier.height(24.dp))
    CircularProgressIndicator()
    Text(
        message,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Headline(
    text: String,
    color: Color,
) {
    Text(
        text,
        style = MaterialTheme.typography.headlineSmall,
        color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    )
}

@Composable
private fun PrimaryAction(
    label: String,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(label) }
}

@Composable
private fun SecondaryAction(
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(label) }
}

@Preview(showBackground = true)
@Composable
private fun DeclinedPreview() {
    PosTheme { PaymentContent(PaymentUiState.Declined(Money(1_051), DeclineReason.INSUFFICIENT_FUNDS), {}, {}) }
}
