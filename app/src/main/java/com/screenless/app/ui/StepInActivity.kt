package com.screenless.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.screenless.app.data.Store
import com.screenless.app.engine.Actions
import com.screenless.app.engine.Rules
import com.screenless.app.track.Notifier

/**
 * Moss hops in front of a scroll app the moment it opens and offers a way out. Being asked once, right at the
 * door, is the best-tested trick there is for this: about a third of openings end there.
 *
 * It never blocks anything. "Carry on" always works, and then he stays away for five minutes.
 */
class StepInActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        AndroidFeel.init(this)
        AndroidFeel.apply(Store.state.value)
        val name = intent?.getStringExtra(EXTRA_NAME) ?: "this app"
        val stake = Notifier.stakeText(Store.state.value, System.currentTimeMillis())
        val paid = Store.state.value.day.turnBacks < Rules.TURN_BACKS_PER_DAY
        setContent { ScreenlessTheme { StepIn(name, stake, paid, ::leave, ::carryOn) } }
    }

    private fun leave() {
        Store.update { Actions.turnBack(it) }
        Store.flush()
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun carryOn() {
        quietUntil = System.currentTimeMillis() + QUIET_MS
        finish()
    }

    override fun onStop() {
        super.onStop()
        // Left some other way: nothing was chosen, so nothing is counted. Just don't linger behind the app.
        if (!isFinishing) finish()
    }

    companion object {
        private const val EXTRA_NAME = "name"
        private const val QUIET_MS = 5 * 60_000L

        /** Asked once per visit, and not again for a while after "carry on". */
        private const val AGAIN_MS = 60_000L

        @Volatile private var quietUntil = 0L
        @Volatile private var shownAt = 0L

        fun allowed(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

        /** Returns true if Moss is handling this visit, so the notification can stay quiet. */
        fun show(ctx: Context, appName: String): Boolean {
            val now = System.currentTimeMillis()
            // Android's usage log lags a little, so the scroll app can look open just after Moss covered it.
            if (now - shownAt < 8_000L) return true
            if (now < quietUntil || !allowed(ctx)) return false
            return try {
                ctx.startActivity(
                    Intent(ctx, StepInActivity::class.java).putExtra(EXTRA_NAME, appName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                )
                shownAt = now
                quietUntil = now + AGAIN_MS
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}

@Composable
fun StepIn(app: String, stake: String, paid: Boolean, onLeave: () -> Unit, onCarryOn: () -> Unit) {
    val hop = remember { Animatable(1f) }
    var ready by remember { mutableStateOf(false) }
    BackHandler { onLeave() }
    LaunchedEffect(Unit) {
        Feel.play("moss")
        Feel.buzz(Buzz.HEART)
        hop.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 230f))
        pause(1500)
        ready = true
    }
    Box(Modifier.fillMaxSize().background(C.night900), contentAlignment = Alignment.Center) {
        val moss: @Composable (Dp) -> Unit = { size ->
            Moss(Mood.HAPPY, size, Modifier.graphicsLayer { translationY = hop.value * this.size.height * 2f; rotationZ = hop.value * 22f }, wave = true)
        }
        val words: @Composable (Int) -> Unit = { size ->
            T("Did you mean to open $app?", size, Color.White, FontWeight.ExtraBold, align = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            // What is at stake, on a flat night panel of its own.
            Box(Modifier.fillMaxWidth().background(C.night, RoundedCornerShape(Corner.card)).padding(16.dp), contentAlignment = Alignment.Center) {
                T(stake, 16, C.nightText, align = TextAlign.Center)
            }
        }
        val buttons: @Composable () -> Unit = {
            Solid(if (paid) "Never mind  +${Rules.TURN_BACK_DAMAGE.toInt()} damage" else "Never mind", {
                Feel.win()
                onLeave()
            }, Modifier.fillMaxWidth(), tone = Tone.LIGHT, size = 18, padV = 18.dp)
            // Room is kept for it, so nothing jumps when it turns up.
            Box(Modifier.padding(top = 8.dp).height(48.dp), contentAlignment = Alignment.Center) {
                if (ready) Quiet("Carry on", onCarryOn, color = C.nightText)
            }
        }
        val bars = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
        if (LocalConfiguration.current.screenHeightDp < 500) {
            // The phone is sideways, as it often is for a video: Moss on the left, the question on the right.
            Row(bars.padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                Box(Modifier.weight(0.7f), contentAlignment = Alignment.Center) { moss(150.dp) }
                Column(Modifier.weight(1.3f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    words(22)
                    Spacer(Modifier.height(16.dp))
                    buttons()
                }
            }
        } else {
            Column(Modifier.widthIn(max = 480.dp).then(bars).padding(horizontal = 16.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    moss(190.dp)
                    Spacer(Modifier.height(16.dp))
                    words(28)
                }
                buttons()
            }
        }
    }
}
