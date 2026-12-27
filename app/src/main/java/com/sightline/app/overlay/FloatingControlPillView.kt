package com.sightline.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.sightline.app.R
import com.sightline.app.domain.CoachMode
import com.sightline.app.domain.CoachStatus
import com.sightline.app.domain.CompositionRule
import com.sightline.app.domain.OverlayInstagramPreset
import com.sightline.app.domain.OverlayState
import com.sightline.app.ui.coachHeadline
import com.sightline.app.ui.displayText
import kotlin.math.abs

/**
 * Clutter-free Leica-editorial stock-camera overlay controller:
 * - Ghost Mode (default): minimal 38dp translucent obsidian edge nub with glowing status dot
 *   that stays unobtrusively off OEM camera buttons. Tap to expand; drag to reposition.
 * - Expanded Capsule + compact 2-row utility drawer:
 *   Row 1: Auto, Portrait, Land, Sym, Pose.
 *   Row 2: ✦ Scan (on-demand AI upgrade when optical-only), ▢ Box, ⊞ Rule, 65:24 XPan, Pose, Lab, Pause AI.
 * - Pre-allocates drawables and caches PillRenderSnapshot for zero allocation during IMU updates.
 */
@SuppressLint("ClickableViewAccessibility")
class FloatingControlPillView(
    context: Context,
    private val onSelectMode: (CoachMode) -> Unit,
    private val onToggleAi: () -> Unit,
    private val onToggleSubjectPick: () -> Unit,
    private val onClearSubjectPin: () -> Unit,
    private val onToggleGuides: () -> Unit,
    private val onCycleRule: () -> Unit = onToggleGuides,
    private val onToggleResize: () -> Unit,
    private val onTriggerHunt: () -> Unit = {},
    private val onToggleManualFrame: () -> Unit = {},
    private val onCyclePose: () -> Unit = {},
    private val onOpenLab: () -> Unit = {},
    private val onToggleGhostMode: () -> Unit = {},
    private val onToggleXPanMatte: () -> Unit = {},
    private val onSelectInstagramPreset: (OverlayInstagramPreset) -> Unit = {},
    private val onExpandedStateChanged: () -> Unit = {},
    private val onCloseOverlay: () -> Unit,
    private val onDragDelta: (dx: Int, dy: Int) -> Unit,
    private val onDragFinished: () -> Unit
) : LinearLayout(context) {

    private data class PillRenderSnapshot(
        val aiSuggestEnabled: Boolean,
        val isSubjectPickMode: Boolean,
        val coachStatus: CoachStatus,
        val headline: String,
        val modeTag: String,
        val isSubjectPinned: Boolean,
        val coachMode: CoachMode,
        val showGuideLines: Boolean,
        val activeRule: CompositionRule,
        val isResizeMode: Boolean,
        val isManualFrameMode: Boolean,
        val hasActiveManualFrame: Boolean,
        val activePoseId: String?,
        val ghostMode: Boolean,
        val showXPanMatte: Boolean,
        val overlayInstagramPreset: OverlayInstagramPreset,
        val isHorizonLevel: Boolean,
        val lockedShotScore: Int?
    )

    private val density = resources.displayMetrics.density
    private var drawerOpen = false
    private var expandedFromGhost = false
    private var lastGhostMode = true
    private var lastAiEnabled = false
    private var lastPinned = false
    private var lastSnapshot: PillRenderSnapshot? = null
    private val autoCollapseRunnable = Runnable {
        if (drawerOpen || (lastGhostMode && expandedFromGhost)) {
            drawerOpen = false
            if (lastGhostMode) expandedFromGhost = false
            applyGhostVisibility()
            onExpandedStateChanged()
        }
    }

    private val ghostNubDrawable = circleDrawable(COLOR_GHOST_GLASS, COLOR_BORDER_IDLE)
    private val ghostDotDrawable = circleDrawable(COLOR_IVORY)
    private val mainCapsuleDrawable = pillDrawable(COLOR_OBSIDIAN_GLASS, COLOR_BORDER_IDLE, 22f)
    private val statusDotDrawable = circleDrawable(COLOR_ASH)
    private val pickButtonDrawable = pillDrawable(COLOR_CHIP_DARK, Color.TRANSPARENT, 14f)
    private val modeChipDrawable = pillDrawable(COLOR_CHIP_DARK, Color.TRANSPARENT, 14f)
    private val ruleCycleDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val xpanDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val huntDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val boxDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val poseCycleDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val labDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val pauseAiDrawable = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
    private val modeButtonDrawables = mutableMapOf<CoachMode, GradientDrawable>()

    private val ghostNub: FrameLayout
    private val ghostDot: View

    private val mainCapsule: LinearLayout
    private val statusDot: View
    private val headlineText: TextView
    private val pickButton: TextView
    private val modeChip: TextView
    private val minimizeButton: TextView
    private val closeButton: TextView

    private val modeDrawer: LinearLayout
    private val modeButtons = mutableMapOf<CoachMode, TextView>()
    private val igPresetButtons = mutableMapOf<OverlayInstagramPreset, TextView>()
    private val igPresetDrawables = mutableMapOf<OverlayInstagramPreset, GradientDrawable>()
    private val controlsRow: LinearLayout
    private val ruleCycleChip: TextView
    private val xpanChip: TextView
    private val huntChip: TextView
    private val boxChip: TextView
    private val poseCycleChip: TextView
    private val labChip: TextView
    private val pauseAiChip: TextView

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL

        // 0. Minimal Ghost Mode side-edge nub (38dp circle with glowing status dot)
        ghostNub = FrameLayout(context).apply {
            background = ghostNubDrawable
            contentDescription = resources.getString(R.string.expand)
        }
        ghostDot = View(context).apply {
            background = ghostDotDrawable
        }
        ghostNub.addView(
            ghostDot,
            FrameLayout.LayoutParams(dp(10), dp(10), Gravity.CENTER)
        )
        attachDragOrTapListener(ghostNub) {
            expandedFromGhost = true
            drawerOpen = true
            applyGhostVisibility()
            onExpandedStateChanged()
        }

        // 1. Clean read-only coaching status pill (drag handle)
        mainCapsule = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = mainCapsuleDrawable
            elevation = 8f * density
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }

        statusDot = View(context).apply {
            background = statusDotDrawable
        }

        headlineText = TextView(context).apply {
            text = resources.getString(R.string.optical_level)
            setTextColor(COLOR_IVORY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            isSingleLine = true
            maxWidth = dp(152)
            ellipsize = TextUtils.TruncateAt.END
        }

        pickButton = TextView(context).apply {
            text = "◎"
            setTextColor(COLOR_STONE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            gravity = Gravity.CENTER
            background = pickButtonDrawable
            setPadding(dp(8), dp(3), dp(8), dp(3))
            setOnClickListener {
                if (lastPinned) onClearSubjectPin() else onToggleSubjectPick()
            }
        }

        modeChip = TextView(context).apply {
            text = resources.getString(R.string.tools)
            setTextColor(COLOR_IVORY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            background = modeChipDrawable
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                drawerOpen = !drawerOpen
                modeDrawer.visibility = if (drawerOpen) View.VISIBLE else View.GONE
                onExpandedStateChanged()
            }
        }

        minimizeButton = TextView(context).apply {
            text = "—"
            setTextColor(COLOR_STONE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            gravity = Gravity.CENTER
            contentDescription = resources.getString(R.string.collapse)
            setPadding(dp(6), dp(2), dp(4), dp(2))
            setOnClickListener {
                expandedFromGhost = false
                drawerOpen = false
                if (!lastGhostMode) {
                    onToggleGhostMode()
                }
                applyGhostVisibility()
                onExpandedStateChanged()
            }
        }

        closeButton = TextView(context).apply {
            text = "✕"
            setTextColor(COLOR_STONE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            isSingleLine = true
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(2), dp(4), dp(2))
            setOnClickListener { onCloseOverlay() }
        }

        mainCapsule.addView(statusDot, LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(8) })
        mainCapsule.addView(headlineText, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        attachDragOrTapListener(mainCapsule, onTap = null)

        // 1b. Separated compact action bar underneath status pill (better thumb targets, zero clutter)
        controlsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillDrawable(COLOR_OBSIDIAN_GLASS, COLOR_BORDER_IDLE, 18f)
            elevation = 8f * density
            setPadding(dp(8), dp(5), dp(8), dp(5))
        }
        controlsRow.addView(pickButton, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(6)
        })
        controlsRow.addView(modeChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(6)
        })
        controlsRow.addView(minimizeButton, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            marginEnd = dp(4)
        })
        controlsRow.addView(closeButton, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        attachDragOrTapListener(controlsRow, onTap = null)

        // 2. Streamlined 2-row Leica capsule drawer
        modeDrawer = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = pillDrawable(COLOR_OBSIDIAN_GLASS, COLOR_BORDER_IDLE, 18f)
            setPadding(dp(9), dp(7), dp(9), dp(7))
            visibility = View.GONE
        }

        val modesRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        val curatedModes = listOf(
            CoachMode.AUTO to resources.getString(R.string.mode_auto_label),
            CoachMode.PORTRAIT to resources.getString(R.string.mode_portrait_label),
            CoachMode.LANDSCAPE to resources.getString(R.string.land_short),
            CoachMode.CENTER to resources.getString(R.string.sym_short),
            CoachMode.POSE to resources.getString(R.string.mode_pose_label)
        )
        curatedModes.forEachIndexed { idx, (mode, shortName) ->
            val bg = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
            modeButtonDrawables[mode] = bg
            val btn = TextView(context).apply {
                text = shortName
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                background = bg
                setPadding(dp(8), dp(5), dp(8), dp(5))
                setOnClickListener {
                    onSelectMode(mode)
                    drawerOpen = false
                    modeDrawer.visibility = View.GONE
                    onExpandedStateChanged()
                }
            }
            modeButtons[mode] = btn
            modesRow.addView(btn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                if (idx < curatedModes.lastIndex) marginEnd = dp(4)
            })
        }

        val toolsRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }

        huntChip = makeUtilChip("✦ AI", huntDrawable) {
            drawerOpen = false
            modeDrawer.visibility = View.GONE
            if (!lastAiEnabled) {
                onToggleAi()
            } else {
                onTriggerHunt()
            }
            onExpandedStateChanged()
        }
        boxChip = makeUtilChip(resources.getString(R.string.box), boxDrawable) {
            drawerOpen = false
            modeDrawer.visibility = View.GONE
            if (!lastAiEnabled) {
                onToggleAi()
            } else {
                onToggleManualFrame()
            }
            onExpandedStateChanged()
        }
        ruleCycleChip = makeUtilChip(resources.getString(R.string.ui_3rds), ruleCycleDrawable) {
            onCycleRule()
        }.apply {
            setOnLongClickListener {
                drawerOpen = false
                modeDrawer.visibility = View.GONE
                onToggleResize()
                onExpandedStateChanged()
                true
            }
        }
        xpanChip = makeUtilChip("65:24", xpanDrawable) {
            onToggleXPanMatte()
        }
        poseCycleChip = makeUtilChip(resources.getString(R.string.pose_control), poseCycleDrawable) {
            onCyclePose()
        }
        labChip = makeUtilChip(resources.getString(R.string.lab), labDrawable) {
            drawerOpen = false
            modeDrawer.visibility = View.GONE
            onOpenLab()
        }
        pauseAiChip = makeUtilChip("❚❚", pauseAiDrawable) {
            drawerOpen = false
            modeDrawer.visibility = View.GONE
            onToggleAi()
            onExpandedStateChanged()
        }.apply {
            setTextColor(COLOR_STONE)
            setPadding(dp(7), dp(5), dp(7), dp(5))
        }

        toolsRow.addView(huntChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) })
        toolsRow.addView(boxChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) })
        toolsRow.addView(ruleCycleChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) })
        toolsRow.addView(xpanChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) })
        toolsRow.addView(poseCycleChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) })
        toolsRow.addView(labChip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(4) })
        toolsRow.addView(pauseAiChip)

        // 3rd row: Instagram framing presets shared with in-app camera
        val igRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }
        val igPresets = listOf(
            OverlayInstagramPreset.PORTRAIT to resources.getString(R.string.ig_portrait),
            OverlayInstagramPreset.FULL_BODY to resources.getString(R.string.ig_full),
            OverlayInstagramPreset.CAFE to resources.getString(R.string.ig_cafe),
            OverlayInstagramPreset.STORY to resources.getString(R.string.ig_story),
            OverlayInstagramPreset.REEL to resources.getString(R.string.ig_reel)
        )
        igPresets.forEachIndexed { idx, (preset, label) ->
            val bg = pillDrawable(COLOR_CHIP_DARKER, Color.TRANSPARENT, 11f)
            igPresetDrawables[preset] = bg
            val btn = TextView(context).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(COLOR_STONE)
                background = bg
                setPadding(dp(7), dp(4), dp(7), dp(4))
                setOnClickListener {
                    val cur = lastSnapshot?.overlayInstagramPreset ?: OverlayInstagramPreset.NONE
                    onSelectInstagramPreset(if (cur == preset) OverlayInstagramPreset.NONE else preset)
                    scheduleAutoCollapse()
                }
            }
            igPresetButtons[preset] = btn
            igRow.addView(btn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                if (idx < igPresets.lastIndex) marginEnd = dp(4)
            })
        }

        modeDrawer.addView(modesRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
        })
        modeDrawer.addView(igRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(6)
        })
        modeDrawer.addView(toolsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        addView(ghostNub, LayoutParams(dp(38), dp(38)))
        addView(mainCapsule)
        addView(controlsRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(5)
        })
        addView(modeDrawer, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
        })
        applyGhostVisibility()
    }

    private fun scheduleAutoCollapse() {
        removeCallbacks(autoCollapseRunnable)
        if (drawerOpen || (lastGhostMode && expandedFromGhost)) {
            postDelayed(autoCollapseRunnable, AUTO_COLLAPSE_MS)
        }
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(autoCollapseRunnable)
        super.onDetachedFromWindow()
    }

    private fun applyGhostVisibility() {
        val showGhostOnly = lastGhostMode && !expandedFromGhost
        ghostNub.visibility = if (showGhostOnly) View.VISIBLE else View.GONE
        mainCapsule.visibility = if (showGhostOnly) View.GONE else View.VISIBLE
        controlsRow.visibility = if (showGhostOnly) View.GONE else View.VISIBLE
        modeDrawer.visibility = if (!showGhostOnly && drawerOpen) View.VISIBLE else View.GONE
        scheduleAutoCollapse()
    }

    fun updateState(state: OverlayState) {
        val coaching = state.coaching
        val snapshot = PillRenderSnapshot(
            aiSuggestEnabled = state.aiSuggestEnabled,
            isSubjectPickMode = state.isSubjectPickMode,
            coachStatus = coaching.status,
            headline = coaching.headline,
            modeTag = coaching.modeTag,
            isSubjectPinned = coaching.isSubjectPinned,
            coachMode = state.coachMode,
            showGuideLines = state.showGuideLines,
            activeRule = state.activeRule,
            isResizeMode = state.isResizeMode,
            isManualFrameMode = state.isManualFrameMode,
            hasActiveManualFrame = state.activeManualFrame != null,
            activePoseId = state.activePoseId,
            ghostMode = state.ghostMode,
            showXPanMatte = state.showXPanMatte,
            overlayInstagramPreset = state.overlayInstagramPreset,
            isHorizonLevel = state.isHorizonLevel,
            lockedShotScore = if (coaching.status == CoachStatus.LOCKED) coaching.shotScore else null
        )
        if (snapshot == lastSnapshot) return
        val prevGhost = lastGhostMode
        lastSnapshot = snapshot

        lastGhostMode = state.ghostMode
        lastAiEnabled = state.aiSuggestEnabled
        lastPinned = coaching.isSubjectPinned
        if (prevGhost != state.ghostMode) {
            if (!state.ghostMode) expandedFromGhost = false
            applyGhostVisibility()
            onExpandedStateChanged()
        }

        val headline = coachHeadline(coaching.headline, resources.configuration.locales[0].language)

        // Update Ghost Nub status dot + border subtly
        val ghostDotColor = when {
            state.aiSuggestEnabled && coaching.status == CoachStatus.LOCKED -> COLOR_LOCK_GREEN
            state.aiSuggestEnabled && coaching.status == CoachStatus.ADJUST -> COLOR_AMBER
            !state.aiSuggestEnabled && state.isHorizonLevel -> COLOR_LOCK_GREEN
            !state.aiSuggestEnabled && coaching.status == CoachStatus.ADJUST -> COLOR_AMBER
            else -> COLOR_IVORY
        }
        val ghostBorderColor = when (ghostDotColor) {
            COLOR_LOCK_GREEN -> COLOR_BORDER_GREEN
            COLOR_AMBER -> COLOR_BORDER_AMBER
            else -> COLOR_BORDER_IDLE
        }
        ghostDotDrawable.setColor(ghostDotColor)
        ghostNubDrawable.setStroke(dp(1), ghostBorderColor)

        if (!state.aiSuggestEnabled) {
            val isLevelOk = state.isHorizonLevel
            mainCapsuleDrawable.setStroke(dp(1), if (isLevelOk) COLOR_BORDER_GREEN else COLOR_BORDER_IDLE)
            statusDotDrawable.setColor(if (isLevelOk) COLOR_LOCK_GREEN else COLOR_AMBER)
            headlineText.text = headline
            headlineText.setTextColor(if (isLevelOk) COLOR_LOCK_GREEN else COLOR_IVORY)
            pickButton.visibility = View.GONE
            modeChip.text = resources.getString(R.string.tools)
            modeChip.setTextColor(COLOR_IVORY)
            modeChipDrawable.setColor(COLOR_CHIP_DARK)
            pauseAiChip.visibility = View.GONE
            styleUtilChip(huntChip, huntDrawable, active = false, label = "✦ AI")
        } else {
            pickButton.visibility = View.VISIBLE
            pauseAiChip.visibility = View.VISIBLE
            styleUtilChip(huntChip, huntDrawable, active = false, label = resources.getString(R.string.scan))
            when {
                state.isSubjectPickMode -> {
                    mainCapsuleDrawable.setStroke(dp(1), COLOR_BORDER_AMBER)
                    statusDotDrawable.setColor(COLOR_AMBER)
                    headlineText.text = resources.getString(R.string.pick)
                    headlineText.setTextColor(COLOR_IVORY)
                    pickButton.text = resources.getString(R.string.cancel)
                    pickButton.setTextColor(COLOR_OBSIDIAN)
                    pickButtonDrawable.setColor(COLOR_AMBER)
                }
                coaching.isSubjectPinned -> {
                    val isLocked = coaching.status == CoachStatus.LOCKED
                    mainCapsuleDrawable.setStroke(dp(1), if (isLocked) COLOR_BORDER_GREEN else COLOR_BORDER_AMBER)
                    statusDotDrawable.setColor(if (isLocked) COLOR_LOCK_GREEN else COLOR_AMBER)
                    headlineText.text = if (isLocked && coaching.shotScore != null) {
                        "$headline · ${coaching.shotScore}"
                    } else {
                        headline
                    }
                    headlineText.setTextColor(if (isLocked) COLOR_LOCK_GREEN else COLOR_IVORY)
                    pickButton.text = resources.getString(R.string.unpin)
                    pickButton.setTextColor(COLOR_OBSIDIAN)
                    pickButtonDrawable.setColor(COLOR_IVORY)
                }
                else -> {
                    val isLocked = coaching.status == CoachStatus.LOCKED
                    val dotColor = when (coaching.status) {
                        CoachStatus.LOCKED -> COLOR_LOCK_GREEN
                        CoachStatus.ADJUST -> COLOR_AMBER
                        CoachStatus.SEARCHING -> COLOR_ASH
                    }
                    mainCapsuleDrawable.setStroke(
                        dp(1),
                        when (coaching.status) {
                            CoachStatus.LOCKED -> COLOR_BORDER_GREEN
                            CoachStatus.ADJUST -> COLOR_BORDER_AMBER
                            CoachStatus.SEARCHING -> COLOR_BORDER_IDLE
                        }
                    )
                    statusDotDrawable.setColor(dotColor)
                    headlineText.text = if (isLocked && coaching.shotScore != null) {
                        "$headline · ${coaching.shotScore}"
                    } else {
                        headline
                    }
                    headlineText.setTextColor(if (isLocked) COLOR_LOCK_GREEN else COLOR_IVORY)
                    pickButton.text = "◎"
                    pickButton.setTextColor(COLOR_STONE)
                    pickButtonDrawable.setColor(COLOR_CHIP_DARK)
                }
            }

            val rawLabel = if (state.coachMode == CoachMode.AUTO && coaching.modeTag != "Auto") {
                coaching.modeTag
            } else {
                state.coachMode.label
            }
            val compactTag = when (rawLabel) {
                "Portrait" -> resources.getString(R.string.face)
                "Landscape" -> resources.getString(R.string.land)
                "Center" -> resources.getString(R.string.sym)
                "Object" -> resources.getString(R.string.obj)
                "Pose" -> resources.getString(R.string.pose_chip)
                else -> resources.getString(R.string.auto_chip)
            }
            modeChip.text = compactTag
            modeChip.setTextColor(COLOR_IVORY)
            modeChipDrawable.setColor(COLOR_CHIP_DARK)
        }

        for ((mode, btn) in modeButtons) {
            val active = mode == state.coachMode || (mode == CoachMode.AUTO && state.coachMode == CoachMode.OBJECT)
            btn.setTextColor(if (active) COLOR_OBSIDIAN else COLOR_STONE)
            modeButtonDrawables[mode]?.setColor(if (active) COLOR_AMBER else COLOR_CHIP_DARKER)
        }

        val ruleLabel = if (state.isResizeMode) {
            resources.getString(R.string.ui_frame)
        } else if (state.showGuideLines) {
            "⊞ ${resources.displayText(state.activeRule.shortLabel)}"
        } else {
            resources.getString(R.string.ui_off)
        }
        styleUtilChip(
            view = ruleCycleChip,
            bg = ruleCycleDrawable,
            active = state.showGuideLines || state.isResizeMode,
            label = ruleLabel
        )
        styleUtilChip(
            view = xpanChip,
            bg = xpanDrawable,
            active = state.showXPanMatte,
            label = "65:24"
        )
        styleUtilChip(
            view = boxChip,
            bg = boxDrawable,
            active = state.isManualFrameMode || state.activeManualFrame != null,
            label = resources.getString(R.string.box)
        )
        poseCycleChip.visibility = if (state.coachMode == CoachMode.POSE) View.VISIBLE else View.GONE
        for ((preset, btn) in igPresetButtons) {
            val active = preset == state.overlayInstagramPreset
            btn.setTextColor(if (active) COLOR_OBSIDIAN else COLOR_STONE)
            igPresetDrawables[preset]?.setColor(if (active) COLOR_AMBER else COLOR_CHIP_DARKER)
        }
    }

    private fun makeUtilChip(label: String, bg: GradientDrawable, onClick: () -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COLOR_STONE)
            background = bg
            setPadding(dp(7), dp(5), dp(7), dp(5))
            setOnClickListener { onClick() }
        }

    private fun styleUtilChip(view: TextView, bg: GradientDrawable, active: Boolean, label: String) {
        view.text = label
        view.setTextColor(if (active) COLOR_OBSIDIAN else COLOR_STONE)
        bg.setColor(if (active) COLOR_AMBER else COLOR_CHIP_DARKER)
    }

    private fun attachDragOrTapListener(target: View, onTap: (() -> Unit)?) {
        var downX = 0f
        var downY = 0f
        var lastX = 0f
        var lastY = 0f
        var moved = false
        val slopPx = (6f * density).toInt().coerceAtLeast(6)
        target.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    lastX = event.rawX
                    lastY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!moved && (abs(event.rawX - downX) > slopPx || abs(event.rawY - downY) > slopPx)) {
                        moved = true
                    }
                    if (moved) {
                        val dx = (event.rawX - lastX).toInt()
                        val dy = (event.rawY - lastY).toInt()
                        if (dx != 0 || dy != 0) {
                            onDragDelta(dx, dy)
                            lastX = event.rawX
                            lastY = event.rawY
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        onDragFinished()
                    } else {
                        onTap?.invoke()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (moved) onDragFinished()
                    true
                }
                else -> false
            }
        }
    }

    private fun pillDrawable(fill: Int, stroke: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(fill)
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }

    private fun circleDrawable(fill: Int, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }

    private fun dp(v: Int): Int = (v * density).toInt()

    companion object {
        private const val AUTO_COLLAPSE_MS = 8000L
        private val COLOR_GHOST_GLASS = Color.parseColor("#E611100E")
        private val COLOR_OBSIDIAN_GLASS = Color.parseColor("#F511100E")
        private val COLOR_OBSIDIAN = Color.parseColor("#090908")
        private val COLOR_IVORY = Color.parseColor("#F4F1EA")
        private val COLOR_STONE = Color.parseColor("#9C968B")
        private val COLOR_ASH = Color.parseColor("#5D5952")
        private val COLOR_AMBER = Color.parseColor("#E8A838")
        private val COLOR_LOCK_GREEN = Color.parseColor("#34D399")
        private val COLOR_CHIP_DARK = Color.parseColor("#252420")
        private val COLOR_CHIP_DARKER = Color.parseColor("#1A1917")
        private val COLOR_BORDER_IDLE = Color.parseColor("#38F4F1EA")
        private val COLOR_BORDER_AMBER = Color.parseColor("#77E8A838")
        private val COLOR_BORDER_GREEN = Color.parseColor("#7734D399")
    }
}
