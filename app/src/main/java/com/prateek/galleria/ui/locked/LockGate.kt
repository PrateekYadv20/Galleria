package com.prateek.galleria.ui.locked

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.prateek.galleria.data.locked.LockType
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prateek.galleria.data.locked.LockKey
import com.prateek.galleria.data.locked.LockSession
import com.prateek.galleria.ui.LocalAppContainer
import com.prateek.galleria.ui.transition.isScreenClosing
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import com.prateek.galleria.ui.components.systemBarsAndCutout
import com.prateek.galleria.ui.settings.GalleriaSwitch
import com.prateek.galleria.ui.theme.onStrongAccent
import com.prateek.galleria.ui.theme.strongAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Lock Folder's screens show [content] only while it is unlocked; otherwise its password
 * screen (or, the first time, setting the password up) takes their place. [onBack] leaves.
 *
 * A screen on its way out keeps showing what it showed: locking as it closes never flashes the
 * password screen or asks for a fingerprint (and one that was locked stays locked).
 */
@Composable
fun LockGate(onBack: () -> Unit, content: @Composable () -> Unit) {
    val closing = isScreenClosing()
    val wasOpen = remember { mutableStateOf(LockSession.unlocked) }
    SideEffect { if (!closing) wasOpen.value = LockSession.unlocked }
    if (LockSession.unlocked || (closing && wasOpen.value)) {
        content()
    } else {
        LockScreen(onUnlocked = LockSession::unlock, onBack = onBack)
    }
}

/** Fingerprint or face unlock can be used: the phone has it and something is enrolled. */
fun canUseBiometric(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        context.getSystemService(BiometricManager::class.java)
            ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

/** The phone has a screen lock (PIN, pattern or password) that can stand in for a forgotten password. */
private fun canUseScreenLock(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        context.getSystemService(BiometricManager::class.java)
            ?.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

/** Android's own fingerprint / face sheet; [onFallback] when it's dismissed or "Use password" is tapped. */
@RequiresApi(Build.VERSION_CODES.R)
private fun askBiometric(context: Context, onSuccess: () -> Unit, onFallback: () -> Unit = {}) {
    val executor = context.mainExecutor
    val prompt = BiometricPrompt.Builder(context)
        .setTitle("Unlock Lock Folder")
        .setSubtitle("Use your fingerprint or face")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        .setNegativeButton("Use password", executor) { _, _ -> onFallback() }
        .setConfirmationRequired(false)
        .build()
    prompt.authenticate(
        CancellationSignal(),
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = onFallback()
        },
    )
}

/** Android's screen lock sheet (PIN, pattern or password): proves it's the phone's owner. */
@RequiresApi(Build.VERSION_CODES.R)
private fun askScreenLock(context: Context, onSuccess: () -> Unit) {
    val executor = context.mainExecutor
    val prompt = BiometricPrompt.Builder(context)
        .setTitle("Reset Lock Folder password")
        .setSubtitle("Confirm your screen lock")
        .setAllowedAuthenticators(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
    prompt.authenticate(
        CancellationSignal(),
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onSuccess()
        },
    )
}

private enum class LockMode { SETUP, UNLOCK, RESET }

/**
 * The lock screen: set up the first time (a 4-digit PIN or a pattern, picked here), then unlock
 * (fingerprint or face straight away when it's on), or reset a forgotten one with the phone's
 * screen lock. No keyboard: a number pad, or a 3×3 grid of boxes to connect.
 */
@Composable
private fun LockScreen(onUnlocked: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val key = LocalAppContainer.current.lockKey
    var mode by rememberSaveable { mutableStateOf(if (key.isSet) LockMode.UNLOCK else LockMode.SETUP) }
    BackHandler(onBack = onBack)
    val biometricReady = remember { canUseBiometric(context) }

    LockPage(onBack = onBack) {
        when (mode) {
            LockMode.UNLOCK -> UnlockForm(
                key = key,
                biometric = biometricReady && key.biometric,
                onUnlocked = onUnlocked,
                onForgot = if (canUseScreenLock(context)) {
                    {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) askScreenLock(context) { mode = LockMode.RESET }
                    }
                } else {
                    null
                },
            )
            LockMode.SETUP, LockMode.RESET -> SecretSetup(
                offerBiometric = biometricReady,
                biometricDefault = if (mode == LockMode.SETUP) true else key.biometric,
                showWarning = mode == LockMode.SETUP,
                onSave = { secret, type, biometric ->
                    key.set(secret, type)
                    key.biometric = biometric
                },
                onSaved = onUnlocked,
            )
        }
    }
}

/** The frame the lock screens share: a back arrow, the header near the top, the pad at the bottom. */
@Composable
fun LockPage(onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBarsAndCutout())
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
        IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
    }
}

/** The boxy lock badge, the title and the line under it (red while it reports a mistake). */
@Composable
private fun LockHeader(title: String, message: String, error: Boolean = false) {
    val theme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(60.dp)
            .background(theme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = theme.onSurface, modifier = Modifier.size(26.dp))
    }
    Spacer(Modifier.height(16.dp))
    Text(title, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, color = theme.onSurface, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(
        message,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = if (error) theme.error else theme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ColumnScope.UnlockForm(key: LockKey, biometric: Boolean, onUnlocked: () -> Unit, onForgot: (() -> Unit)?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val type = remember { key.type }
    var entry by rememberSaveable { mutableStateOf("") }
    var pattern by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var waitMs by remember { mutableStateOf(key.waitMs()) }
    // Counts down a wait after too many wrong tries.
    LaunchedEffect(waitMs > 0) {
        while (waitMs > 0) {
            delay(1_000)
            waitMs = key.waitMs()
        }
    }
    val askFace = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) askBiometric(context, onSuccess = onUnlocked)
    }
    // Fingerprint or face straight away (once this screen is fully up, not while one is still
    // coming or going); the PIN or pattern stays there underneath.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) {
        if (biometric) {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            askFace()
        }
    }
    val locked = waitMs > 0
    fun submit(secret: String) {
        if (checking || locked) return
        checking = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) { key.check(secret) }
            checking = false
            if (ok) {
                onUnlocked()
            } else {
                entry = ""
                pattern = emptyList()
                waitMs = key.waitMs()
                error = when (type) {
                    LockType.PIN -> "Wrong PIN. Try again"
                    LockType.PATTERN -> "Wrong pattern. Try again"
                    LockType.PASSWORD -> "Wrong password"
                }
            }
        }
    }
    // The 4th digit shows filled for a moment before it's checked.
    LaunchedEffect(entry) {
        if (type == LockType.PIN && entry.length == LockKey.PIN_LENGTH) {
            delay(120)
            submit(entry)
        }
    }
    val message = when {
        locked -> "Too many tries. Try again in ${(waitMs + 999) / 1000} s"
        error != null -> error!!
        type == LockType.PIN -> "Type your PIN"
        type == LockType.PATTERN -> "Draw your pattern"
        else -> "Type your password"
    }
    LockHeader("Lock Folder", message, error = locked || error != null)
    when (type) {
        LockType.PIN -> {
            Spacer(Modifier.height(26.dp))
            PinBoxes(entry.length, error = error != null)
            Spacer(Modifier.weight(1f))
            NumberPad(
                enabled = !locked && !checking,
                onDigit = { d ->
                    if (entry.length < LockKey.PIN_LENGTH) {
                        entry += d
                        error = null
                    }
                },
                onDelete = {
                    entry = entry.dropLast(1)
                    error = null
                },
                onBiometric = if (biometric) askFace else null,
            )
        }
        LockType.PATTERN -> {
            Spacer(Modifier.height(26.dp))
            PatternGrid(pattern, error = error != null, enabled = !locked && !checking) { box ->
                if (box !in pattern) {
                    pattern = pattern + box
                    error = null
                }
            }
            Spacer(Modifier.weight(1f))
            if (biometric) {
                BoxButton("Use fingerprint or face", primary = false, modifier = Modifier.fillMaxWidth(), onClick = askFace)
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BoxButton("Clear", primary = false, modifier = Modifier.weight(1f)) {
                    pattern = emptyList()
                    error = null
                }
                BoxButton("Unlock", primary = pattern.size >= LockKey.MIN_PATTERN, modifier = Modifier.weight(1f)) {
                    if (pattern.size >= LockKey.MIN_PATTERN) submit(pattern.joinToString(","))
                }
            }
        }
        LockType.PASSWORD -> {
            // Set before PINs and patterns: still opens with it; Lock Folder's ⋮ menu changes it.
            Spacer(Modifier.height(24.dp))
            PasswordField(
                value = entry,
                onValueChange = {
                    entry = it
                    error = null
                },
                label = "Password",
                imeAction = ImeAction.Done,
                onDone = { submit(entry) },
                autoFocus = !biometric,
                enabled = !locked,
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(if (checking) "Checking…" else "Unlock", enabled = entry.isNotEmpty() && !checking && !locked) { submit(entry) }
            if (biometric) {
                TextButton(onClick = askFace) { Text("Use fingerprint or face") }
            }
            Spacer(Modifier.weight(1f))
        }
    }
    if (onForgot != null) {
        TextButton(onClick = onForgot, modifier = Modifier.padding(top = 6.dp)) {
            Text(
                when (type) {
                    LockType.PIN -> "Forgot PIN?"
                    LockType.PATTERN -> "Forgot pattern?"
                    LockType.PASSWORD -> "Forgot password?"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Choosing a 4-digit PIN or a pattern (a box switch picks which), entered twice, plus whether
 * fingerprint or face unlock is on. Used to set Lock Folder up, after a forgotten one, and to
 * change it from inside.
 */
@Composable
fun ColumnScope.SecretSetup(
    offerBiometric: Boolean,
    biometricDefault: Boolean,
    showWarning: Boolean,
    /** Slow (it hashes the secret): run off the main thread by the form. */
    onSave: (secret: String, type: LockType, biometric: Boolean) -> Unit,
    /** Back on the main thread, once [onSave] is done. */
    onSaved: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var type by rememberSaveable { mutableStateOf(LockType.PIN) }
    var first by rememberSaveable { mutableStateOf<String?>(null) }
    var entry by rememberSaveable { mutableStateOf("") }
    var pattern by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var biometric by rememberSaveable { mutableStateOf(biometricDefault) }
    var saving by remember { mutableStateOf(false) }
    val isPin = type == LockType.PIN

    fun finish(secret: String) {
        val chosen = first
        when {
            chosen == null -> {
                first = secret
                entry = ""
                pattern = emptyList()
                error = null
            }
            secret == chosen -> {
                saving = true
                scope.launch {
                    withContext(Dispatchers.Default) { onSave(secret, type, biometric && offerBiometric) }
                    onSaved()
                }
            }
            else -> {
                first = null
                entry = ""
                pattern = emptyList()
                error = "Those didn’t match. Start again"
            }
        }
    }
    LaunchedEffect(entry) {
        if (isPin && entry.length == LockKey.PIN_LENGTH) {
            delay(120)
            finish(entry)
        }
    }

    val confirming = first != null
    val title = when {
        confirming -> if (isPin) "Type the PIN again" else "Draw it again"
        else -> if (isPin) "Choose a PIN" else "Draw a pattern"
    }
    val message = error ?: when {
        confirming -> "To make sure it’s right"
        isPin -> "4 digits, just for Lock Folder"
        else -> "Connect at least ${LockKey.MIN_PATTERN} boxes"
    }
    LockHeader(title, message, error = error != null)
    if (!confirming) {
        Spacer(Modifier.height(18.dp))
        BoxSwitch(
            options = listOf(LockType.PIN to "PIN", LockType.PATTERN to "Pattern"),
            selected = type,
        ) {
            type = it
            entry = ""
            pattern = emptyList()
            error = null
        }
    }
    Spacer(Modifier.height(26.dp))
    if (isPin) {
        PinBoxes(entry.length, error = error != null)
    } else {
        PatternGrid(pattern, error = error != null, enabled = !saving) { box ->
            if (box !in pattern) {
                pattern = pattern + box
                error = null
            }
        }
    }
    if (showWarning && !confirming) {
        Text(
            "Uninstalling Galleria deletes locked albums. Move them out first.",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp),
        )
    }
    Spacer(Modifier.weight(1f))
    if (offerBiometric && !confirming) {
        BiometricRow(biometric) { biometric = it }
        Spacer(Modifier.height(12.dp))
    }
    if (isPin) {
        NumberPad(
            enabled = !saving,
            onDigit = { d ->
                if (entry.length < LockKey.PIN_LENGTH) {
                    entry += d
                    error = null
                }
            },
            onDelete = {
                entry = entry.dropLast(1)
                error = null
            },
            onBiometric = null,
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BoxButton("Clear", primary = false, modifier = Modifier.weight(1f)) {
                pattern = emptyList()
                error = null
            }
            BoxButton(if (confirming) "Confirm" else "Next", primary = pattern.size >= LockKey.MIN_PATTERN, modifier = Modifier.weight(1f)) {
                if (pattern.size >= LockKey.MIN_PATTERN) {
                    finish(pattern.joinToString(","))
                } else {
                    pattern = emptyList()
                    error = "Connect at least ${LockKey.MIN_PATTERN} boxes"
                }
            }
        }
    }
}

/** Two or three choices in one boxy strip; the chosen one filled. */
@Composable
private fun <T> BoxSwitch(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val theme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(theme.onSurface.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) theme.strongAccent else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) theme.onStrongAccent else theme.onSurface)
            }
        }
    }
}

/** One square box per digit, filled as it's typed (red after a wrong try). */
@Composable
private fun PinBoxes(filled: Int, error: Boolean) {
    val theme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(LockKey.PIN_LENGTH) { i ->
            val on = i < filled
            val edge = when {
                error -> theme.error
                on -> theme.strongAccent
                else -> theme.onSurface.copy(alpha = 0.25f)
            }
            Box(
                Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (on) theme.strongAccent else Color.Transparent)
                    .border(2.dp, edge, RoundedCornerShape(6.dp)),
            )
        }
    }
}

/** 1–9, then [onBiometric]'s fingerprint key (or nothing), 0 and delete: boxy keys, no keyboard. */
@Composable
private fun NumberPad(enabled: Boolean, onDigit: (Char) -> Unit, onDelete: () -> Unit, onBiometric: (() -> Unit)?) {
    val theme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val rows = listOf("123", "456", "789", "B0D")
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { k ->
                    val digit = k.isDigit()
                    val shown = digit || k == 'D' || (k == 'B' && onBiometric != null)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(62.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (digit) theme.onSurface.copy(alpha = 0.08f) else Color.Transparent)
                            .then(
                                if (shown) {
                                    Modifier.clickable(enabled = enabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        when (k) {
                                            'D' -> onDelete()
                                            'B' -> onBiometric?.invoke()
                                            else -> onDigit(k)
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            digit -> Text(k.toString(), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = theme.onSurface)
                            k == 'D' -> Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Delete", tint = theme.onSurface)
                            k == 'B' && onBiometric != null -> Icon(Icons.Outlined.Fingerprint, contentDescription = "Use fingerprint or face", tint = theme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

/** Box size and gap of the pattern grid. */
private val PatternBox = 80.dp
private val PatternGap = 12.dp

/**
 * The 3×3 pattern: tap boxes one by one, or slide across them; each box joins the pattern once
 * ([onAdd] with its number, 0–8 left to right, top to bottom) and a line links them in order.
 */
@Composable
private fun PatternGrid(chosen: List<Int>, error: Boolean, enabled: Boolean, onAdd: (Int) -> Unit) {
    val theme = MaterialTheme.colorScheme
    val add by rememberUpdatedState(onAdd)
    val lineColor = if (error) theme.error else theme.strongAccent
    val side = PatternBox * 3 + PatternGap * 2
    Box(
        Modifier
            .size(side)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val step = (PatternBox + PatternGap).toPx()
                val box = PatternBox.toPx()
                fun boxAt(position: Offset): Int? {
                    val col = (position.x / step).toInt()
                    val row = (position.y / step).toInt()
                    if (col !in 0..2 || row !in 0..2) return null
                    if (position.x - col * step > box || position.y - row * step > box) return null
                    return row * 3 + col
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    boxAt(down.position)?.let(add)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        boxAt(change.position)?.let(add)
                        change.consume()
                    }
                }
            },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PatternGap)) {
            repeat(3) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(PatternGap)) {
                    repeat(3) { col ->
                        val on = (row * 3 + col) in chosen
                        Box(
                            Modifier
                                .size(PatternBox)
                                .background(theme.onSurface.copy(alpha = if (on) 0.14f else 0.07f), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(if (on) 22.dp else 12.dp)
                                    .background(
                                        when {
                                            error && on -> theme.error
                                            on -> theme.strongAccent
                                            else -> theme.onSurface.copy(alpha = 0.35f)
                                        },
                                        RoundedCornerShape(6.dp),
                                    ),
                            )
                        }
                    }
                }
            }
        }
        // The line joining the boxes in order, over them.
        Canvas(Modifier.matchParentSize()) {
            val step = (PatternBox + PatternGap).toPx()
            val half = PatternBox.toPx() / 2
            fun centre(i: Int) = Offset((i % 3) * step + half, (i / 3) * step + half)
            chosen.zipWithNext().forEach { (a, b) ->
                drawLine(lineColor, centre(a), centre(b), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/** "Fingerprint or face" with its switch, in a box of its own, clearly readable. */
@Composable
private fun BiometricRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val theme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(theme.onSurface.copy(alpha = 0.07f))
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(theme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = theme.onSurface, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("Fingerprint or face", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = theme.onSurface)
            Text("Unlock without typing", fontSize = 13.sp, color = theme.onSurfaceVariant)
        }
        GalleriaSwitch(on)
    }
}

/** A boxy button: filled in the palette's strong colour when [primary], plain otherwise. */
@Composable
private fun BoxButton(text: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (primary) theme.strongAccent else theme.onSurface.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (primary) theme.onStrongAccent else theme.onSurface)
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    imeAction: ImeAction,
    onDone: () -> Unit = {},
    autoFocus: Boolean = false,
    enabled: Boolean = true,
) {
    var shown by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(autoFocus) { if (autoFocus) runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = { shown = !shown }) {
                Icon(
                    if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (shown) "Hide password" else "Show password",
                )
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.strongAccent,
            focusedLabelColor = MaterialTheme.colorScheme.strongAccent,
            cursorColor = MaterialTheme.colorScheme.strongAccent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus),
    )
}

@Composable
private fun ErrorLine(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.error,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 6.dp),
    )
}

/** The boxy button the lock screens end with, in the palette's strong colour. */
@Composable
private fun PrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val theme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = theme.strongAccent, contentColor = theme.onStrongAccent),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
