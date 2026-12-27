package com.sightline.app.ai

import com.sightline.app.domain.CoachStatus
import com.sightline.app.domain.CoachingInstruction
import com.sightline.app.domain.CompositionRule
import com.sightline.app.domain.NormPoint
import com.sightline.app.domain.PoseJoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Evaluates full-body framing against the Instagram 3:4 guide lines (top 8%, bottom 94%, center 50%)
 * using ML Kit pose landmarks. Includes center-crop projection and temporal hysteresis so the
 * single on-screen instruction stays calm and never flickers on brief detection drops.
 */
class FullBodyFramingCoach {

    private var currentStatus: CoachStatus = CoachStatus.SEARCHING
    private var currentHeadline: String = CUE_FRAME_PERSON
    private var candidateStatus: CoachStatus = CoachStatus.SEARCHING
    private var candidateHeadline: String = CUE_FRAME_PERSON
    private var candidateStreak: Int = 0
    private var missingStreak: Int = 0

    fun reset() {
        currentStatus = CoachStatus.SEARCHING
        currentHeadline = CUE_FRAME_PERSON
        candidateStatus = CoachStatus.SEARCHING
        candidateHeadline = CUE_FRAME_PERSON
        candidateStreak = 0
        missingStreak = 0
    }

    fun evaluate(
        joints: Map<PoseJoint, NormPoint>,
        confidences: Map<PoseJoint, Float>,
        horizonTiltDegrees: Float,
        sourceAspect: Float = TARGET_ASPECT,
        targetAspect: Float = TARGET_ASPECT
    ): CoachingInstruction {
        val raw = evaluateRaw(joints, confidences, horizonTiltDegrees, sourceAspect, targetAspect)

        if (raw == null) {
            missingStreak++
            if (missingStreak >= MAX_MISSING_HOLD_FRAMES) {
                currentStatus = CoachStatus.SEARCHING
                currentHeadline = CUE_FRAME_PERSON
                candidateStatus = currentStatus
                candidateHeadline = currentHeadline
                candidateStreak = 0
            }
            return buildInstruction(currentStatus, currentHeadline)
        }

        missingStreak = 0
        val (nextStatus, nextHeadline) = raw

        if (nextStatus == currentStatus && nextHeadline == currentHeadline) {
            candidateStatus = nextStatus
            candidateHeadline = nextHeadline
            candidateStreak = 0
        } else if (nextStatus == candidateStatus && nextHeadline == candidateHeadline) {
            candidateStreak++
            val required = if (nextStatus == CoachStatus.LOCKED || currentStatus == CoachStatus.LOCKED) {
                LOCK_HYSTERESIS_FRAMES
            } else {
                SWITCH_HYSTERESIS_FRAMES
            }
            if (candidateStreak >= required) {
                currentStatus = nextStatus
                currentHeadline = nextHeadline
                candidateStreak = 0
            }
        } else {
            candidateStatus = nextStatus
            candidateHeadline = nextHeadline
            candidateStreak = 1
        }

        return buildInstruction(currentStatus, currentHeadline)
    }

    private fun buildInstruction(status: CoachStatus, headline: String): CoachingInstruction {
        return CoachingInstruction(
            status = status,
            headline = headline,
            modeTag = MODE_TAG,
            lockProgress = if (status == CoachStatus.LOCKED) 1f else 0f,
            suggestedRule = CompositionRule.CENTER_SYMMETRY
        )
    }

    companion object {
        const val MODE_TAG = "FullBody"
        const val TARGET_ASPECT = 3f / 4f

        const val HEAD_LINE_Y = 0.08f
        const val FEET_LINE_Y = 0.94f
        const val CENTER_X = 0.50f

        const val CUE_FRAME_PERSON = "Frame a person"
        const val CUE_STEP_ONE_PACE_BACK = "Step one pace back"
        const val CUE_STEP_BACK_SLIGHTLY = "Step back slightly"
        const val CUE_MOVE_CLOSER = "Move closer"
        const val CUE_TILT_UP = "Tilt up"
        const val CUE_TILT_DOWN = "Tilt down"
        const val CUE_PAN_LEFT = "Pan left"
        const val CUE_PAN_RIGHT = "Pan right"
        const val CUE_LEVEL_PHONE = "Level phone"
        const val CUE_TAKE_SHOT = "Take the shot"

        private const val MIN_BODY_CONF = 0.45f
        private const val MIN_ANKLE_CONF = 0.40f
        private const val SWITCH_HYSTERESIS_FRAMES = 3
        private const val LOCK_HYSTERESIS_FRAMES = 2
        private const val MAX_MISSING_HOLD_FRAMES = 4

        /**
         * Maps a normalized point from analysis buffer aspect ratio into the center-cropped
         * preview viewport aspect ratio.
         */
        fun mapCenterCrop(pt: NormPoint, srcAspect: Float, dstAspect: Float): NormPoint {
            if (srcAspect <= 0f || dstAspect <= 0f || abs(srcAspect - dstAspect) < 0.01f) {
                return pt
            }
            return if (srcAspect > dstAspect) {
                val visibleW = dstAspect / srcAspect
                val cropLeft = (1f - visibleW) * 0.5f
                NormPoint(x = (pt.x - cropLeft) / visibleW, y = pt.y)
            } else {
                val visibleH = srcAspect / dstAspect
                val cropTop = (1f - visibleH) * 0.5f
                NormPoint(x = pt.x, y = (pt.y - cropTop) / visibleH)
            }
        }

        internal fun evaluateRaw(
            joints: Map<PoseJoint, NormPoint>,
            confidences: Map<PoseJoint, Float>,
            horizonTiltDegrees: Float,
            sourceAspect: Float = TARGET_ASPECT,
            targetAspect: Float = TARGET_ASPECT
        ): Pair<CoachStatus, String>? {
            fun pt(joint: PoseJoint, minConf: Float = MIN_BODY_CONF): NormPoint? {
                val p = joints[joint] ?: return null
                val c = confidences[joint] ?: 0f
                if (c < minConf) return null
                return mapCenterCrop(p, sourceAspect, targetAspect)
            }

            val nose = pt(PoseJoint.NOSE)
            val lShoulder = pt(PoseJoint.LEFT_SHOULDER)
            val rShoulder = pt(PoseJoint.RIGHT_SHOULDER)
            val lHip = pt(PoseJoint.LEFT_HIP)
            val rHip = pt(PoseJoint.RIGHT_HIP)
            val lAnkle = pt(PoseJoint.LEFT_ANKLE, MIN_ANKLE_CONF)
            val rAnkle = pt(PoseJoint.RIGHT_ANKLE, MIN_ANKLE_CONF)

            if (nose == null && lShoulder == null && rShoulder == null) {
                return null
            }

            val centerPts = listOfNotNull(lShoulder, rShoulder, lHip, rHip)
            val centerX = if (centerPts.isNotEmpty()) {
                centerPts.map { it.x }.average().toFloat()
            } else {
                nose?.x ?: CENTER_X
            }

            val shoulderY = listOfNotNull(lShoulder, rShoulder).takeIf { it.isNotEmpty() }
                ?.map { it.y }?.average()?.toFloat()
            val hipY = listOfNotNull(lHip, rHip).takeIf { it.isNotEmpty() }
                ?.map { it.y }?.average()?.toFloat()

            // Estimate top of head above nose from torso/shoulder proportions when available.
            val headAllowance = when {
                nose != null && shoulderY != null && shoulderY > nose.y ->
                    ((shoulderY - nose.y) * 0.72f).coerceIn(0.045f, 0.14f)
                shoulderY != null && hipY != null && hipY > shoulderY ->
                    ((hipY - shoulderY) * 0.45f).coerceIn(0.045f, 0.14f)
                else -> 0.065f
            }
            val headTopY = when {
                nose != null -> nose.y - headAllowance
                shoulderY != null -> shoulderY - headAllowance * 1.6f
                else -> 0f
            }

            val ankles = listOfNotNull(lAnkle, rAnkle)
            val lowestAnkleY = ankles.maxOfOrNull { it.y }

            // 1. Feet missing or cut off below the frame / guide line
            if (lowestAnkleY == null) {
                return CoachStatus.ADJUST to CUE_STEP_ONE_PACE_BACK
            }
            if (lowestAnkleY > 0.97f) {
                return CoachStatus.ADJUST to CUE_STEP_ONE_PACE_BACK
            }

            // 2. Head cut off or too close to top line
            if (headTopY < 0.035f) {
                return if (lowestAnkleY < 0.85f) {
                    CoachStatus.ADJUST to CUE_TILT_UP
                } else {
                    CoachStatus.ADJUST to CUE_STEP_ONE_PACE_BACK
                }
            }

            // 3. Subject below bottom line
            if (lowestAnkleY > FEET_LINE_Y) {
                return if (headTopY > 0.15f) {
                    CoachStatus.ADJUST to CUE_TILT_DOWN
                } else {
                    CoachStatus.ADJUST to CUE_STEP_ONE_PACE_BACK
                }
            }

            // 4. Head slightly above top line
            if (headTopY < HEAD_LINE_Y) {
                return if (lowestAnkleY < 0.87f) {
                    CoachStatus.ADJUST to CUE_TILT_UP
                } else {
                    CoachStatus.ADJUST to CUE_STEP_BACK_SLIGHTLY
                }
            }

            // 5. Too far away (person fills less than ~52% of the vertical frame)
            val bodyHeight = max(0f, lowestAnkleY - headTopY)
            if (bodyHeight < 0.52f) {
                return CoachStatus.ADJUST to CUE_MOVE_CLOSER
            }

            // 6. Horizontal centering (allow small natural margin)
            val dx = centerX - CENTER_X
            if (abs(dx) > 0.13f) {
                return CoachStatus.ADJUST to if (dx < 0f) CUE_PAN_LEFT else CUE_PAN_RIGHT
            }

            // 7. Horizon level check
            if (abs(horizonTiltDegrees) > 2.5f) {
                return CoachStatus.ADJUST to CUE_LEVEL_PHONE
            }

            return CoachStatus.LOCKED to CUE_TAKE_SHOT
        }
    }
}
