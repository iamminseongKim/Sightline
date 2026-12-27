package com.sightline.app.ai

import com.sightline.app.domain.CoachStatus
import com.sightline.app.domain.NormPoint
import com.sightline.app.domain.PoseJoint
import com.sightline.app.ui.coachHeadline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FullBodyFramingCoachTest {

    private fun alignedPose(
        dx: Float = 0f,
        dy: Float = 0f,
        scale: Float = 1f,
        ankleConf: Float = 0.9f
    ): Pair<Map<PoseJoint, NormPoint>, Map<PoseJoint, Float>> {
        val cy = 0.50f
        fun p(x: Float, y: Float) = NormPoint(
            x = 0.5f + (x - 0.5f) * scale + dx,
            y = cy + (y - cy) * scale + dy
        )
        val joints = mapOf(
            PoseJoint.NOSE to p(0.50f, 0.22f),
            PoseJoint.LEFT_SHOULDER to p(0.42f, 0.30f),
            PoseJoint.RIGHT_SHOULDER to p(0.58f, 0.30f),
            PoseJoint.LEFT_HIP to p(0.44f, 0.52f),
            PoseJoint.RIGHT_HIP to p(0.56f, 0.52f),
            PoseJoint.LEFT_ANKLE to p(0.45f, 0.88f),
            PoseJoint.RIGHT_ANKLE to p(0.55f, 0.88f)
        )
        val confs = mapOf(
            PoseJoint.NOSE to 0.95f,
            PoseJoint.LEFT_SHOULDER to 0.95f,
            PoseJoint.RIGHT_SHOULDER to 0.95f,
            PoseJoint.LEFT_HIP to 0.90f,
            PoseJoint.RIGHT_HIP to 0.90f,
            PoseJoint.LEFT_ANKLE to ankleConf,
            PoseJoint.RIGHT_ANKLE to ankleConf
        )
        return joints to confs
    }

    @Test
    fun noPersonReturnsNullRaw() {
        assertNull(FullBodyFramingCoach.evaluateRaw(emptyMap(), emptyMap(), 0f))
    }

    @Test
    fun alignedPoseLocksWithTakeShot() {
        val (joints, confs) = alignedPose()
        val raw = FullBodyFramingCoach.evaluateRaw(joints, confs, 0.5f)
        assertEquals(CoachStatus.LOCKED to FullBodyFramingCoach.CUE_TAKE_SHOT, raw)
        assertEquals("지금 찍으세요", coachHeadline(raw!!.second, "ko"))
    }

    @Test
    fun missingAnklesPromptsStepOnePaceBack() {
        val (joints, confs) = alignedPose(ankleConf = 0.2f)
        val raw = FullBodyFramingCoach.evaluateRaw(joints, confs, 0f)
        assertEquals(CoachStatus.ADJUST to FullBodyFramingCoach.CUE_STEP_ONE_PACE_BACK, raw)
        assertEquals("한 걸음 뒤로 가세요", coachHeadline(raw!!.second, "ko"))
    }

    @Test
    fun feetBelowBottomEdgePromptsStepOnePaceBack() {
        val (joints, confs) = alignedPose(dy = 0.12f)
        val raw = FullBodyFramingCoach.evaluateRaw(joints, confs, 0f)
        assertEquals(CoachStatus.ADJUST to FullBodyFramingCoach.CUE_STEP_ONE_PACE_BACK, raw)
    }

    @Test
    fun feetBelowLineWithPlentyOfHeadroomPromptsTiltDown() {
        // ankleY ≈ 0.953 (between 0.94 and 0.97), headTopY ≈ 0.34 (> 0.15)
        val (joints, confs) = alignedPose(dy = 0.13f, scale = 0.85f)
        val raw = FullBodyFramingCoach.evaluateRaw(joints, confs, 0f)
        assertEquals(CoachStatus.ADJUST to FullBodyFramingCoach.CUE_TILT_DOWN, raw)
    }

    @Test
    fun headAboveLineWithRoomBelowPromptsTiltUp() {
        // headTopY ≈ 0.063 (between 0.035 and 0.08), ankleY ≈ 0.673 (< 0.87)
        val (joints, confs) = alignedPose(dy = -0.15f, scale = 0.85f)
        val raw = FullBodyFramingCoach.evaluateRaw(joints, confs, 0f)
        assertEquals(CoachStatus.ADJUST to FullBodyFramingCoach.CUE_TILT_UP, raw)
    }

    @Test
    fun tooFarAwayPromptsMoveCloser() {
        val (joints, confs) = alignedPose(scale = 0.55f)
        val raw = FullBodyFramingCoach.evaluateRaw(joints, confs, 0f)
        assertEquals(CoachStatus.ADJUST to FullBodyFramingCoach.CUE_MOVE_CLOSER, raw)
    }

    @Test
    fun offCenterPromptsPanLeftOrRight() {
        val (leftJ, leftC) = alignedPose(dx = -0.20f)
        assertEquals(
            CoachStatus.ADJUST to FullBodyFramingCoach.CUE_PAN_LEFT,
            FullBodyFramingCoach.evaluateRaw(leftJ, leftC, 0f)
        )
        val (rightJ, rightC) = alignedPose(dx = 0.20f)
        assertEquals(
            CoachStatus.ADJUST to FullBodyFramingCoach.CUE_PAN_RIGHT,
            FullBodyFramingCoach.evaluateRaw(rightJ, rightC, 0f)
        )
    }

    @Test
    fun tiltedPhonePromptsLevel() {
        val (joints, confs) = alignedPose()
        assertEquals(
            CoachStatus.ADJUST to FullBodyFramingCoach.CUE_LEVEL_PHONE,
            FullBodyFramingCoach.evaluateRaw(joints, confs, 4.0f)
        )
    }

    @Test
    fun centerCropProjectsWiderSourceCorrectly() {
        // 4:3 (1.333) source cropped to 3:4 (0.75) keeps central 56.25% width
        val mappedCenter = FullBodyFramingCoach.mapCenterCrop(NormPoint(0.5f, 0.5f), 4f / 3f, 3f / 4f)
        assertEquals(0.5f, mappedCenter.x, 0.001f)
        assertEquals(0.5f, mappedCenter.y, 0.001f)

        val mappedLeftEdge = FullBodyFramingCoach.mapCenterCrop(NormPoint(0.25f, 0.5f), 4f / 3f, 3f / 4f)
        assertEquals(0.0555f, mappedLeftEdge.x, 0.01f)
    }

    @Test
    fun hysteresisPreventsFlickerOnBriefDropsAndNoise() {
        val coach = FullBodyFramingCoach()
        val (alignedJ, alignedC) = alignedPose()
        val (cutJ, cutC) = alignedPose(ankleConf = 0.1f)

        // Two frames lock into "Take the shot"
        coach.evaluate(alignedJ, alignedC, 0f)
        val locked = coach.evaluate(alignedJ, alignedC, 0f)
        assertEquals(CoachStatus.LOCKED, locked.status)
        assertEquals(FullBodyFramingCoach.CUE_TAKE_SHOT, locked.headline)

        // One missing frame holds the previous instruction
        val heldMissing = coach.evaluate(emptyMap(), emptyMap(), 0f)
        assertEquals(CoachStatus.LOCKED, heldMissing.status)

        // One noisy frame does not break lock immediately
        val heldNoise = coach.evaluate(cutJ, cutC, 0f)
        assertEquals(CoachStatus.LOCKED, heldNoise.status)

        // Second consecutive cut-off frame transitions smoothly
        val switched = coach.evaluate(cutJ, cutC, 0f)
        assertEquals(CoachStatus.ADJUST, switched.status)
        assertEquals(FullBodyFramingCoach.CUE_STEP_ONE_PACE_BACK, switched.headline)
    }
}
