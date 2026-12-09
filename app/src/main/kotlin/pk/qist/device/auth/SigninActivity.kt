package pk.qist.device.auth

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pk.qist.device.R
import pk.qist.device.container
import pk.qist.device.data.DeviceState
import pk.qist.device.data.Enrolment
import pk.qist.device.ui.theme.QistLockColors

/** Intent extras choose presentation only; they never authorize sign-in or carry any secrets. */
class SigninActivity : ComponentActivity() {
    private var busy by mutableStateOf(false)
    private var refreshing by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)
    private var outcome by mutableStateOf<String?>(null)
    private var reviewOnly by mutableStateOf(false)
    private var selected by mutableStateOf<SigninRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        reviewOnly = intent.getBooleanExtra(REVIEW_ONLY, false)
        setContent {
            MaterialTheme(colorScheme = QistLockColors) {
                val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
                val requests by container.customerSignin.requests.collectAsStateWithLifecycle()
                val unavailable by container.customerSignin.unavailable.collectAsStateWithLifecycle()
                val deviceState by container.store.data.collectAsStateWithLifecycle(initialValue = DeviceState())
                LaunchedEffect(reviewOnly, requests) {
                    if (reviewOnly && selected == null && outcome == null) {
                        selected = requests.firstOrNull { it.kind == "match" } ?: requests.firstOrNull()
                    }
                }
                if (reviewOnly) {
                    Box(Modifier.fillMaxSize())
                } else {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(
                            modifier = Modifier.fillMaxSize().safeDrawingPadding()
                                .verticalScroll(rememberScrollState()).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            Column(
                                Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(painterResource(R.drawable.qist_badge), null, Modifier.size(32.dp))
                                    Text(
                                        "Qist",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(
                                    Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Image(painterResource(R.drawable.qist_badge), null, Modifier.size(104.dp))
                                    Text(
                                        if (deviceState.enrolment is Enrolment.Enrolled) {
                                            "Qist Lock is active"
                                        } else {
                                            "Qist Lock"
                                        },
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        "Manage secure sign-in requests for this phone.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                unavailable?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
                                if (requests.isEmpty() && unavailable == null) {
                                    Text(
                                        if (refreshing) {
                                            "Checking for sign-in requests…"
                                        } else {
                                            "No pending sign-in requests."
                                        }
                                    )
                                }
                                requests.forEach { request ->
                                    OutlinedButton(
                                        onClick = {
                                            selected = request
                                            message = null
                                            outcome = null
                                        },
                                        enabled = !busy && unavailable == null,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                                    ) { Text("Review sign-in request", color = MaterialTheme.colorScheme.onBackground) }
                                }
                                if (Build.VERSION.SDK_INT >= 33 &&
                                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    OutlinedButton(
                                        onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                    ) { Text("Allow sign-in notifications") }
                                }
                                if (unavailable != null) {
                                    Button(
                                        onClick = { refresh() },
                                        enabled = !refreshing,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                    ) {
                                        Text("Try again")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { finish() },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                ) {
                                    Text("Close", color = MaterialTheme.colorScheme.onBackground)
                                }
                            }
                        }
                    }
                }
                val request = selected
                if (reviewOnly || request != null) {
                    ReviewSheet(
                        request = request,
                        available = request != null && requests.any { it.requestId == request.requestId },
                        busy = busy,
                        refreshing = refreshing,
                        unavailable = unavailable,
                        message = message,
                        outcome = outcome,
                        onDecide = { approve, number -> request?.let { decide(it, approve, number) } },
                        onShowCode = { callback -> request?.let { showCode(it, callback) } },
                        onRetry = { refresh() },
                        onClose = {
                            if (reviewOnly) {
                                finish()
                            } else {
                                selected = null
                                outcome = null
                                message = null
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (selected == null && intent.getBooleanExtra(REVIEW_ONLY, false)) reviewOnly = true
        refresh()
    }

    override fun onStart() {
        super.onStart()
        refresh()
    }

    private fun refresh() {
        if (busy || refreshing) return
        refreshing = true
        lifecycleScope.launch {
            try {
                container.customerSignin.refresh()
            } finally {
                refreshing = false
            }
        }
    }

    private fun unlocked(): Boolean {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!keyguard.isDeviceLocked) return true
        message = "Unlock this phone, then review the request again."
        if (Build.VERSION.SDK_INT >= 26) keyguard.requestDismissKeyguard(this, null)
        return false
    }

    private fun showCode(request: SigninRequest, onCode: (String) -> Unit) {
        if (busy || !unlocked()) return
        busy = true
        message = null
        lifecycleScope.launch {
            try {
                val code = container.customerSignin.showCode(request)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) onCode(code)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "This code is unavailable or expired. Try again."
            } finally {
                busy = false
            }
        }
    }

    private fun decide(request: SigninRequest, approve: Boolean, number: String) {
        if (busy || !unlocked()) return
        busy = true
        message = null
        lifecycleScope.launch {
            try {
                container.customerSignin.decide(request, approve, number)
                outcome = if (approve) "Sign-in approved" else "Request rejected"
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "Could not verify the request. It may have expired or been resolved on another phone."
                container.customerSignin.refresh()
            } finally {
                busy = false
            }
        }
    }

    companion object {
        private const val REVIEW_ONLY = "qist.review_only"

        internal fun reviewIntent(context: Context): Intent = Intent(context, SigninActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(REVIEW_ONLY, true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewSheet(
    request: SigninRequest?,
    available: Boolean,
    busy: Boolean,
    refreshing: Boolean,
    unavailable: String?,
    message: String?,
    outcome: String?,
    onDecide: (Boolean, String) -> Unit,
    onShowCode: ((String) -> Unit) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    val blocking by rememberUpdatedState(busy)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !blocking }
    )
    val scope = rememberCoroutineScope()
    val close by rememberUpdatedState(onClose)
    val retry by rememberUpdatedState(onRetry)
    var matching by remember(request?.requestId) { mutableStateOf(false) }
    var number by remember(request?.requestId) { mutableStateOf("") }
    var code by remember(request?.requestId) { mutableStateOf<String?>(null) }
    LaunchedEffect(request?.requestId) {
        if (request != null) {
            delay((signinExpiry(request.expiresAt) - System.currentTimeMillis()).coerceIn(0, 180_000))
            code = null
            retry()
        }
    }
    LaunchedEffect(outcome) {
        if (outcome != null) {
            delay(1200)
            sheetState.hide()
            close()
        }
    }
    ModalBottomSheet(
        onDismissRequest = { if (!busy) onClose() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        scrimColor = Color.Black.copy(alpha = 0.55f)
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(painterResource(R.drawable.qist_badge), null, Modifier.size(64.dp))
            val stage = when {
                outcome != null -> "outcome"
                refreshing && request == null -> "loading"
                unavailable != null || !available -> "unavailable"
                matching -> "matching"
                else -> "review"
            }
            AnimatedContent(targetState = stage, label = "Sign-in review") { current ->
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (current) {
                        "outcome" -> {
                            ReviewHeading(outcome.orEmpty(), "You can return to what you were doing.")
                        }

                        "loading" -> ReviewHeading("Checking request", "Please wait while Qist verifies this request.")

                        "unavailable" -> {
                            ReviewHeading(
                                "Request unavailable",
                                unavailable ?: message ?: "This request has expired or was resolved."
                            )
                            Button(
                                onClick = onRetry,
                                enabled = !refreshing && !busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            ) {
                                Text("Try again")
                            }
                        }

                        "matching" -> {
                            ReviewHeading("Match the number", "Select the number displayed on your other phone.")
                            if (request?.kind == "match") {
                                BoxWithConstraints(Modifier.fillMaxWidth()) {
                                    if (maxWidth >= 260.dp && LocalDensity.current.fontScale <= 1.5f) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            request.choices.forEach { choice ->
                                                MatchChoice(
                                                    choice,
                                                    enabled = !busy && available && unavailable == null,
                                                    onSelect = { onDecide(true, choice) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            request.choices.forEach { choice ->
                                                MatchChoice(
                                                    choice,
                                                    enabled = !busy && available && unavailable == null,
                                                    onSelect = { onDecide(true, choice) },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = number,
                                    onValueChange = { number = it.filter(Char::isDigit).take(3) },
                                    label = { Text("Three-digit number") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    enabled = !busy
                                )
                                Button(
                                    onClick = { onDecide(true, number) },
                                    enabled = !busy && available && unavailable == null &&
                                        number.matches(Regex("[0-9]{3}")),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                ) { Text("Approve sign-in") }
                            }
                        }

                        else -> {
                            ReviewHeading(
                                "Are you signing in?",
                                "Only continue if you started this sign-in on another phone. " +
                                    "Never approve a request from a caller."
                            )
                            Button(
                                onClick = { if (request?.kind == "otp") onShowCode { code = it } else matching = true },
                                enabled = !busy && available && unavailable == null,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                            ) { Text(if (request?.kind == "otp") "Show sign-in code" else "Approve request") }
                        }
                    }
                }
            }
            if (stage == "review" && request?.kind == "otp") {
                code?.let { LockerCodeCard(it, request.expiresAt) { code = null } }
            }
            if (stage == "review" || stage == "matching") {
                OutlinedButton(
                    onClick = { onDecide(false, "") },
                    enabled = !busy && available && unavailable == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                ) { Text("Reject request", color = MaterialTheme.colorScheme.onBackground) }
                message?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        close()
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Close", color = MaterialTheme.colorScheme.onBackground) }
        }
    }
}

@Composable
private fun MatchChoice(choice: String, enabled: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onSelect,
        modifier = modifier.heightIn(min = 56.dp),
        enabled = enabled,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            choice,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun ReviewHeading(title: String, message: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
