package dev.ccsrasec.posterminal.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.ccsrasec.posterminal.feature.amount.AmountScreen
import dev.ccsrasec.posterminal.feature.history.HistoryScreen
import dev.ccsrasec.posterminal.feature.method.PaymentMethodScreen
import dev.ccsrasec.posterminal.feature.payment.PaymentScreen

@Composable
fun PosNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AmountRoute) {
        composable<AmountRoute> {
            AmountScreen(
                onContinue = { amount -> navController.navigate(PaymentMethodRoute(amount.cents)) },
                onOpenHistory = { navController.navigate(HistoryRoute) },
            )
        }
        composable<PaymentMethodRoute> {
            PaymentMethodScreen(
                onMethodSelected = { amount, method ->
                    val (code, installments) = PaymentMethodArg.encode(method)
                    navController.navigate(PaymentRoute(amount.cents, code, installments))
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable<PaymentRoute> {
            PaymentScreen(
                onNewSale = {
                    navController.navigate(AmountRoute) { popUpTo(AmountRoute) { inclusive = true } }
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable<HistoryRoute> {
            HistoryScreen(onBack = { navController.popBackStack() })
        }
    }
}
