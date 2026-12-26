package `in`.bansil.care.features.scrollsense

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest

class ScrollSenseAccessibilityService : AccessibilityService() {

    companion object {
        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: ScrollSenseRepository
    private var config = ScrollSenseConfig()
    private var latestStats = DailyScrollStats(ScrollSenseRepository.currentDateKey(), emptyMap(), 0, 0, 0L)

    // Session & Transition Deduplication State
    private var activePlatform: ScrollPlatform? = null
    private var sessionStartMillis: Long = 0L
    private var sessionVideoCount: Int = 0
    private var lastScrollEventMillis: Long = 0L
    private val recentSignatures = ArrayDeque<String>(24)

    // Floating Bar & Gentle Interruption Overlay
    private var windowManager: WindowManager? = null
    private var floatingBarView: LinearLayout? = null
    private var floatingTextView: TextView? = null
    private var interruptionOverlayView: LinearLayout? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isServiceConnected.value = true
        repository = ScrollSenseRepository(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        serviceScope.launch {
            repository.configFlow.collectLatest { updated ->
                config = updated
                if (!updated.trackingEnabled || !updated.floatingBarEnabled) {
                    removeFloatingBar()
                } else if (activePlatform != null || !updated.hideOutsideSupportedFeeds) {
                    showOrUpdateFloatingBar()
                }
            }
        }

        serviceScope.launch {
            repository.todayStatsFlow.collectLatest { stats ->
                latestStats = stats
                if (floatingBarView != null) {
                    showOrUpdateFloatingBar()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !config.trackingEnabled) return
        val pkg = event.packageName?.toString() ?: return
        val platform = ScrollPlatform.fromPackage(pkg)

        if (platform == null) {
            if (activePlatform != null) {
                endActiveSession()
                if (config.hideOutsideSupportedFeeds) removeFloatingBar()
            }
            return
        }

        // Start or switch active short-video session
        if (activePlatform != platform) {
            activePlatform = platform
            sessionStartMillis = System.currentTimeMillis()
            sessionVideoCount = 0
            recentSignatures.clear()
        }

        if (config.floatingBarEnabled && Settings.canDrawOverlays(this)) {
            showOrUpdateFloatingBar()
        }

        // Only evaluate genuine vertical pager transitions
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return

        val now = System.currentTimeMillis()
        // Debounce rapid layout passes (< 900ms cannot be a distinct watched reel/short)
        if (now - lastScrollEventMillis < 900L) return

        val root = rootInActiveWindow ?: return
        val evaluation = evaluateFeedTransition(platform, event, root) ?: return

        // Guard against backward scroll to an already counted video in this session
        if (evaluation.signature in recentSignatures) return
        if (recentSignatures.size >= 20) recentSignatures.removeFirst()
        recentSignatures.addLast(evaluation.signature)

        lastScrollEventMillis = now
        sessionVideoCount++
        val sessionElapsed = (now - sessionStartMillis).coerceAtLeast(1000L)

        serviceScope.launch {
            val updatedStats = repository.recordConfirmedScroll(platform, sessionVideoCount, sessionElapsed)
            latestStats = updatedStats
            showOrUpdateFloatingBar()

            if (ScrollSenseRepository.shouldTriggerGentleInterruption(
                    totalToday = updatedStats.totalVideos,
                    dailyLimit = config.totalDailyLimit,
                    reminderFrequency = config.reminderFrequencyVideos,
                    nowMs = now,
                    snoozedUntilMs = config.snoozedUntilMillis
                )
            ) {
                showGentleInterruptionOverlay(updatedStats)
            }
        }
    }

    private data class TransitionEvaluation(val signature: String)

    /**
     * Platform-specific feed context validator.
     * Rejects comment drawers, text input, profile pages, and home feeds.
     */
    private fun evaluateFeedTransition(
        platform: ScrollPlatform,
        event: AccessibilityEvent,
        root: AccessibilityNodeInfo
    ): TransitionEvaluation? {
        val sourceClass = event.className?.toString().orEmpty()
        val isPagerOrRecycler = sourceClass.contains("ViewPager", ignoreCase = true) ||
            sourceClass.contains("RecyclerView", ignoreCase = true)
        if (!isPagerOrRecycler) return null

        // Collect structural resource IDs only (never user text or messages)
        val viewIds = mutableListOf<String>()
        collectViewIds(root, viewIds, depth = 0)
        val joinedIds = viewIds.joinToString("|").lowercase()

        // Exclude comments sheets, share sheets, or search/chat overlays
        if (joinedIds.contains("comment") ||
            joinedIds.contains("bottom_sheet") ||
            joinedIds.contains("direct_inbox") ||
            joinedIds.contains("message")
        ) {
            return null
        }

        val inShortFeedContext = when (platform) {
            ScrollPlatform.INSTAGRAM_REELS ->
                joinedIds.contains("clips") || joinedIds.contains("reel")
            ScrollPlatform.YOUTUBE_SHORTS ->
                joinedIds.contains("reel_watch") || joinedIds.contains("shorts")
            ScrollPlatform.TIKTOK ->
                joinedIds.contains("viewpager") || joinedIds.contains("feed")
            ScrollPlatform.FACEBOOK_REELS ->
                joinedIds.contains("reels") || joinedIds.contains("fb_shorts")
            ScrollPlatform.SNAPCHAT_SPOTLIGHT ->
                joinedIds.contains("spotlight") || joinedIds.contains("opera")
        }

        if (!inShortFeedContext) return null

        // Build structural signature from scroll index / item count without reading private content
        val sig = "${platform.id}:${event.fromIndex}:${event.toIndex}:${event.itemCount}:${viewIds.take(4).hashCode()}"
        return TransitionEvaluation(sig)
    }

    private fun collectViewIds(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 5 || out.size >= 24) return
        node.viewIdResourceName?.let { out.add(it) }
        for (i in 0 until node.childCount) {
            collectViewIds(node.getChild(i), out, depth + 1)
        }
    }

    private fun endActiveSession() {
        activePlatform = null
        sessionVideoCount = 0
        recentSignatures.clear()
    }

    private fun showOrUpdateFloatingBar() {
        if (!config.floatingBarEnabled || !Settings.canDrawOverlays(this)) return
        val wm = windowManager ?: return

        val mood = ScrollSenseRepository.evaluateMood(latestStats.totalVideos, config.moodThresholds)
        val labelText = if (config.minimizeToBubble) {
            buildString {
                if (config.showMoodEmoji) append("${mood.emoji} ")
                if (config.showScrollCount) append("${latestStats.totalVideos}")
            }.ifBlank { "SS" }
        } else {
            buildString {
                if (config.showMoodEmoji) append("${mood.emoji} ")
                activePlatform?.let { append("${it.displayName} • ") }
                if (config.showScrollCount) append("${latestStats.totalVideos}")
                if (config.showLimitProgress && config.totalDailyLimit > 0) {
                    append("/${config.totalDailyLimit}")}
}.ifBlank { "ScrollSense Active" }
}
if (floatingBarView == null) {
val bg = GradientDrawable().apply {
setColor(0xE60D0D0D.toInt())
cornerRadius = 48f
setStroke(2, 0xFFFBBD05.toInt())
}
val container = LinearLayout(this).apply {
orientation = LinearLayout.HORIZONTAL
gravity = Gravity.CENTER_VERTICAL
background = bg
setPadding(26, 14, 26, 14)
}
val tv = TextView(this).apply {
setTextColor(0xFFFFFFFF.toInt())
textSize = 12f
typeface = Typeface.DEFAULT_BOLD
}
container.addView(tv)
val params = WindowManager.LayoutParams(
WindowManager.LayoutParams.WRAP_CONTENT,
WindowManager.LayoutParams.WRAP_CONTENT,
WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
PixelFormat.TRANSLUCENT
).apply {
gravity = Gravity.TOP or Gravity.END
x = 32
y = 220
}
var initX = 0
var initY = 0
var touchX = 0f
var touchY = 0f
container.setOnTouchListener { _, event ->
when (event.action) {
MotionEvent.ACTION_DOWN -> {
initX = params.x
initY = params.y
touchX = event.rawX
touchY = event.rawY
true
}
MotionEvent.ACTION_MOVE -> {
params.x = initX - (event.rawX - touchX).toInt()
params.y = initY + (event.rawY - touchY).toInt()
runCatching { wm.updateViewLayout(container, params) }
true
}
else -> false
}
}
runCatching {
wm.addView(container, params)
floatingBarView = container
floatingTextView = tv
}
}
floatingTextView?.text = labelText
}
private fun removeFloatingBar() {
floatingBarView?.let { v -> runCatching { windowManager?.removeView(v) } }
floatingBarView = null
floatingTextView = null
}
/**
* Option B – Gentle Interruption:
* Non-blocking, dismissible break prompt offering "Take a Break" and "Continue Scrolling".
*/
private fun showGentleInterruptionOverlay(stats: DailyScrollStats) {
if (!Settings.canDrawOverlays(this) || interruptionOverlayView != null) return
val wm = windowManager ?: return
val mood = ScrollSenseRepository.evaluateMood(stats.totalVideos, config.moodThresholds)
val cardBg = GradientDrawable().apply {
setColor(0xF50D0D0D.toInt())
cornerRadius = 36f
setStroke(3, 0xFFFBBD05.toInt())
}
val card = LinearLayout(this).apply {
orientation = LinearLayout.VERTICAL
gravity = Gravity.CENTER_HORIZONTAL
background = cardBg
setPadding(44, 40, 44, 40)
}
val emojiTv = TextView(this).apply {
text = mood.emoji
textSize = 36f
gravity = Gravity.CENTER
}
val titleTv = TextView(this).apply {
text = "You have reached your daily scrolling limit (${stats.totalVideos} videos)."
setTextColor(0xFFFFFFFF.toInt())
textSize = 16f
typeface = Typeface.DEFAULT_BOLD
gravity = Gravity.CENTER
setPadding(0, 12, 0, 8)
}
val bodyTv = TextView(this).apply {
text = "Take a moment away from the screen. A short break can help you reset."
setTextColor(0xFFA3A3A3.toInt())
textSize = 13f
gravity = Gravity.CENTER
setPadding(0, 0, 0, 24)
}
val takeBreakBtn = Button(this).apply {
text = "Take a Break"
setBackgroundColor(0xFFFBBD05.toInt())
setTextColor(0xFF000000.toInt())
typeface = Typeface.DEFAULT_BOLD
setOnClickListener {
dismissInterruptionOverlay()
performGlobalAction(GLOBAL_ACTION_HOME)
}
}
val continueBtn = Button(this).apply {
text = "Continue Scrolling (Snooze ${config.snoozeMinutes}m)"
setBackgroundColor(0xFF181818.toInt())
setTextColor(0xFFFFFFFF.toInt())
setOnClickListener {
val snoozeUntil = System.currentTimeMillis() + (config.snoozeMinutes * 60_000L)
serviceScope.launch {
repository.updateConfig { it.copy(snoozedUntilMillis = snoozeUntil) }
}
dismissInterruptionOverlay()
}
}
card.addView(emojiTv)
card.addView(titleTv)
card.addView(bodyTv)
card.addView(takeBreakBtn)
card.addView(continueBtn)
val params = WindowManager.LayoutParams(
WindowManager.LayoutParams.MATCH_PARENT,
WindowManager.LayoutParams.WRAP_CONTENT,
WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
PixelFormat.TRANSLUCENT
).apply {
gravity = Gravity.CENTER
horizontalMargin = 0.06f
}
runCatching {
wm.addView(card, params)
interruptionOverlayView = card
}
}
private fun dismissInterruptionOverlay() {
interruptionOverlayView?.let { v -> runCatching { windowManager?.removeView(v) } }
interruptionOverlayView = null
}
override fun onInterrupt() {
endActiveSession()
removeFloatingBar()
dismissInterruptionOverlay()
}
override fun onDestroy() {
_isServiceConnected.value = false
serviceScope.cancel()
removeFloatingBar()
dismissInterruptionOverlay()
super.onDestroy()
}
}