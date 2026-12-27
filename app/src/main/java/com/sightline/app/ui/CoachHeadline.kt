package com.sightline.app.ui

// Keep the engine's original cues intact for tracking and lock comparisons.
internal fun coachHeadline(text: String, language: String): String {
    if (language != "ko") return text
    return text.split(" · ").joinToString(" · ") { cue ->
        when (cue) {
            "Point at your subject", "Point at subject" -> "피사체를 비추세요"
            "Point at a face" -> "얼굴을 비추세요"
            "Frame a person", "Frame portrait", "frame portrait" -> "인물을 담으세요"
            "Subject out of view" -> "피사체가 화면을 벗어났어요"
            "Too dark" -> "너무 어두워요"
            "Hold still to scan…" -> "움직이지 마세요…"
            "Hold steady", "Hold steady…" -> "그대로 유지하세요"
            "Move closer" -> "더 가까이 가세요"
            "Step back" -> "뒤로 물러나세요"
            "Step one pace back" -> "한 걸음 뒤로 가세요"
            "Step back slightly" -> "조금 뒤로 가세요"
            "Take the shot", "take shot" -> "지금 찍으세요"
            "Tilt up", "tilt up" -> "위로 기울이세요"
            "Tilt down", "tilt down" -> "아래로 기울이세요"
            "Pan left" -> "왼쪽으로"
            "Pan right" -> "오른쪽으로"
            "Rotate right slightly" -> "오른쪽으로 살짝 돌리세요"
            "Rotate left slightly" -> "왼쪽으로 살짝 돌리세요"
            "Optical" -> "구도 안내"
            "Level" -> "수평"
            "Level phone", "Level the horizon" -> "수평을 맞추세요"
            "Great horizon" -> "수평선 위치가 좋아요"
            "Frame the horizon" -> "수평선을 담으세요"
            "headroom" -> "머리 위 여백 확보"
            "favor upper" -> "위쪽 강조"
            "favor lower" -> "아래쪽 강조"
            "off center" -> "중앙에서 벗어나게"
            "center" -> "중앙 정렬"
            "Aim straight" -> "정면을 비추세요"
            "Center subject or ◎" -> "중앙에 맞추거나 ◎ 터치"
            "Aim into lines" -> "선이 모이는 곳을 비추세요"
            "Isolate subject" -> "피사체를 돋보이게"
            "Frame light & color" -> "빛과 색을 담으세요"
            "Frame focal spot" -> "시선이 가는 곳을 담으세요"
            "Hold pose" -> "자세 유지"
            "show torso" -> "상체가 보이게"
            "Match torso lean" -> "상체 기울기를 맞추세요"
            "Square shoulders" -> "어깨를 펴세요"
            "Adjust left arm", "Shift left arm" -> "왼팔을 조정하세요"
            "Adjust right arm", "Shift right arm" -> "오른팔을 조정하세요"
            "Adjust left leg" -> "왼쪽 다리를 조정하세요"
            "Adjust right leg" -> "오른쪽 다리를 조정하세요"
            "Adjust left shin" -> "왼쪽 종아리를 조정하세요"
            "Adjust right shin" -> "오른쪽 종아리를 조정하세요"
            "crop" -> "크롭"
            else -> when {
                cue.startsWith("Zoom ") -> "확대 ${cue.removePrefix("Zoom ")}"
                cue.startsWith("Centered (") -> cue.replaceFirst("Centered", "중앙 정렬")
                cue.startsWith("Align to guide (") -> cue.replaceFirst("Align to guide", "자세 맞추기")
                cue.startsWith("Step closer (") -> cue.replaceFirst("Step closer", "더 가까이")
                cue.startsWith("or tap ") -> "또는 ${cue.removePrefix("or tap ")} 터치"
                cue.endsWith(" MP crop") -> cue.replaceFirst(" MP crop", " MP 크롭")
                else -> cue
            }
        }
    }
}
