package com.bipul.ledger.ui.components

import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Fixionary's first Word-of-the-day palette: app indigo, blue, cyan. White text reads well in both themes.
private val GradA = Color(0xFF3730A3)
private val GradB = Color(0xFF2563EB)
private val GradC = Color(0xFF0E7490)

/** False when the phone's animation scale is 0 or battery saver is on: the card then stays still. */
@Composable
fun rememberMotionAllowed(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f &&
            context.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true
    }
}

/**
 * The home hero card, built like Fixionary's Word of the day: a slowly shifting gradient with soft
 * drifting glows and a faint glyph (here the currency symbol) behind the text. Both loops only change
 * values read while drawing, so nothing recomposes per frame; they're skipped when motion is off.
 */
@Composable
fun NetWorthCard(
    netWorth: String,
    symbol: String,
    monthIn: String,
    monthOut: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberMotionAllowed()
    val phase: State<Float> = if (motion) {
        rememberInfiniteTransition(label = "nw-phase").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "phase",
        )
    } else rememberUpdatedState(0.4f)
    val drift: State<Float> = if (motion) {
        rememberInfiniteTransition(label = "nw-drift").animateFloat(
            initialValue = 0f, targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
            label = "drift",
        )
    } else rememberUpdatedState(0.6f)

    val enter = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion) enter.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motion) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = GradB,
        contentColor = Color.White,
        modifier = modifier.fillMaxWidth().graphicsLayer {
            alpha = enter.value
            translationY = (1f - enter.value) * 24.dp.toPx()
            scaleX = pressScale
            scaleY = pressScale
        },
    ) {
        Box(
            Modifier.drawBehind {
                val w = size.width
                val h = size.height
                val p = phase.value
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(GradA, GradB, GradC),
                        start = Offset(w * (p - 0.4f), 0f),
                        end = Offset(w * (p + 0.8f), h * 1.4f),
                        tileMode = TileMode.Mirror,
                    ),
                )
                val d = drift.value
                fun glow(cx: Float, cy: Float, radius: Float, alpha: Float) {
                    val center = Offset(cx, cy)
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), center, radius),
                        radius = radius, center = center,
                    )
                }
                glow(w * 0.85f + 24.dp.toPx() * cos(d), h * 0.15f + 18.dp.toPx() * sin(d), 130.dp.toPx(), 0.28f)
                glow(w * 0.10f + 20.dp.toPx() * cos(d + 2.1f), h * 0.95f + 16.dp.toPx() * sin(d + 2.1f), 110.dp.toPx(), 0.22f)
                glow(w * 0.55f + 16.dp.toPx() * cos(d + 4.2f), h * 0.55f + 12.dp.toPx() * sin(d + 4.2f), 70.dp.toPx(), 0.14f)
            }.clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                role = Role.Button,
                onClickLabel = "Open accounts",
                onClick = onClick,
            ),
        ) {
            if (symbol.isNotBlank()) Text(
                symbol,
                fontSize = 160.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.10f),
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = 30.dp),
            )
            Column(Modifier.padding(20.dp)) {
                Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f), contentColor = Color.White) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Net worth", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    netWorth,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text("This month", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stat(Icons.Outlined.ArrowDownward, "In", monthIn, Modifier.weight(1f))
                    Stat(Icons.Outlined.ArrowUpward, "Out", monthOut, Modifier.weight(1f))
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.2f), contentColor = Color.White) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.padding(8.dp).size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, label: String, value: String, modifier: Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = 0.16f), contentColor = Color.White, modifier = modifier) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            }
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
