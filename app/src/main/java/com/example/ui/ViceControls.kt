package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta
import kotlin.math.hypot

/**
 * Multi-touch responsive virtual steering thumbstick.
 * Supports smooth continuous drag and instant spring-back to center.
 */
@Composable
fun VirtualThumbstick(
    size: Dp = 136.dp,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .testTag("virtual_thumbstick")
            .semantics { contentDescription = "Steering and movement joystick" }
            .pointerInput(Unit) {
                val maxRadius = (this.size.width * 0.36f)
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    active = true
                    val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
                    fun updatePos(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0.01f) {
                            Offset(delta.x / dist * maxRadius, delta.y / dist * maxRadius)
                        } else delta
                        knobOffset = clamped
                        onMove((clamped.x / maxRadius).coerceIn(-1f, 1f), (clamped.y / maxRadius).coerceIn(-1f, 1f))
                    }
                    updatePos(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        updatePos(change.position)
                        change.consume()
                    } while (true)
                    active = false
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val r = this.size.minDimension * 0.48f
            val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            // Outer glass ring
            drawCircle(
                color = Color(0x55120A28),
                radius = r,
                center = center
            )
            drawCircle(
                color = if (active) ViceCyan.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
                radius = r,
                center = center,
                style = Stroke(width = if (active) 3.dp.toPx() else 2.dp.toPx())
            )
            // Direction pips
            val pipR = r * 0.72f
            val pipColor = Color.White.copy(alpha = 0.35f)
            drawCircle(pipColor, 3.dp.toPx(), Offset(center.x, center.y - pipR))
            drawCircle(pipColor, 3.dp.toPx(), Offset(center.x, center.y + pipR))
            drawCircle(pipColor, 3.dp.toPx(), Offset(center.x - pipR, center.y))
            drawCircle(pipColor, 3.dp.toPx(), Offset(center.x + pipR, center.y))
            // Inner thumbstick knob
            val knobPos = center + knobOffset
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (active) ViceCyan else Color(0xCCFFFFFF),
                        if (active) ViceMagenta else Color(0x8836295E)
                    ),
                    center = knobPos,
                    radius = r * 0.38f
                ),
                radius = r * 0.34f,
                center = knobPos
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = r * 0.34f,
                center = knobPos,
                style = Stroke(2.dp.toPx())
            )
        }
    }
}

/**
 * Multi-touch holdable tactical action button.
 * Fires pressed=true immediately on finger down and false on release so players
 * can steer, accelerate, drift, and nitro simultaneously!
 */
@Composable
fun HoldActionButton(
    label: String,
    accent: Color,
    tag: String,
    size: Dp = 64.dp,
    fillFrac: Float? = null,
    isCircle: Boolean = true,
    onPressChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }
    val shape = if (isCircle) CircleShape else RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .testTag(tag)
            .semantics { contentDescription = label }
            .background(
                if (pressed) accent.copy(alpha = 0.42f) else Color(0x99120A28)
            )
            .border(
                width = if (pressed) 2.5.dp else 1.5.dp,
                color = if (pressed) accent else accent.copy(alpha = 0.7f),
                shape = shape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                    } while (true)
                    pressed = false
                    onPressChange(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (fillFrac != null) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * fillFrac.coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = 3.5.dp.toPx())
                )
            }
        }
        Text(
            text = label,
            fontFamily = ChakraPetchFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (size >= 70.dp) 14.sp else 11.sp,
            color = if (pressed) Color.White else accent,
            letterSpacing = 1.sp
        )
    }
}
