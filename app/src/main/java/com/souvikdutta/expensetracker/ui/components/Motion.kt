package com.souvikdutta.expensetracker.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.souvikdutta.expensetracker.domain.money.Money

/** Motion tokens. Durations stay within the 200 to 350 ms range from the design rules. */
object Motion {
    const val ENTER_MS = 280
    const val COUNTER_MS = 650
    const val STAGGER_MS = 40
    const val MAX_STAGGERED_ITEMS = 6
    const val PRESSED_SCALE = 0.96f
}

/** True when the user turned system animations off (animator duration scale 0). */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Clickable with a springy press-down scale. Falls back to a plain clickable when animations are off. */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val reduce = rememberReduceMotion()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduce) Motion.PRESSED_SCALE else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    Modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(
            interactionSource = source, indication = LocalIndication.current, enabled = enabled, role = role,
            onLongClickLabel = onLongClickLabel, onLongClick = onLongClick, onClick = onClick,
        )
}

/** Fades and lifts an item in the first time it is composed. The first few items are staggered. */
fun Modifier.revealOnEnter(index: Int = 0): Modifier = composed {
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduce) {
            val delay = minOf(index, Motion.MAX_STAGGERED_ITEMS) * Motion.STAGGER_MS
            progress.animateTo(1f, tween(Motion.ENTER_MS, delayMillis = delay, easing = FastOutSlowInEasing))
        }
    }
    Modifier.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24.dp.toPx()
    }
}

/** Text that counts up (or down) to [amount] whenever it changes. Uses integer maths only. */
@Composable
fun AnimatedAmountText(
    amount: Money,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
) {
    val reduce = rememberReduceMotion()
    var shown by remember { mutableLongStateOf(if (reduce) amount.paise else 0L) }
    LaunchedEffect(amount.paise, reduce) {
        if (reduce) {
            shown = amount.paise
            return@LaunchedEffect
        }
        val start = shown
        val delta = amount.paise - start
        animate(0f, 1f, animationSpec = tween(Motion.COUNTER_MS, easing = FastOutSlowInEasing)) { fraction, _ ->
            val p = (fraction * 1000).toInt().toLong()
            shown = start + delta / 1000 * p + delta % 1000 * p / 1000
        }
        shown = amount.paise
    }
    Text(
        text = Money(shown).format(),
        modifier = modifier.clearAndSetSemantics { contentDescription = amount.format() },
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
    )
}
