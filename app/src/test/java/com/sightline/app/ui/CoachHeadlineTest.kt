package com.sightline.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CoachHeadlineTest {
    @Test fun translatesBothAxesInOrder() {
        assertEquals("왼쪽으로 · 아래로 기울이세요", coachHeadline("Pan left · tilt down", "ko"))
        assertEquals("오른쪽으로 · 위로 기울이세요", coachHeadline("Pan right · tilt up", "ko"))
    }

    @Test fun preservesMeasurements() {
        assertEquals("중앙 정렬 (93%)", coachHeadline("Centered (93%)", "ko"))
        assertEquals("확대 ~1.5×", coachHeadline("Zoom ~1.5×", "ko"))
        assertEquals("지금 찍으세요 · 8.5 MP 크롭", coachHeadline("Take the shot · 8.5 MP crop", "ko"))
    }

    @Test fun preservesUnknownCuesAndOtherLanguages() {
        assertEquals("New cue", coachHeadline("New cue", "ko"))
        assertEquals("Take the shot", coachHeadline("Take the shot", "en"))
    }
}
