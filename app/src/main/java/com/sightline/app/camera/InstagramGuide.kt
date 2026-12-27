package com.sightline.app.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightline.app.R
import com.sightline.app.ui.theme.SightlineColors

internal enum class InstagramGuide(val aspect: CaptureAspect, val title: Int, val hint: Int) {
    PORTRAIT(CaptureAspect.RATIO_4_5, R.string.ig_portrait, R.string.ig_portrait_hint),
    FULL_BODY(CaptureAspect.RATIO_3_4, R.string.ig_full, R.string.ig_full_hint),
    CAFE(CaptureAspect.RATIO_1_1, R.string.ig_cafe, R.string.ig_cafe_hint),
    STORY(CaptureAspect.RATIO_9_16, R.string.ig_story, R.string.ig_story_hint),
    REEL(CaptureAspect.RATIO_9_16, R.string.ig_reel, R.string.ig_reel_hint)
}

@Composable
internal fun InstagramGuidePicker(
    selected: InstagramGuide,
    showHintText: Boolean = false,
    onSelect: (InstagramGuide) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            InstagramGuide.entries.forEach { guide ->
                QuickInstrumentPill(
                    text = stringResource(guide.title),
                    active = guide == selected,
                    onClick = { onSelect(guide) }
                )
            }
        }
        if (showHintText) {
            Text(
                text = selected.aspect.label + "  ·  " + stringResource(selected.hint),
                color = SightlineColors.Ivory,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
    }
}

@Composable
internal fun InstagramOverlay(
    guide: InstagramGuide,
    isAligned: Boolean = false,
    isFrontCamera: Boolean = false
) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val amber = SightlineColors.FilmAmber
        val line = if (isAligned && guide == InstagramGuide.FULL_BODY) {
            SightlineColors.LockGreen.copy(alpha = 0.92f)
        } else {
            Color.White.copy(alpha = 0.67f)
        }
        val shade = Color.Black.copy(alpha = 0.33f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
        fun rule(x: Float, y: Float, endX: Float, endY: Float) {
            val a = Offset(x * w, y * h)
            val b = Offset(endX * w, endY * h)
            drawLine(shade, a, b, 2.dp.toPx(), pathEffect = dash)
            drawLine(line, a, b, 1.dp.toPx(), pathEffect = dash)
        }
        fun mark(x: Float, y: Float, radius: Float, color: Color = amber) {
            val center = Offset(w * x, h * y)
            drawCircle(shade, radius, center, style = Stroke(3.dp.toPx()))
            drawCircle(color, radius, center, style = Stroke(1.5.dp.toPx()))
        }
        when (guide) {
            InstagramGuide.PORTRAIT -> {
                rule(0f, 1f / 3, 1f, 1f / 3)
                for (x in listOf(1f / 3, 2f / 3)) mark(x, 1f / 3, 8.dp.toPx())
                if (isFrontCamera) {
                    // Selfie mode also accepts centered eye-level framing.
                    mark(0.5f, 1f / 3, 8.dp.toPx(), Color.White.copy(alpha = 0.85f))
                }
            }
            InstagramGuide.FULL_BODY -> {
                rule(.15f, .08f, .85f, .08f)
                rule(.15f, .94f, .85f, .94f)
                rule(.5f, .08f, .5f, .94f)
            }
            InstagramGuide.CAFE -> {
                rule(.08f, .92f, .92f, .08f)
                mark(1f / 3, 2f / 3, w * .14f)
                mark(2f / 3, 1f / 3, w * .085f)
            }
            InstagramGuide.STORY, InstagramGuide.REEL -> {
                // Approximate UI clearance. Actual caption and icon positions vary by device.
                val reel = guide == InstagramGuide.REEL
                val top = .14f
                val bottom = if (reel) .72f else .82f
                val right = if (reel) .83f else 1f
                drawRect(shade, size = Size(w, h * top))
                drawRect(shade, Offset(0f, h * bottom), Size(w, h * (1 - bottom)))
                rule(0f, top, right, top)
                rule(0f, bottom, right, bottom)
                if (reel) {
                    drawRect(shade, Offset(w * right, h * top), Size(w * (1 - right), h * (bottom - top)))
                    rule(right, top, right, bottom)
                }
                mark(if (reel) .42f else .5f, if (reel) .38f else .54f, 9.dp.toPx())
            }
        }
    }
}
