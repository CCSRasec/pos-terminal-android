package dev.ccsrasec.posterminal.feature.method

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ccsrasec.posterminal.R
import dev.ccsrasec.posterminal.domain.money.Money
import dev.ccsrasec.posterminal.domain.money.MoneyFormatter
import dev.ccsrasec.posterminal.domain.payment.InstallmentPolicy
import dev.ccsrasec.posterminal.domain.payment.PaymentMethod
import dev.ccsrasec.posterminal.ui.theme.PosTheme

@Composable
fun PaymentMethodScreen(
    onMethodSelected: (Money, PaymentMethod) -> Unit,
    onBack: () -> Unit,
    viewModel: PaymentMethodViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    PaymentMethodContent(state, { onMethodSelected(state.amount, it) }, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentMethodContent(
    state: PaymentMethodUiState,
    onSelect: (PaymentMethod) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.method_title)) },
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
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                MoneyFormatter.format(state.amount),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(16.dp),
            )
            LazyColumn {
                item { MethodItem(stringResource(R.string.method_debit)) { onSelect(PaymentMethod.Debit) } }
                item { MethodItem(stringResource(R.string.method_credit_full)) { onSelect(PaymentMethod.CreditFull) } }
                item {
                    ListItem(
                        headlineContent = {
                            Text(
                                stringResource(R.string.method_credit_installments),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        },
                        supportingContent =
                            if (state.installmentsAvailable) {
                                null
                            } else {
                                {
                                    Text(
                                        stringResource(
                                            R.string.method_installments_unavailable,
                                            MoneyFormatter.format(state.minimumForInstallments),
                                            MoneyFormatter.format(InstallmentPolicy.MINIMUM_INSTALLMENT),
                                        ),
                                    )
                                }
                            },
                    )
                }
                items(state.installmentOptions, key = { it.count }) { option ->
                    val label =
                        if (option.isEven) {
                            stringResource(
                                R.string.method_installment_option,
                                option.count,
                                MoneyFormatter.format(option.first),
                            )
                        } else {
                            stringResource(
                                R.string.method_installment_option_uneven,
                                MoneyFormatter.format(option.first),
                                option.count - 1,
                                MoneyFormatter.format(option.others),
                            )
                        }
                    MethodItem(label, Modifier.padding(start = 16.dp)) { onSelect(option.method) }
                }
            }
        }
    }
}

@Composable
private fun MethodItem(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    ListItem(headlineContent = { Text(label) }, modifier = modifier.clickable(onClick = onClick))
    HorizontalDivider()
}

@Preview(showBackground = true)
@Composable
private fun PaymentMethodPreview() {
    PosTheme {
        PaymentMethodContent(
            PaymentMethodUiState(
                Money(10_000),
                listOf(
                    InstallmentOption(2, Money(5_000), Money(5_000)),
                    InstallmentOption(3, Money(3_334), Money(3_333)),
                ),
            ),
            {},
            {},
        )
    }
}
