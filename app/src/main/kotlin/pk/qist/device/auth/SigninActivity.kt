package pk.qist.device.auth

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import pk.qist.device.data.Enrolment
import pk.qist.device.ui.theme.QistLockColors

/** The request comes from authenticated repository state. Intent extras can only request review. */
class SigninActivity : ComponentActivity() {
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)
    private var outcome by mutableStateOf<String?>(null)
    private var modalOnly by mutableStateOf(false)
    private var review by mutableStateOf(false)
    private var loaded by mutableStateOf(false)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        modalOnly = intent.getBooleanExtra(EXTRA_REVIEW, false)
        review = modalOnly
        setContent {
            MaterialTheme(colorScheme = QistLockColors) {
                val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }
                val requests by container.customerSignin.requests.collectAsStateWithLifecycle()
                val unavailable by container.customerSignin.unavailable.collectAsStateWithLifecycle()
                val device by container.store.data.collectAsStateWithLifecycle(initialValue = null)
                val request = requests.firstOrNull()
                val dismiss = {
                    review = false
                    outcome = null
                    message = null
                    if (modalOnly) finish()
                }
                Box(Modifier.fillMaxSize()) {
                    if (!modalOnly) {
                        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            Column(
                                Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Image(painterResource(R.drawable.qist_badge), null, Modifier.size(32.dp))
                                    Text("Qist", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                }
                                Image(painterResource(R.drawable.qist_badge), null, Modifier.size(104.dp))
                                val enrolled = device?.enrolment is Enrolment.Enrolled
                                Text(
                                    if (device == null) "Checking device…" else if (enrolled) "Device protected" else "Device not enrolled",
                                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    if (enrolled) "Qist Lock is active on this phone." else "Sign-in protection is available on an enrolled phone.",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                                )
                                Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(if (unavailable != null) "Sign-in status unavailable" else if (!loaded) "Checking sign-in requests…" else if (request == null) "No pending requests" else "Sign-in request available",
                                            style = MaterialTheme.typography.titleMedium)
                                        unavailable?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
                                        if (request != null) {
                                            Button(onClick = { review = true }, enabled = !busy,
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                                                Text("Review sign-in request", style = MaterialTheme.typography.titleMedium)
                                            }
                                        } else if (unavailable != null) {
                                            OutlinedButton(onClick = { refresh() }, enabled = !busy,
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Try again") }
                                        }
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                    OutlinedButton(onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Allow sign-in notifications") }
                                }
                                OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)) { Text("Close") }
                            }
                        }
                    }
                    if (review) {
                        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                        ModalBottomSheet(
                            onDismissRequest = dismiss,
                            sheetState = sheetState,
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        ) {
                            Column(
                                Modifier.fillMaxWidth().widthIn(max = 480.dp).verticalScroll(rememberScrollState())
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Image(painterResource(R.drawable.qist_badge), null, Modifier.size(32.dp))
                                    Text("Qist", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                }
                                val result = outcome
                                if (result != null) {
                                    Text(result, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                    Text(if (result == "Sign-in approved") "You can continue on your other phone." else "This sign-in was denied.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                                    LaunchedEffect(result) { delay(1500); sheetState.hide(); dismiss() }
                                    Button(onClick = dismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Done") }
                                } else if (request == null || unavailable != null) {
                                    Text(if (unavailable != null) "Connection unavailable" else if (!loaded) "Checking sign-in request…" else "No pending request",
                                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                    (message ?: unavailable)?.let { Text(it, color = MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Center) }
                                    if (unavailable != null) Button(onClick = { refresh() }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Try again") }
                                    OutlinedButton(onClick = dismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Close") }
                                } else {
                                    SigninRequestContent(request, busy, message, onDecide = { approved, number ->
                                        decide(request, approved, number)
                                    }, onShowCode = { showCode(request, it) }, onExpire = { refresh() })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_REVIEW, false)) review = true
        refresh()
    }

    override fun onStart() {
        super.onStart()
        refresh()
    }

    private fun refresh() {
        if (busy) return
        lifecycleScope.launch {
            container.customerSignin.refresh()
            loaded = true
        }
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

    private fun unlocked(): Boolean {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!keyguard.isDeviceLocked) return true
        message = "Unlock this phone, then review the request again."
        if (Build.VERSION.SDK_INT >= 26) keyguard.requestDismissKeyguard(this, null)
        return false
    }

    private fun decide(request: SigninRequest, approve: Boolean, number: String) {
        if (busy || !unlocked()) return
        if (approve && request.choices.isNotEmpty() && number !in request.choices) return
        busy = true
        message = null
        lifecycleScope.launch {
            try {
                container.customerSignin.decide(request, approve, number)
                outcome = if (approve) "Sign-in approved" else "Request rejected"
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = "Could not verify this request. It may have expired or been answered on another phone."
                container.customerSignin.refresh()
            } finally {
                busy = false
            }
        }
    }

    internal companion object {
        const val EXTRA_REVIEW = "pk.qist.device.REVIEW_SIGNIN"
    }
}

/** All steps stay in the same animated sheet. The existing OTP is retained for older Customer APKs. */
@Composable
private fun SigninRequestContent(
    request: SigninRequest,
    busy: Boolean,
    message: String?,
    onDecide: (Boolean, String) -> Unit,
    onShowCode: ((String) -> Unit) -> Unit,
    onExpire: () -> Unit
) {
    var match by remember(request.requestId) { mutableStateOf(false) }
    var code by remember(request.requestId) { mutableStateOf<String?>(null) }
    var number by remember(request.requestId) { mutableStateOf("") }
    LaunchedEffect(request.requestId) {
        delay((signinExpiry(request.expiresAt) - System.currentTimeMillis()).coerceIn(0, 180_000))
        code = null
        onExpire()
    }
    AnimatedContent(
        targetState = match,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
        label = "sign-in step"
    ) { selecting ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Image(painterResource(R.drawable.qist_badge), null, Modifier.size(72.dp))
            Text(if (selecting) "Match the number" else "Are you signing in?",
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                if (selecting) "Choose the number shown on your other phone." else "Only approve a sign-in you started. Qist will never ask you to approve someone else's request.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Center) }
            if (request.kind == "otp") {
                code?.let { LockerCodeCard(it, request.expiresAt) { code = null } }
                Button(onClick = { onShowCode { code = it } }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Show sign-in code") }
            } else if (!selecting) {
                Button(onClick = { match = true }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text("Approve request", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            } else if (request.choices.size == 3) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    request.choices.forEach { choice ->
                        OutlinedButton(onClick = { onDecide(true, choice) }, enabled = !busy,
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)) {
                            Text(choice, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                OutlinedTextField(value = number, onValueChange = { number = it.filter(Char::isDigit).take(3) },
                    label = { Text("Three-digit number") }, singleLine = true, enabled = !busy,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                Button(onClick = { onDecide(true, number) }, enabled = !busy && number.matches(Regex("[0-9]{3}")),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Approve sign-in") }
            }
            OutlinedButton(onClick = { onDecide(false, "") }, enabled = !busy,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Reject request", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}
