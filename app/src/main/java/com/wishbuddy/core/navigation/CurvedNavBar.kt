package com.wishbuddy.core.navigation

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wishbuddy.core.designsystem.BrandPurple
import com.wishbuddy.core.designsystem.Coral

private val BarHeight = 68.dp
private val Bubble = 54.dp
private val Lift = 26.dp
private val Margin = 8.dp

/** Room a page leaves at its bottom for the floating bar, on top of the system inset. */
val LocalBarPadding = compositionLocalOf { 0.dp }
val BarSpace = BarHeight + Lift + Margin

/** Curved bar whose notch and bubble slide to the selected destination. */
@Composable
fun CurvedNavBar(current: Destination, onSelect: (Destination) -> Unit) {
    val barColor = MaterialTheme.colorScheme.surface
    val position by animateFloatAsState(
        current.ordinal.toFloat(),
        spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
        label = "navPosition",
    )
    BoxWithConstraints(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = Margin)
            .height(BarHeight + Lift),
    ) {
        val slot = maxWidth / Destination.entries.size
        val center = slot * (position + 0.5f)

        Canvas(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.BottomCenter)) {
            val cx = center.toPx()
            val half = 50.dp.toPx()
            val depth = 40.dp.toPx()
            val bar = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(22.dp.toPx())))
            }
            val notch = Path().apply {
                moveTo(cx - half, -1f)
                cubicTo(cx - half * 0.5f, 0f, cx - half * 0.68f, depth, cx, depth)
                cubicTo(cx + half * 0.68f, depth, cx + half * 0.5f, 0f, cx + half, -1f)
                close()
            }
            drawPath(Path.combine(PathOperation.Difference, bar, notch), barColor)
        }

        Row(Modifier.fillMaxWidth().height(BarHeight).align(Alignment.BottomCenter).selectableGroup()) {
            Destination.entries.forEach { destination ->
                val selected = destination == current
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        // No ripple: it paints a square that fights the curved bar; the sliding bubble is the feedback.
                        .selectable(selected, interactionSource = null, indication = null, role = Role.Tab) {
                            onSelect(destination)
                        }
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!selected) {
                        Icon(painterResource(destination.icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        stringResource(destination.label),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Box(
            Modifier.offset(x = center - Bubble / 2).size(Bubble)
                .shadow(8.dp, CircleShape)
                .background(if (current == Destination.CREATE) Coral else BrandPurple, CircleShape)
                .border(3.dp, barColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(current.icon), null, Modifier.size(26.dp), tint = Color.White)
        }
    }
}
