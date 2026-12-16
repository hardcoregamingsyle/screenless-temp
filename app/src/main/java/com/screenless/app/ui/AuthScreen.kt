package com.screenless.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.screenless.app.auth.Auth
import com.screenless.app.auth.GoogleAuth
import com.screenless.app.data.Account
import kotlinx.coroutines.launch

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private val G_PATHS = listOf(
    "M45.12 24.5c0-1.56-.14-3.06-.4-4.5H24v8.51h11.84c-.51 2.75-2.06 5.08-4.39 6.64v5.52h7.11c4.16-3.83 6.56-9.47 6.56-16.17z" to Color(0xFF4285F4),
    "M24 46c5.94 0 10.92-1.97 14.56-5.33l-7.11-5.52c-1.97 1.32-4.49 2.1-7.45 2.1-5.73 0-10.58-3.87-12.31-9.07H4.34v5.7C7.96 41.07 15.4 46 24 46z" to Color(0xFF34A853),
    "M11.69 28.18C11.25 26.86 11 25.45 11 24s.25-2.86.69-4.18v-5.7H4.34C2.85 17.09 2 20.45 2 24c0 3.55.85 6.91 2.34 9.88l7.35-5.7z" to Color(0xFFFBBC05),
    "M24 10.75c3.23 0 6.13 1.11 8.41 3.29l6.31-6.31C34.91 4.18 29.93 2 24 2 15.4 2 7.96 6.93 4.34 14.12l7.35 5.7c1.73-5.2 6.58-9.07 12.31-9.07z" to Color(0xFFEA4335),
)

private val gPaths by lazy { G_PATHS.map { (d, c) -> PathParser().parsePathString(d).toPath() to c } }

@Composable
private fun GoogleG(size: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 48f, androidx.compose.ui.geometry.Offset.Zero) {
            for ((p, c) in gPaths) drawPath(p, c)
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    ime: ImeAction = ImeAction.Next,
    onImeDone: () -> Unit = {},
    secret: Boolean = false,
    invalid: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val line = when {
        invalid -> C.red
        focused -> C.blue
        else -> C.line
    }
    Column(modifier) {
        T(label, 13, C.sub, FontWeight.ExtraBold, Modifier.padding(start = 4.dp, bottom = 5.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (focused) Color.White else C.bgSoft, RoundedCornerShape(16.dp))
                .border(BorderStroke(2.dp, line), RoundedCornerShape(16.dp))
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = C.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(C.blue),
                visualTransformation = if (secret && !shown) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else keyboard, imeAction = ime),
                keyboardActions = KeyboardActions(
                    onNext = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) },
                    onDone = { focus.clearFocus(); onImeDone() },
                ),
                modifier = Modifier.weight(1f).padding(vertical = 15.dp).onFocusChanged { focused = it.isFocused },
            )
            if (secret) {
                RoundGlyphButton(if (shown) "eyeOff" else "eye", { shown = !shown }, Modifier.size(38.dp))
            }
        }
    }
}

/**
 * Sign up or log in. [onGuest] is null when a guest option shouldn't be offered (e.g. from the profile tab).
 */
@Composable
fun AuthScreen(
    onAccount: (Account) -> Unit,
    onGuest: (() -> Unit)?,
    onBack: (() -> Unit)?,
    startAsSignUp: Boolean = true,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var signUp by remember { mutableStateOf(startAsSignUp) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showSetup by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }

    fun fail(msg: String) {
        error = msg
        Haptics.reject(view)
        scope.launch { for (x in listOf(-12f, 12f, -9f, 9f, -4f, 0f)) shake.animateTo(x, tween(45)) }
    }

    fun submit() {
        focus.clearFocus()
        error = null
        val r = if (signUp) Auth.signUp(ctx, name, email, pw) else Auth.signIn(ctx, email, pw)
        when (r) {
            is Auth.Result.Ok -> {
                Haptics.confirm(view)
                onAccount(r.account)
            }
            is Auth.Result.Err -> fail(r.message)
        }
    }

    fun google() {
        error = null
        if (!GoogleAuth.configured) {
            showSetup = true
            Haptics.reject(view)
            return
        }
        val act = ctx.findActivity() ?: return fail("Couldn't open Google sign-in here.")
        busy = true
        scope.launch {
            when (val r = GoogleAuth.signIn(act)) {
                is GoogleAuth.Outcome.Ok -> {
                    Haptics.confirm(view)
                    onAccount(r.account)
                }
                is GoogleAuth.Outcome.Cancelled -> {}
                is GoogleAuth.Outcome.Err -> fail(r.message)
            }
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) RoundGlyphButton("back", onBack)
        }
        Moss(Mood.HAPPY, 110.dp, wave = true)
        Spacer(Modifier.height(6.dp))
        T(if (signUp) "Create your profile" else "Welcome back", 28, C.ink, FontWeight.Black, align = TextAlign.Center)
        T(
            if (signUp) "Save your streak, cards and league spot." else "Pick up where you left off.",
            15, C.sub, align = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))

        // Google
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(16.dp))
                .border(BorderStroke(2.dp, C.line), RoundedCornerShape(16.dp))
                .bouncy({ if (!busy) google() })
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GoogleG(22.dp)
            Spacer(Modifier.size(10.dp))
            T(if (busy) "Opening Google…" else "Continue with Google", 16, C.ink, FontWeight.ExtraBold)
        }
        AnimatedVisibility(showSetup, enter = expandVertically(), exit = shrinkVertically()) {
            Card(Modifier.padding(top = 10.dp), color = C.goldTint, border = C.gold.copy(alpha = 0.6f), edge = C.goldDk.copy(alpha = 0.6f), pad = 12.dp) {
                T("Google sign-in isn't switched on in this build", 14, C.ink, FontWeight.Black)
                Spacer(Modifier.height(3.dp))
                T(
                    "It needs a Google Cloud Web client ID, which only the app's owner can create. The README lists the 4 steps. Email sign-up works right now.",
                    12, C.sub,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(2.dp).background(C.line))
            T("or use email", 13, C.faint, FontWeight.Bold)
            Box(Modifier.weight(1f).height(2.dp).background(C.line))
        }
        Spacer(Modifier.height(16.dp))

        Column(Modifier.offset(x = shake.value.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (signUp) Field("Name", name, { name = it; error = null }, invalid = error != null && name.trim().length < 2)
            Field("Email", email, { email = it; error = null }, keyboard = KeyboardType.Email, invalid = error != null && !Auth.validEmail(email))
            Field(
                "Password", pw, { pw = it; error = null },
                secret = true, ime = ImeAction.Done, onImeDone = { submit() },
                invalid = error != null && pw.isEmpty(),
            )
        }
        AnimatedVisibility(error != null, enter = expandVertically(), exit = shrinkVertically()) {
            T(error ?: "", 14, C.redDk, FontWeight.Bold, Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp))
        }
        if (signUp) T("8+ characters, with at least one letter.", 12, C.faint, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp))

        Spacer(Modifier.height(18.dp))
        Chunky(if (signUp) "CREATE ACCOUNT" else "LOG IN", { submit() }, Modifier.fillMaxWidth(), enabled = !busy)
        Spacer(Modifier.height(10.dp))
        T(
            if (signUp) "Already have an account?  Log in" else "New here?  Create an account",
            15, C.blueDk, FontWeight.ExtraBold,
            Modifier.bouncy({ signUp = !signUp; error = null }, pressedScale = 0.97f).padding(12.dp),
        )
        if (onGuest != null) {
            T("Not now, continue as guest", 14, C.faint, FontWeight.Bold, Modifier.bouncy(onGuest, pressedScale = 0.97f).padding(10.dp))
        }
        Spacer(Modifier.height(8.dp))
        T(
            "Email accounts live on this phone only. Nothing about your screen time is uploaded.",
            12, C.faint, align = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}
