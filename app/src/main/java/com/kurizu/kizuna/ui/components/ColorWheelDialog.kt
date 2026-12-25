package com.kurizu.kizuna.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kurizu.kizuna.ui.theme.Ink
import com.kurizu.kizuna.ui.theme.Lilac
import com.kurizu.kizuna.ui.theme.LocalKizunaPalette
import com.kurizu.kizuna.ui.theme.Mist
import com.kurizu.kizuna.ui.theme.Paper
import com.kurizu.kizuna.ui.theme.SilkscreenFamily
import com.kurizu.kizuna.ui.theme.parseHexColor
import com.kurizu.kizuna.ui.theme.toHexRgb
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val WheelSweepColors = listOf(
    Color(0xFFFF0000),
    Color(0xFFFFFF00),
    Color(0xFF00FF00),
    Color(0xFF00FFFF),
    Color(0xFF0000FF),
    Color(0xFFFF00FF),
    Color(0xFFFF0000)
)

private val CuratedSwatches = listOf(
    "#FF8ECB", "#FF5E7E", "#FF7A6B", "#FFB482", "#FFD84D",
    "#C8FF64", "#6EE7B7", "#34D399", "#7EE8FF", "#60A5FA",
    "#818CF8", "#B57AE8", "#D946EF", "#F43F5E", "#A78BFA"
)

@Composable
fun ColorWheelDialog(
    title: String,
    initialColor: Color,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKizunaPalette.current
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.15f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.35f)) }

    val currentColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
    val currentHex = currentColor.toHexRgb()
    var hexInput by remember(currentHex) { mutableStateOf(currentHex) }

    fun applyTouch(pos: Offset, width: Float, height: Float) {
        val cx = width * 0.5f
        val cy = height * 0.5f
        val radius = (minOf(width, height) * 0.5f).coerceAtLeast(1f)
        val dx = pos.x - cx
        val dy = pos.y - cy
        val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        val angleDeg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
        hue = angleDeg
        sat = (dist / radius).coerceIn(0f, 1f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            WindowCard(
                title = title,
                badge = currentHex,
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Interactive HSV Color Wheel
                    Canvas(
                        modifier = Modifier
                            .size(216.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    applyTouch(offset, size.width.toFloat(), size.height.toFloat())
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    applyTouch(change.position, size.width.toFloat(), size.height.toFloat())
                                }
                            }
                    ) {
                        val radius = size.minDimension * 0.5f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)

                        // Hue sweep ring
                        drawCircle(
                            brush = Brush.sweepGradient(colors = WheelSweepColors, center = center),
                            radius = radius,
                            center = center
                        )
                        // Radial saturation fade (white center -> full hue rim)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, Color.Transparent),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                        // Brightness veil
                        if (value < 0.99f) {
                            drawCircle(
                                color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 0.92f)),
                                radius = radius,
                                center = center
                            )
                        }
                        // Crisp pixel border
                        drawCircle(
                            color = palette.border,
                            radius = radius - 1.5f,
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )

                        // Active color thumb
                        val rad = (hue * PI / 180.0)
                        val thumbOffset = Offset(
                            x = center.x + (cos(rad) * sat * radius).toFloat(),
                            y = center.y + (sin(rad) * sat * radius).toFloat()
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 12.dp.toPx(),
                            center = thumbOffset
                        )
                        drawCircle(
                            color = Ink,
                            radius = 12.dp.toPx(),
                            center = thumbOffset,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = currentColor,
                            radius = 8.dp.toPx(),
                            center = thumbOffset
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Brightness slider
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "brightness",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardTextSoft,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${(value * 100).toInt()}%",
                            fontFamily = SilkscreenFamily,
                            fontSize = 8.sp,
                            color = palette.cardText
                        )
                    }
                    Slider(
                        value = value,
                        onValueChange = { value = it },
                        valueRange = 0.2f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = currentColor,
                            activeTrackColor = currentColor,
                            inactiveTrackColor = Lilac.copy(alpha = 0.35f)
                        )
                    )

                    Spacer(Modifier.height(4.dp))

                    // Live swatch preview + editable hex input
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(currentColor)
                                .border(2.5.dp, palette.border, RoundedCornerShape(10.dp))
                        )
                        PixelTextField(
                            value = hexInput,
                            onValueChange = { typed ->
                                hexInput = typed.uppercase().take(7)
                                parseHexColor(hexInput)?.let { parsed ->
                                    val arr = FloatArray(3)
                                    AndroidColor.colorToHSV(parsed.toArgb(), arr)
                                    hue = arr[0]
                                    sat = arr[1]
                                    value = arr[2].coerceAtLeast(0.2f)
                                }
                            },
                            placeholder = "#FF8ECB",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Curated quick swatches
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        CuratedSwatches.forEach { hex ->
                            val swatch = parseHexColor(hex) ?: Paper
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        if (currentHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.5.dp,
                                        palette.border,
                                        CircleShape
                                    )
                                    .clickable {
                                        val arr = FloatArray(3)
                                        AndroidColor.colorToHSV(swatch.toArgb(), arr)
                                        hue = arr[0]
                                        sat = arr[1]
                                        value = arr[2].coerceAtLeast(0.2f)
                                    }
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PixelButton(
                            text = "cancel",
                            accent = Mist,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss
                        )
                        PixelButton(
                            text = "apply",
                            accent = currentColor,
                            modifier = Modifier.weight(1f)
                        ) {
                            onSelect(currentHex)
                        }
                    }
                }
            }
        }
    }
}
