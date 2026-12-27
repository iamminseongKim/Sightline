package com.sightline.app.ui

import com.sightline.app.data.PoseCatalog
import com.sightline.app.domain.CoachMode
import com.sightline.app.domain.CompositionRule
import com.sightline.app.domain.PoseCategory
import com.sightline.app.lab.BorderStyle
import com.sightline.app.lab.CaptionFont
import com.sightline.app.lab.FilmLookPreset
import com.sightline.app.lab.HslBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayTextTest {
    @Test fun localizesCatalogsWithoutChangingEnglish() {
        val labels = buildList {
            addAll(PoseCatalog.ALL.map { it.name })
            addAll(PoseCategory.entries.map { it.label })
            addAll(CoachMode.entries.map { it.label })
            addAll(CompositionRule.entries.flatMap { listOf(it.shortLabel, it.displayName) })
            addAll(FilmLookPreset.entries.map { it.label })
            addAll(BorderStyle.entries.map { it.label })
            addAll(CaptionFont.entries.map { it.label })
            addAll(HslBand.entries.map { it.label })
        }
        for (label in labels) {
            assertTrue(label, localizedText(label, "ko").any { it in '가'..'힣' })
            assertEquals(label, localizedText(label, "en"))
        }
    }

    @Test fun keepsAnglesPercentagesAndEdgeDirections() {
        assertEquals("수평선 기울기 3.6°", localizedText("Horizon tilted 3.6°", "ko"))
        assertEquals("하이라이트 손실 (11%)", localizedText("Clipped highlights (11%)", "ko"))
        assertEquals("오른쪽 가장자리가 복잡해요", localizedText("Right-edge distraction", "ko"))
        assertEquals("삼분할 구도가 돋보여요", localizedText("Strong Rule of Thirds", "ko"))
    }

    @Test fun preservesSignedValuesAndFilmNumbers() {
        assertEquals(
            "데이라이트 400 · EV +0.3 · 하이라이트 -15 · 그림자 +20",
            localizedText("Daylight 400 · EV +0.3 · Highlights -15 · Shadows +20", "ko")
        )
        assertEquals("ISO 100 · 35mm · 자동", localizedText("ISO 100 · 35mm · AUTO", "ko"))
    }

    @Test fun translatesSceneHintsAndPoseCues() {
        assertEquals("3명 이상 감지 · 가까이 모이기", localizedText("3+ people detected · tight group", "ko"))
        assertEquals("왼쪽이 복잡해요 · 오른쪽으로", localizedText("Left clutter · pan right", "ko"))
        assertEquals("오른쪽 종아리를 조정하세요", coachHeadline("Adjust right shin", "ko"))
        assertEquals("그대로 유지하세요", coachHeadline("Hold steady…", "ko"))
    }
}
