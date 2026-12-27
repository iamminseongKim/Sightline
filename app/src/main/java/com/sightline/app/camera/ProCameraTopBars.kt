package com.sightline.app.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sightline.app.R
import com.sightline.app.domain.CoachStatus
import com.sightline.app.domain.CoachingInstruction
import com.sightline.app.domain.CompositionRule
import com.sightline.app.ui.coachHeadline
import com.sightline.app.ui.components.TactileIconButton
import com.sightline.app.ui.displayText
import com.sightline.app.ui.icons.SightlineIcons
import com.sightline.app.ui.theme.SightlineColors
import com.sightline.app.ui.theme.SightlineTypography

@Composable
internal fun ProCameraTopInstrumentBar(
    coaching: CoachingInstruction,
    flashOn: Boolean,
    showDarkroomShortcut: Boolean = true,
    onOpenDarkroom: () -> Unit,
    onOpenOverlayHub: () -> Unit,
    onToggleFlash: () -> Unit,
    onFlipCamera: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (showDarkroomShortcut) {
                TactileIconButton(
                    icon = SightlineIcons.FilmStrip,
                    contentDescription = stringResource(R.string.open_darkroom),
                    containerColor = SightlineColors.SurfaceLow,
                    onClick = onOpenDarkroom
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(SightlineColors.SurfaceLow)
                    .border(
                        1.dp,
                        if (coaching.status == CoachStatus.LOCKED) SightlineColors.LockGreen.copy(alpha = 0.55f)
                        else SightlineColors.Hairline,
                        RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            when (coaching.status) {
                                CoachStatus.LOCKED -> SightlineColors.LockGreen
                                CoachStatus.ADJUST -> SightlineColors.FilmAmber
                                CoachStatus.SEARCHING -> SightlineColors.WarmStone
                            }
                        )
                )
                Text(
                    text = coachHeadline(coaching.headline, LocalConfiguration.current.locales[0].language),
                    color = if (coaching.status == CoachStatus.LOCKED) SightlineColors.LockGreen else SightlineColors.Ivory,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (coaching.status == CoachStatus.LOCKED && coaching.shotScore != null) {
                    Text(
                        text = "${coaching.shotScore}",
                        style = SightlineTypography.monoMeta(
                            size = 11.sp,
                            color = SightlineColors.Obsidian,
                            weight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(SightlineColors.LockGreen)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileIconButton(
                icon = SightlineIcons.Viewfinder,
                contentDescription = stringResource(R.string.stock_overlay),
                containerColor = SightlineColors.SurfaceLow,
                onClick = onOpenOverlayHub
            )
            TactileIconButton(
                icon = if (flashOn) SightlineIcons.FlashOn else SightlineIcons.FlashOff,
                contentDescription = stringResource(R.string.flash),
                active = flashOn,
                containerColor = SightlineColors.SurfaceLow,
                onClick = onToggleFlash
            )
            TactileIconButton(
                icon = SightlineIcons.FlipCamera,
                contentDescription = stringResource(R.string.flip),
                containerColor = SightlineColors.SurfaceLow,
                onClick = onFlipCamera
            )
        }
    }
}

@Composable
internal fun ProCameraSimpleControlsBar(
    timerSeconds: Int,
    onCycleTimer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickInstrumentPill(
            text = if (timerSeconds == 0) stringResource(R.string.timer) else "${timerSeconds}s",
            active = timerSeconds > 0,
            onClick = onCycleTimer
        )
    }
}

@Composable
internal fun ProCameraQuickControlsBar(
    telemetry: LiveCameraTelemetry,
    effectiveFocal35: Int,
    isDigitalCrop: Boolean,
    isManualExposure: Boolean,
    capabilities: ProCameraCapabilities,
    captureAspect: CaptureAspect,
    showGuideLines: Boolean,
    activeRule: CompositionRule,
    autoZoomEnabled: Boolean,
    timerSeconds: Int,
    onToggleRawDng: () -> Unit,
    instagramActive: Boolean,
    onToggleInstagram: () -> Unit,
    onCycleAspect: () -> Unit,
    onCycleGrid: () -> Unit,
    onToggleAutoZoom: () -> Unit,
    onCycleTimer: () -> Unit,
    onCloseAdvanced: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            val baseTelemetry = telemetry.formatExposureLine(effectiveFocal35).ifEmpty { "${effectiveFocal35}mm · AUTO" }
            val telemetryText = displayText(baseTelemetry) + if (isDigitalCrop) " " + displayText("DIG") else ""
            Text(
                text = telemetryText,
                style = SightlineTypography.monoMeta(10.sp, SightlineColors.WarmStone, FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            when {
                isManualExposure -> MetaBadge("M")
                capabilities.supportsUltraHdr -> MetaBadge("UHDR")
                capabilities.supportsHdrExtension -> MetaBadge("HDR")
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickInstrumentPill(
                text = stringResource(if (instagramActive) R.string.ig_exit else R.string.ig_mode),
                active = instagramActive,
                onClick = onToggleInstagram
            )
            if (!instagramActive && capabilities.supportsRawDng) {
                QuickInstrumentPill(
                    text = "RAW",
                    active = capabilities.isRawDngEnabled,
                    onClick = onToggleRawDng
                )
            }
            if (!instagramActive) {
                QuickInstrumentPill(
                    text = captureAspect.label,
                    active = captureAspect != CaptureAspect.RATIO_3_4,
                    onClick = onCycleAspect
                )
                QuickInstrumentPill(
                    text = if (showGuideLines) displayText(activeRule.shortLabel) else stringResource(R.string.grid_off),
                    active = showGuideLines,
                    onClick = onCycleGrid
                )
            }
            if (AutoZoomPolicy.canAutoZoom(
                    stops = capabilities.zoomStops,
                    captureMp = capabilities.mainCaptureMegapixels,
                    maxZoomRatio = capabilities.mainMaxZoom
                )
            ) {
                QuickInstrumentPill(
                    text = stringResource(R.string.auto_z),
                    active = autoZoomEnabled,
                    onClick = onToggleAutoZoom
                )
            }
            QuickInstrumentPill(
                text = if (timerSeconds == 0) stringResource(R.string.timer) else "${timerSeconds}s",
                active = timerSeconds > 0,
                onClick = onCycleTimer
            )
            QuickInstrumentPill(
                text = stringResource(R.string.simple_controls),
                active = false,
                onClick = onCloseAdvanced
            )
        }
    }
}
