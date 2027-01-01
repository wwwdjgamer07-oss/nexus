package org.nexus.app.donate

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import org.nexus.app.R
import org.nexus.app.ui.Notice
import org.nexus.app.ui.QrCode
import java.math.BigDecimal
import java.net.URLEncoder
import java.security.SecureRandom

private val PRESETS = listOf("50", "100", "250", "500")

/** Most banks allow no more per payment. */
private val MAX_AMOUNT = BigDecimal(100_000)
private const val MAX_NOTE = 50

/** Rupees with two decimals, or null if this is no amount that UPI can carry. */
fun upiAmount(text: String): String? {
    if (!Regex("\\d{1,6}(\\.\\d{1,2})?").matches(text)) return null
    val amount = BigDecimal(text)
    return if (amount.signum() > 0 && amount <= MAX_AMOUNT) amount.setScale(2).toPlainString() else null
}

/** Different for every payment. */
fun upiReference(now: Long = System.currentTimeMillis()) = "NEX-$now-${ByteArray(2).also(SecureRandom()::nextBytes).toHexString()}"

/** [amount] comes from [upiAmount]. */
fun upiUri(amount: String, note: String, reference: String): String {
    val about = URLEncoder.encode(note.trim().ifEmpty { "Support NEXUS" }, "UTF-8").replace("+", "%20")
    return "upi://pay?pa=${DonationConfig.UPI_ID}&pn=${DonationConfig.PAYEE}&am=$amount&cu=INR&tr=$reference&tn=$about"
}

/** False if no app on this phone opens it. */
private fun Context.view(uri: String) = try {
    startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportSheet(onClose: () -> Unit) {
    val context = LocalContext.current
    val intact = remember { DonationIntegrity.isIntact(context) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(24.dp, 0.dp, 24.dp, 24.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
        ) {
            Text("Support NEXUS", style = MaterialTheme.typography.titleLarge)
            if (!intact) {
                Notice("Not verified", "Donation target could not be verified. Download official NEXUS from GitHub Releases.", icon = R.drawable.ic_lock)
                return@Column
            }
            PrimaryTabRow(tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("UPI (India)") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Global / Card") })
            }
            if (tab == 0) Upi() else Sponsors()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Upi() {
    val context = LocalContext.current
    var amount by rememberSaveable { mutableStateOf(PRESETS[1]) }
    var custom by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<String?>(null) }
    val valid = upiAmount(amount)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PRESETS.forEach { FilterChip(!custom && amount == it, { amount = it; custom = false }, { Text("₹$it") }) }
        FilterChip(custom, { custom = true; amount = "" }, { Text("Custom") })
    }
    if (custom) OutlinedTextField(
        amount, { amount = it.take(9) }, Modifier.fillMaxWidth(), label = { Text("Amount in ₹") }, singleLine = true,
        isError = amount.isNotEmpty() && valid == null, supportingText = { Text("Up to ₹1,00,000, like 75 or 75.50") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
    OutlinedTextField(note, { note = it.take(MAX_NOTE) }, Modifier.fillMaxWidth(), label = { Text("Note (optional)") }, singleLine = true)
    if (valid == null) return
    // A new reference whenever anything changes.
    val uri = remember(valid, note, round) { upiUri(valid, note, upiReference()) }
    Text("NEXUS Project · ₹$valid", style = MaterialTheme.typography.titleMedium)
    QrCode(uri, "QR code to pay ₹$valid to the NEXUS Project", 260.dp)
    Text("Scan with any UPI app", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button({ problem = if (context.view(uri)) null else "No UPI app found on this phone. Scan the QR code with another one." }, Modifier.fillMaxWidth()) { Text("Pay with UPI App") }
    TextButton({ round++ }) { Text("Generate New QR") }
    problem?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
    Text(
        "For transparency, your UPI app will display the verified account name before you approve payment.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
    )
}

@Composable
private fun Sponsors() {
    val context = LocalContext.current
    var problem by remember { mutableStateOf(false) }
    Text("Support the NEXUS Project by card from any country, through GitHub Sponsors. It opens in your browser.", textAlign = TextAlign.Center)
    Button({ problem = !context.view(DonationConfig.SPONSORS_URL) }, Modifier.fillMaxWidth()) { Text("Open GitHub Sponsors") }
    if (problem) Text("No browser found on this phone.", color = MaterialTheme.colorScheme.error)
}
