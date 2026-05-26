package com.kiril.voiceconcierge.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Rect
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.abs

class TelegramComposeAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val processPendingComposeRunnable = Runnable { processPendingCompose() }

    override fun onServiceConnected() {
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            packageNames = arrayOf(TELEGRAM_PACKAGE)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName?.toString().orEmpty()
        if (packageName != TELEGRAM_PACKAGE) return
        handler.removeCallbacks(processPendingComposeRunnable)
        handler.postDelayed(processPendingComposeRunnable, 220)
    }

    override fun onInterrupt() = Unit

    private fun processPendingCompose() {
        val pending = PendingTelegramComposeStore.getPending(this) ?: return
        if (pending.isExpired()) {
            PendingTelegramComposeStore.clear(this)
            return
        }

        val root = rootInActiveWindow ?: return

        if (pending.stage == PendingStage.SendClicked) {
            val input = findBestInputNode(root)
            val currentText = input?.text?.toString().orEmpty().trim()
            if (normalize(currentText) != normalize(pending.message)) {
                PendingTelegramComposeStore.clear(this)
                return
            }

            if (clickSend(root)) {
                handler.removeCallbacks(processPendingComposeRunnable)
                handler.postDelayed(processPendingComposeRunnable, 700)
            } else {
                handler.removeCallbacks(processPendingComposeRunnable)
                handler.postDelayed(processPendingComposeRunnable, 350)
            }
            return
        }

        val messageEntered = ensureMessageEntered(root, pending.message)
        if (!messageEntered) return

        if (pending.stage != PendingStage.TextSet) {
            PendingTelegramComposeStore.updateStage(this, PendingStage.TextSet)
            handler.removeCallbacks(processPendingComposeRunnable)
            handler.postDelayed(processPendingComposeRunnable, 650)
            return
        }

        if (clickSend(root)) {
            PendingTelegramComposeStore.updateStage(this, PendingStage.SendClicked)
            handler.removeCallbacks(processPendingComposeRunnable)
            handler.postDelayed(processPendingComposeRunnable, 700)
        } else {
            handler.removeCallbacks(processPendingComposeRunnable)
            handler.postDelayed(processPendingComposeRunnable, 350)
        }
    }

    private fun ensureMessageEntered(root: AccessibilityNodeInfo, message: String): Boolean {
        val input = findBestInputNode(root) ?: return false
        val currentText = input.text?.toString().orEmpty().trim()
        if (normalize(currentText) == normalize(message)) return true

        input.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val arguments = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                message
            )
        }
        return input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    private fun clickSend(root: AccessibilityNodeInfo): Boolean {
        val input = findBestInputNode(root) ?: return false
        val inputBounds = Rect().also { input.getBoundsInScreen(it) }
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, candidates)
        logNearbyCandidates(inputBounds, candidates)

        val byId = candidates.firstOrNull { node ->
            node.isVisibleToUser &&
                node.isEnabled &&
                node.viewIdResourceName?.contains("send", ignoreCase = true) == true
        }
        if (byId != null && clickSendCandidate(byId)) return true

        val byLabel = candidates
            .filter { it.isVisibleToUser && it.isEnabled && !it.isEditable }
            .mapNotNull { node ->
                val normalized = normalize(node.accessibleText())
                if (SEND_KEYWORDS.none { normalized.contains(it) }) return@mapNotNull null
                if (BLOCKED_SEND_CANDIDATE_WORDS.any { normalized.contains(it) }) return@mapNotNull null

                val bounds = Rect().also { node.getBoundsInScreen(it) }
                if (!bounds.isValid()) return@mapNotNull null

                val compactButton = bounds.width() <= inputBounds.height() * 3 &&
                    bounds.height() <= inputBounds.height() * 3
                val horizontallyNearSendArea = bounds.centerX() >= inputBounds.centerX()
                val verticallyClose = abs(bounds.centerY() - inputBounds.centerY()) <= inputBounds.height()
                if (!compactButton || !horizontallyNearSendArea || !verticallyClose) return@mapNotNull null

                val score = abs(bounds.centerY() - inputBounds.centerY()) - bounds.left
                node to score
            }
            .sortedBy { it.second }
            .map { it.first }
            .firstOrNull()
        if (byLabel != null && clickSendCandidate(byLabel)) return true

        val byPosition = candidates
            .filter { node ->
                node.isVisibleToUser &&
                    node.isEnabled &&
                    !node.isEditable &&
                    node.className?.toString()?.contains("EditText") != true &&
                    !looksLikeAttachmentButton(node)
            }
            .mapNotNull { node ->
                val bounds = Rect().also { node.getBoundsInScreen(it) }
                if (!bounds.isValid()) return@mapNotNull null
                val horizontallyAligned = bounds.left >= inputBounds.right
                val verticallyClose = abs(bounds.centerY() - inputBounds.centerY()) <= inputBounds.height()
                val compactButton = bounds.width() <= inputBounds.height() * 3 && bounds.height() <= inputBounds.height() * 3
                if (!horizontallyAligned || !verticallyClose || !compactButton) return@mapNotNull null
                val score = abs(bounds.centerY() - inputBounds.centerY()) - bounds.left
                node to score
            }
            .sortedBy { it.second }
            .map { it.first }
            .firstOrNull()

        return byPosition?.let { clickSendCandidate(it) } == true
    }


    private fun logNearbyCandidates(
        inputBounds: Rect,
        candidates: List<AccessibilityNodeInfo>
    ) {
        candidates
            .filter { it.isVisibleToUser && it.isEnabled }
            .mapNotNull { node ->
                val bounds = Rect().also { node.getBoundsInScreen(it) }
                if (!bounds.isValid()) return@mapNotNull null
                val nearInput = bounds.left >= inputBounds.left &&
                    abs(bounds.centerY() - inputBounds.centerY()) <= inputBounds.height() * 2
                if (!nearInput) return@mapNotNull null
                node to bounds
            }
            .take(20)
            .forEach { (node, bounds) ->
                Log.d(
                    LOG_TAG,
                    "candidate class=${node.className} id=${node.viewIdResourceName} " +
                        "text=${node.text} desc=${node.contentDescription} " +
                        "clickable=${node.isClickable} editable=${node.isEditable} bounds=$bounds"
                )
            }
    }

    private fun looksLikeAttachmentButton(node: AccessibilityNodeInfo): Boolean {
        val normalized = normalize(node.accessibleText())
        if (BLOCKED_SEND_CANDIDATE_WORDS.any { normalized.contains(it) }) return true
        val id = node.viewIdResourceName.orEmpty().lowercase()
        return BLOCKED_SEND_CANDIDATE_WORDS.any { id.contains(it) } ||
            id.contains("attach") ||
            id.contains("emoji") ||
            id.contains("media") ||
            id.contains("photo")
    }

    private fun AccessibilityNodeInfo.accessibleText(): String {
        return buildString {
            append(text?.toString().orEmpty())
            append(' ')
            append(contentDescription?.toString().orEmpty())
            append(' ')
            append(viewIdResourceName.orEmpty())
        }
    }

    private fun clickSendCandidate(node: AccessibilityNodeInfo): Boolean {
        return clickSendHotspotByGesture(node) || clickNodeOrAncestor(node)
    }

    private fun clickNodeOrAncestor(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            current = current.parent
        }
        return false
    }

    private fun clickSendHotspotByGesture(node: AccessibilityNodeInfo): Boolean {
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        if (!bounds.isValid()) return false

        val rightInset = (bounds.width() / 5).coerceIn(32, 88)
        val x = bounds.right - rightInset
        val y = bounds.centerY()
        val clickPath = Path().apply {
            moveTo(x.toFloat(), y.toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(clickPath, 0L, 90L))
            .build()
        val accepted = dispatchGesture(gesture, null, null)
        Log.d(LOG_TAG, "send hotspot gesture accepted=$accepted point=($x,$y) bounds=$bounds")
        return accepted
    }

    private fun clickByGesture(node: AccessibilityNodeInfo): Boolean {
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        if (!bounds.isValid()) return false
        val clickPath = Path().apply {
            moveTo(bounds.centerX().toFloat(), bounds.centerY().toFloat())
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(clickPath, 0L, 80L))
            .build()
        val accepted = dispatchGesture(gesture, null, null)
        Log.d(LOG_TAG, "send gesture accepted=$accepted bounds=$bounds")
        return accepted
    }

    private fun findBestInputNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        collectNodes(root, nodes)
        return nodes
            .filter { node ->
                node.isVisibleToUser &&
                    node.isEnabled &&
                    (node.isEditable || node.className?.toString()?.contains("EditText") == true)
            }
            .maxByOrNull { node ->
                val bounds = Rect().also { node.getBoundsInScreen(it) }
                bounds.top
            }
    }

    private fun collectNodes(node: AccessibilityNodeInfo?, result: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        result += node
        for (index in 0 until node.childCount) {
            collectNodes(node.getChild(index), result)
        }
    }

    private fun normalize(value: String): String {
        return value
            .lowercase()
            .replace('\u0451', '\u0435')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun Rect.isValid(): Boolean = width() > 0 && height() > 0

    companion object {
        private const val LOG_TAG = "TelegramComposeAccessibilityService"
        private const val TELEGRAM_PACKAGE = "org.telegram.messenger"
        private val SEND_KEYWORDS = listOf("send", "\u043e\u0442\u043f\u0440\u0430\u0432", "\u043f\u043e\u0441\u043b\u0430\u0442\u044c")
        private val BLOCKED_SEND_CANDIDATE_WORDS = listOf(
            "attach",
            "attachment",
            "emoji",
            "media",
            "photo",
            "camera",
            "\u0432\u043b\u043e\u0436",
            "\u043f\u0440\u0438\u043a\u0440\u0435\u043f",
            "\u044d\u043c\u043e\u0434\u0437\u0438",
            "\u043a\u0430\u043c\u0435\u0440"
        )

        fun queueCompose(context: Context, username: String, message: String) {
            PendingTelegramComposeStore.save(
                context = context,
                username = username.trim().removePrefix("@"),
                message = message
            )
        }
    }
}

private data class PendingTelegramCompose(
    val username: String,
    val message: String,
    val createdAtMillis: Long,
    val stage: PendingStage
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean {
        return now - createdAtMillis > 30_000L
    }
}

private enum class PendingStage {
    Pending,
    TextSet,
    SendClicked
}

private object PendingTelegramComposeStore {
    private const val PREFS_NAME = "telegram_compose_accessibility"
    private const val KEY_USERNAME = "username"
    private const val KEY_MESSAGE = "message"
    private const val KEY_CREATED_AT = "created_at"
    private const val KEY_STAGE = "stage"

    fun save(context: Context, username: String, message: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_MESSAGE, message)
            .putLong(KEY_CREATED_AT, System.currentTimeMillis())
            .putString(KEY_STAGE, PendingStage.Pending.name)
            .apply()
    }

    fun getPending(context: Context): PendingTelegramCompose? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val username = prefs.getString(KEY_USERNAME, null).orEmpty()
        val message = prefs.getString(KEY_MESSAGE, null).orEmpty()
        val createdAt = prefs.getLong(KEY_CREATED_AT, 0L)
        val stageName = prefs.getString(KEY_STAGE, PendingStage.Pending.name).orEmpty()
        if (username.isBlank() || message.isBlank() || createdAt == 0L) return null
        val stage = runCatching { PendingStage.valueOf(stageName) }.getOrDefault(PendingStage.Pending)
        return PendingTelegramCompose(
            username = username,
            message = message,
            createdAtMillis = createdAt,
            stage = stage
        )
    }

    fun updateStage(context: Context, stage: PendingStage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STAGE, stage.name)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
