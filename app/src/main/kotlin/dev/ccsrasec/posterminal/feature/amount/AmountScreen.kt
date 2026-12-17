package dev.ccsrasec.posterminal.feature.amount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ccsrasec.posterminal.R
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.money.MoneyFormatter
import dev.ccsrasec.posterminal.domain.payment.AmountPolicy
import dev.ccsrasec.posterminal.domain.payment.AmountValidation
import dev.ccsrasec.posterminal.ui.components.NumericKeypad
import dev.ccsrasec.posterminal.ui.theme.PosTheme

@Composable
fun AmountScreen(
    onContinue: (Money) -> Unit,
    onOpenHistory: () -> Unit,
    viewModel: AmountViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AmountContent(
        state = state,
        onDigit = viewModel::onDigit,
        onBackspace = viewModel::onBackspace,
        onClear = viewModel::onClear,
        onContinue = { onContinue(state.amount) },
        onOpenHistory = onOpenHistory,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmountContent(
    state: AmountUiState,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onContinue: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.amount_title)) },
                actions = {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.history_open))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.amount_hint), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(MoneyFormatter.format(state.amount), style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(8.dp))
                val error =
                    when (val validation = state.validation) {
                        is AmountValidation.BelowMinimum ->
                            stringResource(R.string.amount_below_minimum, MoneyFormatter.format(validation.minimum))
                        is AmountValidation.AboveMaximum ->
                            stringResource(R.string.amount_above_maximum, MoneyFormatter.format(validation.maximum))
                        AmountValidation.Valid -> ""
                    }
                Text(
                    text = if (state.showValidationError) error else "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Column {
                NumericKeypad(onDigit = onDigit, onBackspace = onBackspace, onClear = onClear)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onContinue,
                    enabled = state.canContinue,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Text(stringResource(R.string.amount_continue))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AmountPreview() {
    PosTheme {
        val amount = Money(12_550)
        AmountContent(AmountUiState(amount, AmountPolicy.validate(amount)), {}, {}, {}, {}, {})
    }
}
