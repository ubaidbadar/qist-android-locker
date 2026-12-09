package pk.qist.device.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pk.qist.device.R

@Composable
internal fun PaymentMethodsSummary(screen: LockScreenUi) {
    if (screen.paymentMethods.isEmpty()) return
    Surface(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.lock_bank_details), style = MaterialTheme.typography.titleMedium)
            screen.retailerName?.let { Text(it) }
            screen.paymentMethods.forEach { account ->
                Column {
                    if (account.bankName.isNotBlank()) Text(account.bankName)
                    if (account.accountTitle.isNotBlank()) Text(account.accountTitle)
                    Text(account.accountNumber)
                }
            }
        }
    }
}
