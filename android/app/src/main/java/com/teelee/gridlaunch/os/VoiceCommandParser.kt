package com.teelee.gridlaunch.os

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import kotlinx.coroutines.delay

data class VoiceCommandResult(
    val ok: Boolean,
    val summary: String,
    val spokenReply: String? = null
)

data class PendingNumberChoice(
    val contact: ResolvedContact,
    val speakerphone: Boolean
)

/**
 * Ultra-lightweight local voice command parser & async step executor for Nokia 2.4 (3 GB RAM).
 * Zero cloud calls, zero heavy on-device LLM weights.
 */
object VoiceCommandParser {

    val SEND_BUTTON_SYNONYMS = listOf("send", "post", "submit", "send message", "reply", "done")
    val COMMENT_SYNONYMS = listOf("comments", "comment", "add a comment", "write a comment", "comment section", "reply")
    val SEARCH_SYNONYMS = listOf("search", "find", "look up", "search bar")
    val MESSAGE_BOX_SYNONYMS = listOf("type a message", "write a message", "message", "add a comment", "write a comment", "chat", "text")
    private val DM_OR_SEARCH_SYNONYMS = listOf("search", "new message", "direct", "messages", "chats", "dm", "compose")

    private val UI_SECTION_KEYWORDS = setOf(
        "comment", "comments", "comment section", "reply", "replies", "description",
        "search", "search bar", "menu", "share", "like", "subscribe", "follow",
        "dm", "inbox", "profile", "send", "post", "submit", "filter", "more", "options"
    )

    private val KNOWN_COMMAND_START_VERBS = listOf(
        "open ", "go to ", "take me to ", "launch ", "start ", "switch to ",
        "show me ", "pull up ", "enter ", "type ", "write ", "dictate ",
        "enter text ", "input ", "tap ", "click ", "press ", "hit ", "select ",
        "scroll ", "call ", "dial ", "ring ", "phone ", "send ", "message ",
        "text ", "whatsapp ", "search ", "turn ", "set ", "read ", "play",
        "pause", "back", "go back", "home", "go home", "recents", "like", "comment"
    )

    /**
     * Splits compound voice instructions on "and then", "then", and contextual "and"
     * without breaking dictation strings or phrases like "Do Not Disturb".
     */
    fun splitChainedCommands(rawSpeech: String): List<String> {
        val prepped = rawSpeech.trim()
            .replace(Regex(",\\s*and\\s+then\\s+", RegexOption.IGNORE_CASE), " and then ")
            .replace(Regex(",\\s*then\\s+", RegexOption.IGNORE_CASE), " then ")
        if (prepped.isBlank()) return emptyList()

        val firstPass = prepped.split(Regex("\\s+(?:and\\s+then|then)\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val finalSteps = ArrayList<String>(firstPass.size + 2)
        for (chunk in firstPass) {
            splitOnContextualAnd(chunk, finalSteps)
        }
        return finalSteps
    }

    private fun splitOnContextualAnd(chunk: String, out: MutableList<String>) {
        var remaining = chunk.trim()
        while (remaining.isNotBlank()) {
            val lower = remaining.lowercase()
            // Protect phrases that contain "and" inside dictation or fixed idioms
            if (lower.startsWith("type ") || lower.startsWith("write ") ||
                lower.startsWith("dictate ") || lower.startsWith("enter text ") ||
                lower.startsWith("input ") || lower.contains(" saying ") ||
                lower.contains(" that says ")
            ) {
                out += remaining
                return
            }

            val andMatch = Regex("\\s+and\\s+", RegexOption.IGNORE_CASE).find(remaining)
            if (andMatch == null) {
                out += remaining
                return
            }
            val left = remaining.substring(0, andMatch.range.first).trim()
            val right = remaining.substring(andMatch.range.last + 1).trim()
            val rightNorm = FuzzyStringMatcher.normalizeSpeech(right)
            val rightLooksLikeCommand = KNOWN_COMMAND_START_VERBS.any { verb ->
                rightNorm.startsWith(verb) || rightNorm == verb.trim()
            }
            if (left.isNotBlank() && rightLooksLikeCommand) {
                out += left
                remaining = right
            } else {
                out += remaining
                return
            }
        }
    }

    suspend fun executeSingleStep(
        context: Context,
        rawStep: String,
        controlPanelManager: ControlPanelManager,
        stepLabelPrefix: String,
        pendingNumberChoice: PendingNumberChoice?,
        onSetPendingNumberChoice: (PendingNumberChoice?) -> Unit,
        awaitSendConfirmation: suspend (summaryTitle: String, summaryDetail: String) -> Boolean
    ): VoiceCommandResult {
        val raw = rawStep.trim()
        val norm = FuzzyStringMatcher.normalizeSpeech(raw)
        if (norm.isBlank()) return VoiceCommandResult(false, "Didn't catch anything")

        // Security rule: never bypass Android lock screen PIN or invoke DeviceAdmin
        if (norm.contains("bypass lock") ||
            norm.contains("bypass pin") ||
            norm.contains("crack pin") ||
            (norm.contains("unlock") && norm.contains("pin"))
        ) {
            return VoiceCommandResult(
                ok = false,
                summary = "Blocked: cannot bypass Android lock screen",
                spokenReply = "For security, I cannot bypass the lock screen PIN."
            )
        }

        // 0. Resolve pending multi-number contact disambiguation if active
        if (pendingNumberChoice != null) {
            val picked = matchPendingNumberSelection(norm, pendingNumberChoice.contact)
            if (picked != null) {
                onSetPendingNumberChoice(null)
                val ok = ContactsVoiceResolver.placeCall(context, picked.number, pendingNumberChoice.speakerphone)
                return if (ok) {
                    VoiceCommandResult(
                        ok = true,
                        summary = "${stepLabelPrefix}Calling ${pendingNumberChoice.contact.displayName} (${picked.typeLabel})",
                        spokenReply = "Calling ${pendingNumberChoice.contact.displayName}"
                    )
                } else {
                    VoiceCommandResult(false, "Unable to place call")
                }
            }
            onSetPendingNumberChoice(null)
        }

        // 1. Read notifications aloud
        if (norm.contains("read") && (norm.contains("notification") || norm.contains("notifications") || norm.contains("messages"))) {
            return readRecentNotifications(context)
        }

        // 2. Smart Calling ("call Mom", "call Adeola on speaker", "dial +234...")
        extractCallTarget(norm)?.let { callReq ->
            return handleVoiceCall(
                context = context,
                targetRaw = callReq.target,
                typeHint = callReq.typeHint,
                speakerphone = callReq.speakerphone,
                stepLabelPrefix = stepLabelPrefix,
                onSetPendingNumberChoice = onSetPendingNumberChoice
            )
        }

        // 3. 3-Tier Smart Messaging ("send whatsapp to John saying hi", "text Mom I am outside", "message Sara on Instagram saying hello")
        extractMessageRequest(raw, norm)?.let { msgReq ->
            return handleSmartMessaging(
                context = context,
                req = msgReq,
                stepLabelPrefix = stepLabelPrefix,
                awaitSendConfirmation = awaitSendConfirmation
            )
        }

        // 4. Dictate / type text into focused input field (auto-tapping comment/message box if unfocused)
        val typePrefixes = listOf("type ", "write ", "dictate ", "enter text ", "input ")
        for (prefix in typePrefixes) {
            if (norm.startsWith(prefix)) {
                val payload = extractOriginalPayloadAfterPrefix(raw, prefix)
                if (payload.isBlank()) {
                    return VoiceCommandResult(false, "Say what you want to type")
                }
                if (!GridLockAccessibilityService.isEnabled()) {
                    return VoiceCommandResult(false, "Enable Accessibility Service to type text")
                }
                val typed = typeWithAutoFocus(payload)
                return if (typed) {
                    VoiceCommandResult(true, "${stepLabelPrefix}Typed \"$payload\"")
                } else {
                    VoiceCommandResult(false, "No text input field found on screen")
                }
            }
        }

        // 5. Search helper ("search for funny cats", "search funny cats")
        val searchPrefixes = listOf("search for ", "search ", "look up ")
        for (prefix in searchPrefixes) {
            if (norm.startsWith(prefix) && norm != "search") {
                val query = extractOriginalPayloadAfterPrefix(raw, prefix)
                if (query.isNotBlank()) {
                    if (!GridLockAccessibilityService.isEnabled()) {
                        return VoiceCommandResult(false, "Enable Accessibility Service to search")
                    }
                    if (!GridLockAccessibilityService.hasFocusedOrVisibleEditableField()) {
                        GridLockAccessibilityService.clickNodeByQueries(SEARCH_SYNONYMS)
                        delay(550L)
                    }
                    val typed = GridLockAccessibilityService.typeTextIntoFocusedField(query)
                    if (typed) {
                        delay(350L)
                        GridLockAccessibilityService.clickNodeByQueries(listOf("search", "go", "enter", "submit"))
                        return VoiceCommandResult(true, "${stepLabelPrefix}Searched \"$query\"")
                    }
                    return VoiceCommandResult(false, "Could not find search box")
                }
            }
        }

        // 6. Click / tap visible button or screen section
        val tapPrefixes = listOf("tap ", "click ", "press ", "hit ", "select ")
        for (prefix in tapPrefixes) {
            if (norm.startsWith(prefix)) {
                val target = FuzzyStringMatcher.stripLeadingArticles(
                    norm.substring(prefix.length)
                        .removePrefix("on ")
                        .removePrefix("the ")
                        .removeSuffix(" button")
                        .removeSuffix(" icon")
                        .trim()
                )
                if (target.isBlank()) {
                    return VoiceCommandResult(false, "Say the button name to tap")
                }
                if (!GridLockAccessibilityService.isEnabled()) {
                    return VoiceCommandResult(false, "Enable Accessibility Service to tap \"$target\"")
                }
                val queries = expandUiSynonyms(target)
                val clicked = GridLockAccessibilityService.clickNodeByQueries(queries)
                return if (clicked) {
                    VoiceCommandResult(true, "${stepLabelPrefix}Tapped \"$target\"")
                } else {
                    VoiceCommandResult(false, "Could not find \"$target\" on screen")
                }
            }
        }

        // Quick shorthand actions ("comment", "like", "send", "post")
        if (norm == "like" || norm == "like video" || norm == "like post") {
            return runAccessibilityAction("${stepLabelPrefix}Liked") {
                GridLockAccessibilityService.clickNodeByQueries(listOf("like", "heart", "love", "thumbs up"))
            }
        }
        if (norm == "send" || norm == "send it" || norm == "post" || norm == "submit") {
            return runAccessibilityAction("${stepLabelPrefix}Pressed Send") {
                GridLockAccessibilityService.clickNodeByQueries(SEND_BUTTON_SYNONYMS)
            }
        }

        // 7. Accessibility Scrolling & Global Navigation
        when {
            norm == "scroll down" || norm == "scroll forward" || norm == "next page" || norm == "swipe down" -> {
                return runAccessibilityAction("${stepLabelPrefix}Scrolled down") {
                    GridLockAccessibilityService.scrollScreen(forward = true)
                }
            }
            norm == "scroll up" || norm == "scroll back" || norm == "scroll backward" || norm == "previous page" || norm == "swipe up" -> {
                return runAccessibilityAction("${stepLabelPrefix}Scrolled up") {
                    GridLockAccessibilityService.scrollScreen(forward = false)
                }
            }
            norm == "back" || norm == "go back" || norm == "navigate back" -> {
                return runAccessibilityAction("${stepLabelPrefix}Went Back") {
                    GridLockAccessibilityService.performBack()
                }
            }
            norm == "home" || norm == "go home" || norm == "home screen" || norm == "take me home" -> {
                return runAccessibilityAction("${stepLabelPrefix}Returned Home") {
                    GridLockAccessibilityService.performHome()
                }
            }
            norm == "recents" || norm == "recent apps" || norm == "show recents" || norm == "app switcher" -> {
                return runAccessibilityAction("${stepLabelPrefix}Opened Recents") {
                    GridLockAccessibilityService.performRecents()
                }
            }
            norm.contains("open notification") || norm.contains("show notification") || norm.contains("pull down notification") -> {
                return runAccessibilityAction("${stepLabelPrefix}Opened Notifications") {
                    GridLockAccessibilityService.openSystemNotificationShade()
                }
            }
            norm.contains("quick settings") -> {
                return runAccessibilityAction("${stepLabelPrefix}Opened Quick Settings") {
                    GridLockAccessibilityService.openQuickSettings()
                }
            }
            norm.contains("screenshot") -> {
                return runAccessibilityAction("${stepLabelPrefix}Took screenshot") {
                    GridLockAccessibilityService.takeScreenshotNow()
                }
            }
        }

        // 8. Alarms & Timers
        if (norm.contains("timer")) {
            return handleTimerCommand(context, norm, stepLabelPrefix)
        }
        if (norm.contains("alarm") || norm.startsWith("wake me")) {
            return handleAlarmCommand(context, norm, stepLabelPrefix)
        }

        // 9. Flashlight
        if (norm.contains("flashlight") || norm.contains("torch")) {
            val enable = when {
                norm.contains("off") -> false
                norm.contains("on") -> true
                else -> !controlPanelManager.readCurrentState().flashlightOn
            }
            val result = controlPanelManager.setFlashlightEnabled(enable)
            return result.fold(
                onSuccess = {
                    val stateLabel = if (enable) "on" else "off"
                    VoiceCommandResult(true, "${stepLabelPrefix}Flashlight turned $stateLabel", "Flashlight $stateLabel")
                },
                onFailure = { err ->
                    VoiceCommandResult(false, err.message ?: "Flashlight unavailable")
                }
            )
        }

        // 10. Brightness
        if (norm.contains("brightness") || norm == "brighter" || norm == "dimmer" || norm == "dim screen") {
            return handleBrightnessCommand(norm, controlPanelManager, stepLabelPrefix)
        }

        // 11. Volume
        if (norm.contains("volume") || norm == "louder" || norm == "quieter" || norm == "mute" || norm == "mute media") {
            return handleVolumeCommand(norm, controlPanelManager, stepLabelPrefix)
        }

        // 12. Sound / Vibrate / Silent / DND
        if (norm.contains("do not disturb") || norm.contains("dnd")) {
            if (!controlPanelManager.hasNotificationPolicyAccess()) {
                return VoiceCommandResult(false, "Grant Do Not Disturb access in Checklist")
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val enable = when {
                norm.contains("off") || norm.contains("disable") -> false
                norm.contains("on") || norm.contains("enable") -> true
                else -> nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
            }
            val filter = if (enable) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            nm.setInterruptionFilter(filter)
            val label = if (enable) "Do Not Disturb on" else "Do Not Disturb off"
            return VoiceCommandResult(true, "$stepLabelPrefix$label", label)
        }

        if (norm.contains("silent mode") || norm == "silent" || norm.contains("vibrate mode") ||
            norm == "vibrate" || norm.contains("ring mode") || norm.contains("normal mode") || norm == "sound on"
        ) {
            if (!controlPanelManager.hasNotificationPolicyAccess()) {
                return VoiceCommandResult(false, "Grant Do Not Disturb access to switch sound mode")
            }
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val targetMode = when {
                norm.contains("silent") -> AudioManager.RINGER_MODE_SILENT
                norm.contains("vibrate") -> AudioManager.RINGER_MODE_VIBRATE
                else -> AudioManager.RINGER_MODE_NORMAL
            }
            val label = when (targetMode) {
                AudioManager.RINGER_MODE_SILENT -> "Silent mode"
                AudioManager.RINGER_MODE_VIBRATE -> "Vibrate mode"
                else -> "Ring mode"
            }
            return runCatching {
                audio.ringerMode = targetMode
                VoiceCommandResult(true, "${stepLabelPrefix}Switched to $label", label)
            }.getOrElse {
                VoiceCommandResult(false, "Could not change sound mode")
            }
        }

        // 13. Media controls
        when {
            norm == "play" || norm == "pause" || norm == "play music" || norm == "pause music" -> {
                controlPanelManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                return VoiceCommandResult(true, "${stepLabelPrefix}Toggled media playback")
            }
            norm == "next song" || norm == "next track" || norm == "skip song" || norm == "skip track" -> {
                controlPanelManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                return VoiceCommandResult(true, "${stepLabelPrefix}Skipped to next track")
            }
            norm == "previous song" || norm == "previous track" -> {
                controlPanelManager.dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                return VoiceCommandResult(true, "${stepLabelPrefix}Previous track")
            }
        }

        // 14. Connectivity shortcuts
        when {
            norm.contains("wifi settings") || norm == "open wifi" || norm == "wifi" -> {
                controlPanelManager.openInternetPanel()
                return VoiceCommandResult(true, "${stepLabelPrefix}Opened Internet panel")
            }
            norm.contains("bluetooth settings") || norm == "open bluetooth" -> {
                controlPanelManager.openSystemSetting(Settings.ACTION_BLUETOOTH_SETTINGS)
                return VoiceCommandResult(true, "${stepLabelPrefix}Opened Bluetooth settings")
            }
        }

        // 15. Natural App Opening OR UI Navigation ("open WhatsApp", "go to the comment section", "pull up YouTube")
        val openVerbs = listOf(
            "open ", "go to ", "take me to ", "launch ", "start ",
            "switch to ", "show me ", "pull up ", "enter "
        )
        for (verb in openVerbs) {
            if (norm.startsWith(verb)) {
                val target = FuzzyStringMatcher.stripLeadingArticles(norm.substring(verb.length).trim())
                if (target.isBlank()) break

                val looksLikeUiSection = UI_SECTION_KEYWORDS.any { kw ->
                    target == kw || target.contains(kw)
                }
                if (looksLikeUiSection && GridLockAccessibilityService.isEnabled()) {
                    if (GridLockAccessibilityService.clickNodeByQueries(expandUiSynonyms(target))) {
                        return VoiceCommandResult(true, "${stepLabelPrefix}Opened \"$target\"")
                    }
                }

                val appMatch = findBestInstalledApp(context, target)
                if (appMatch != null && (appMatch.third <= 18 || !looksLikeUiSection)) {
                    return launchMatchedComponent(context, appMatch.first, appMatch.second, stepLabelPrefix)
                }

                if (GridLockAccessibilityService.isEnabled() &&
                    GridLockAccessibilityService.clickNodeByQueries(expandUiSynonyms(target))
                ) {
                    return VoiceCommandResult(true, "${stepLabelPrefix}Opened \"$target\"")
                }
                return VoiceCommandResult(false, "No app or screen item matching \"$target\"")
            }
        }

        // Fallback: direct app name (e.g. "Calculator", "WhatsApp") or direct screen click
        val directApp = findBestInstalledApp(context, norm)
        if (directApp != null && directApp.third <= 18) {
            return launchMatchedComponent(context, directApp.first, directApp.second, stepLabelPrefix)
        }
        if (GridLockAccessibilityService.isEnabled() &&
            GridLockAccessibilityService.clickNodeByQueries(expandUiSynonyms(norm))
        ) {
            return VoiceCommandResult(true, "${stepLabelPrefix}Tapped \"$norm\"")
        }

        return VoiceCommandResult(false, "Unknown command: \"$raw\"")
    }

    private suspend fun typeWithAutoFocus(payload: String): Boolean {
        if (!GridLockAccessibilityService.hasFocusedOrVisibleEditableField()) {
            GridLockAccessibilityService.clickNodeByQueries(MESSAGE_BOX_SYNONYMS)
            delay(480L)
        }
        return GridLockAccessibilityService.typeTextIntoFocusedField(payload)
    }

    private fun expandUiSynonyms(target: String): List<String> {
        val clean = FuzzyStringMatcher.stripLeadingArticles(FuzzyStringMatcher.normalizeSpeech(target))
        return when {
            clean.contains("comment") -> COMMENT_SYNONYMS + clean
            clean == "send" || clean == "post" || clean == "submit" -> SEND_BUTTON_SYNONYMS + clean
            clean.contains("search") -> SEARCH_SYNONYMS + clean
            clean.contains("like") || clean.contains("heart") -> listOf("like", "heart", "love", "thumbs up", clean)
            else -> listOf(clean)
        }.distinct()
    }

    private fun extractOriginalPayloadAfterPrefix(raw: String, normalizedPrefix: String): String {
        val prefixWordCount = normalizedPrefix.trim().split(" ").size
        val tokens = raw.trim().split(Regex("\\s+"))
        // Skip leading filler words if present before the command verb
        val fillerSet = setOf("please", "can", "you", "could", "would", "kindly", "um", "uh", "actually", "for", "me")
        var idx = 0
        while (idx < tokens.size && tokens[idx].lowercase().replace(Regex("[^a-z]"), "") in fillerSet) {
            idx++
        }
        val afterIdx = (idx + prefixWordCount).coerceAtMost(tokens.size)
        return tokens.drop(afterIdx).joinToString(" ").trim()
    }

    // ---- Calling Parser & Executor ----

    private data class CallRequest(
        val target: String,
        val typeHint: String?,
        val speakerphone: Boolean
    )

    private fun extractCallTarget(norm: String): CallRequest? {
        val prefixes = listOf(
            "make a phone call to ", "make a call to ", "call ", "dial ", "ring ", "phone "
        )
        val matchedPrefix = prefixes.firstOrNull { norm.startsWith(it) } ?: return null
        var rest = norm.substring(matchedPrefix.length).trim()
        var speaker = false
        val speakerPhrases = listOf("on speakerphone", "on speaker", "speakerphone", "with speaker")
        for (sp in speakerPhrases) {
            if (rest.contains(sp)) {
                speaker = true
                rest = rest.replace(sp, "").trim()
            }
        }
        var typeHint: String? = null
        listOf("home", "work", "mobile", "cell").forEach { hint ->
            if (rest.endsWith(" $hint") || rest.endsWith(" $hint number")) {
                typeHint = if (hint == "cell") "mobile" else hint
                rest = rest.removeSuffix(" number").removeSuffix(" $hint").trim()
            }
        }
        rest = FuzzyStringMatcher.stripLeadingArticles(rest)
        if (rest.isBlank()) return null
        return CallRequest(target = rest, typeHint = typeHint, speakerphone = speaker)
    }

    private fun handleVoiceCall(
        context: Context,
        targetRaw: String,
        typeHint: String?,
        speakerphone: Boolean,
        stepLabelPrefix: String,
        onSetPendingNumberChoice: (PendingNumberChoice?) -> Unit
    ): VoiceCommandResult {
        if (ContactsVoiceResolver.looksLikePhoneNumber(targetRaw)) {
            val ok = ContactsVoiceResolver.placeCall(context, targetRaw, speakerphone)
            return if (ok) {
                VoiceCommandResult(true, "${stepLabelPrefix}Calling $targetRaw", "Calling $targetRaw")
            } else {
                VoiceCommandResult(false, "Unable to place call to $targetRaw")
            }
        }

        return when (val lookup = ContactsVoiceResolver.findBestContact(context, targetRaw)) {
            is ContactLookupResult.PermissionMissing ->
                VoiceCommandResult(false, "Grant Contacts & Phone permission in Checklist")
            is ContactLookupResult.NotFound ->
                VoiceCommandResult(false, "No contact matching \"$targetRaw\"")
            is ContactLookupResult.Matched -> {
                val contact = lookup.contact
                val hinted = if (typeHint != null) {
                    contact.numbers.firstOrNull { it.typeLabel.equals(typeHint, ignoreCase = true) }
                } else null

                if (hinted != null || contact.numbers.size == 1 || contact.numbers.any { it.isPrimary }) {
                    val chosen = hinted ?: contact.primaryOrBestNumber
                    val ok = ContactsVoiceResolver.placeCall(context, chosen.number, speakerphone)
                    if (ok) {
                        val spLabel = if (speakerphone) " on speaker" else ""
                        VoiceCommandResult(
                            ok = true,
                            summary = "${stepLabelPrefix}Calling ${contact.displayName}$spLabel",
                            spokenReply = "Calling ${contact.displayName}"
                        )
                    } else {
                        VoiceCommandResult(false, "Unable to call ${contact.displayName}")
                    }
                } else {
                    onSetPendingNumberChoice(PendingNumberChoice(contact, speakerphone))
                    val opts = contact.numbers.mapIndexed { idx, num ->
                        "${idx + 1}. ${num.typeLabel}"
                    }.joinToString(", ")
                    VoiceCommandResult(
                        ok = true,
                        summary = "${contact.displayName} has ${contact.numbers.size} numbers ($opts) — say type or 1/${contact.numbers.size}",
                        spokenReply = "${contact.displayName} has multiple numbers: ${contact.numbers.joinToString(" or ") { it.typeLabel }}. Which one?"
                    )
                }
            }
        }
    }

    private fun matchPendingNumberSelection(norm: String, contact: ResolvedContact): ContactPhoneNumber? {
        if (norm.contains("first") || norm == "1" || norm == "one") return contact.numbers.getOrNull(0)
        if (norm.contains("second") || norm == "2" || norm == "two") return contact.numbers.getOrNull(1)
        if (norm.contains("third") || norm == "3" || norm == "three") return contact.numbers.getOrNull(2)
        return contact.numbers.firstOrNull { num ->
            norm.contains(num.typeLabel.lowercase())
        }
    }

    // ---- 3-Tier Messaging Parser & Executor ----

    private data class MessageRequest(
        val appHint: String?,
        val recipient: String,
        val messageBody: String
    )

    private fun extractMessageRequest(raw: String, norm: String): MessageRequest? {
        val msgPrefixes = listOf(
            "send a whatsapp message to ",
            "send whatsapp message to ",
            "send a whatsapp to ",
            "send whatsapp to ",
            "whatsapp ",
            "send an sms to ",
            "send sms to ",
            "send a text to ",
            "send text to ",
            "send a message to ",
            "send message to ",
            "send a dm to ",
            "send dm to ",
            "message ",
            "text ",
            "dm "
        )
        val matchedPrefix = msgPrefixes.firstOrNull { norm.startsWith(it) } ?: return null
        val prefixIsWhatsApp = matchedPrefix.contains("whatsapp")
        val prefixIsSms = matchedPrefix.contains("sms") || matchedPrefix.contains("text")

        val bodyMarkers = listOf(" saying ", " that says ", " with message ", " text ")
        val lowerRaw = raw.lowercase()
        var markerStart = -1
        var markerLen = 0
        for (marker in bodyMarkers) {
            val idx = lowerRaw.indexOf(marker)
            if (idx != -1 && (markerStart == -1 || idx < markerStart)) {
                markerStart = idx
                markerLen = marker.length
            }
        }

        val normHead: String
        val body: String
        if (markerStart != -1) {
            body = raw.substring(markerStart + markerLen).trim()
            normHead = FuzzyStringMatcher.normalizeSpeech(raw.substring(0, markerStart))
        } else {
            // Handle "text John I am on my way" when no "saying" delimiter was used
            val afterPrefix = norm.substring(matchedPrefix.length).trim()
            val parts = afterPrefix.split(" ")
            if (parts.size < 2) return null
            val appOnMatch = Regex("^(.+?)\\s+(?:on|in|via)\\s+([a-z0-9 ]+)$").find(afterPrefix)
            if (appOnMatch != null) return null // require saying marker if app is specified
            return MessageRequest(
                appHint = when {
                    prefixIsWhatsApp -> "whatsapp"
                    prefixIsSms -> "sms"
                    else -> null
                },
                recipient = parts.first(),
                messageBody = parts.drop(1).joinToString(" ")
            )
        }

        val trimmedPrefix = matchedPrefix.trim()
        if (body.isBlank() || !normHead.startsWith(trimmedPrefix)) {
            return null
        }

        val targetSegment = normHead.removePrefix(matchedPrefix).removePrefix(trimmedPrefix).trim()
        if (targetSegment.isBlank()) return null

        var appHint: String? = when {
            prefixIsWhatsApp -> "whatsapp"
            prefixIsSms -> "sms"
            else -> null
        }
        var recipient = targetSegment
        val onAppRegex = Regex("^(.+?)\\s+(?:on|in|via)\\s+(.+)$")
        val onMatch = onAppRegex.find(targetSegment)
        if (onMatch != null) {
            recipient = onMatch.groupValues[1].trim()
            appHint = onMatch.groupValues[2].trim()
        }
        recipient = FuzzyStringMatcher.stripLeadingArticles(recipient)
        if (recipient.isBlank() || body.isBlank()) return null
        return MessageRequest(appHint = appHint, recipient = recipient, messageBody = body)
    }

    private suspend fun handleSmartMessaging(
        context: Context,
        req: MessageRequest,
        stepLabelPrefix: String,
        awaitSendConfirmation: suspend (String, String) -> Boolean
    ): VoiceCommandResult {
        val hintNorm = req.appHint?.let { FuzzyStringMatcher.normalizeSpeech(it) }.orEmpty()
        val isExplicitSms = hintNorm.isBlank() || hintNorm == "sms" || hintNorm == "text" || hintNorm == "messages"
        val isWhatsApp = hintNorm.contains("whatsapp") || hintNorm == "wa"

        // Resolve contact name or raw phone number
        val resolvedContact = if (ContactsVoiceResolver.looksLikePhoneNumber(req.recipient)) {
            ResolvedContact(req.recipient, listOf(ContactPhoneNumber(req.recipient, "Number", true)))
        } else {
            when (val res = ContactsVoiceResolver.findBestContact(context, req.recipient)) {
                is ContactLookupResult.Matched -> res.contact
                is ContactLookupResult.PermissionMissing -> null
                is ContactLookupResult.NotFound -> null
            }
        }

        // Tier 1: SMS Deep Link + Accessibility Send
        if (isExplicitSms) {
            val number = resolvedContact?.primaryOrBestNumber?.number
                ?: return VoiceCommandResult(
                    false,
                    if (!LauncherPermissionsManager.hasReadContactsPermission(context)) {
                        "Grant Contacts permission to text ${req.recipient}"
                    } else {
                        "No contact number found for \"${req.recipient}\""
                    }
                )
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
                putExtra("sms_body", req.messageBody)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching {
                context.startActivity(smsIntent)
                true
            }.getOrDefault(false)
            if (!opened) return VoiceCommandResult(false, "No SMS app available")

            delay(1150L)
            if (GridLockAccessibilityService.isEnabled()) {
                val approved = awaitSendConfirmation(
                    "Send SMS to ${resolvedContact.displayName}?",
                    "\"${req.messageBody}\""
                )
                if (!approved) {
                    return VoiceCommandResult(false, "SMS cancelled before sending")
                }
                GridLockAccessibilityService.clickNodeByQueries(SEND_BUTTON_SYNONYMS)
            }
            return VoiceCommandResult(
                ok = true,
                summary = "${stepLabelPrefix}Prepared SMS to ${resolvedContact.displayName}",
                spokenReply = "Message ready for ${resolvedContact.displayName}"
            )
        }

        // Tier 2: WhatsApp Deep Link + Accessibility Send (fallback to Tier 3 if no number)
        if (isWhatsApp && resolvedContact != null) {
            val waDigits = ContactsVoiceResolver.formatDigitsForWhatsApp(resolvedContact.primaryOrBestNumber.number)
            val waPackage = findBestInstalledApp(context, "whatsapp")?.second?.packageName
            if (waDigits.length >= 7) {
                val waUri = Uri.parse("https://api.whatsapp.com/send?phone=$waDigits&text=${Uri.encode(req.messageBody)}")
                val waIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
                    if (waPackage != null) setPackage(waPackage)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val opened = runCatching {
                    context.startActivity(waIntent)
                    true
                }.getOrDefault(false)
                if (opened) {
                    delay(1500L)
                    if (GridLockAccessibilityService.isEnabled()) {
                        val approved = awaitSendConfirmation(
                            "Send WhatsApp to ${resolvedContact.displayName}?",
                            "\"${req.messageBody}\""
                        )
                        if (!approved) {
                            return VoiceCommandResult(false, "WhatsApp send cancelled")
                        }
                        GridLockAccessibilityService.clickNodeByQueries(SEND_BUTTON_SYNONYMS)
                    }
                    return VoiceCommandResult(
                        ok = true,
                        summary = "${stepLabelPrefix}WhatsApp message to ${resolvedContact.displayName}",
                        spokenReply = "WhatsApp message for ${resolvedContact.displayName}"
                    )
                }
            }
        }

        // Tier 3: Any Other App Accessibility Multi-Step Chain
        val appTarget = findBestInstalledApp(context, hintNorm)
            ?: return VoiceCommandResult(false, "No installed messaging app matching \"${req.appHint}\"")
        if (!GridLockAccessibilityService.isEnabled()) {
            launchMatchedComponent(context, appTarget.first, appTarget.second, "")
            return VoiceCommandResult(false, "Opened ${appTarget.first} (enable Accessibility to auto-type & send)")
        }

        val recipientName = resolvedContact?.displayName ?: req.recipient
        launchMatchedComponent(context, appTarget.first, appTarget.second, "")
        delay(1000L)

        // Tap search or DM icon, type contact name, open chat, type message, confirm & click Send
        GridLockAccessibilityService.clickNodeByQueries(DM_OR_SEARCH_SYNONYMS)
        delay(650L)

        if (GridLockAccessibilityService.hasFocusedOrVisibleEditableField()) {
            GridLockAccessibilityService.typeTextIntoFocusedField(recipientName)
            delay(750L)
        }
        GridLockAccessibilityService.clickNodeByQueries(listOf(recipientName))
        delay(750L)

        if (!GridLockAccessibilityService.hasFocusedOrVisibleEditableField()) {
            GridLockAccessibilityService.clickNodeByQueries(MESSAGE_BOX_SYNONYMS)
            delay(450L)
        }
        val typedMsg = GridLockAccessibilityService.typeTextIntoFocusedField(req.messageBody)
        if (!typedMsg) {
            return VoiceCommandResult(false, "Opened ${appTarget.first} — tap chat input for \"$recipientName\"")
        }

        val approved = awaitSendConfirmation(
            "Send on ${appTarget.first} to $recipientName?",
            "\"${req.messageBody}\""
        )
        if (!approved) {
            return VoiceCommandResult(false, "Cancelled send on ${appTarget.first}")
        }
        GridLockAccessibilityService.clickNodeByQueries(SEND_BUTTON_SYNONYMS)
        return VoiceCommandResult(
            ok = true,
            summary = "${stepLabelPrefix}Sent to $recipientName on ${appTarget.first}",
            spokenReply = "Sent to $recipientName"
        )
    }

    // ---- Device Control & App Matching Helpers ----

    private fun runAccessibilityAction(successMsg: String, block: () -> Boolean): VoiceCommandResult {
        if (!GridLockAccessibilityService.isEnabled()) {
            return VoiceCommandResult(false, "Enable Accessibility Service first")
        }
        return if (block()) {
            VoiceCommandResult(true, successMsg)
        } else {
            VoiceCommandResult(false, "Action unavailable on current screen")
        }
    }

    private fun handleBrightnessCommand(
        lower: String,
        controlPanelManager: ControlPanelManager,
        stepPrefix: String
    ): VoiceCommandResult {
        if (!controlPanelManager.canWriteSettings()) {
            return VoiceCommandResult(false, "Grant Modify System Settings first")
        }
        if (lower.contains("auto")) {
            val enable = !lower.contains("off") && !lower.contains("disable")
            controlPanelManager.setAutoBrightnessEnabled(enable)
            return VoiceCommandResult(true, "${stepPrefix}Auto brightness ${if (enable) "on" else "off"}")
        }
        val numMatch = NUMBER_REGEX.find(lower)?.value?.toIntOrNull()
        val current = controlPanelManager.readCurrentState().brightnessPercent
        val target = when {
            numMatch != null -> numMatch.coerceIn(5, 100)
            lower.contains("up") || lower.contains("increase") || lower.contains("brighter") || lower.contains("higher") ->
                (current + 20).coerceAtMost(100)
            lower.contains("down") || lower.contains("decrease") || lower.contains("dim") || lower.contains("lower") ->
                (current - 20).coerceAtLeast(5)
            else -> return VoiceCommandResult(false, "Say e.g. Brightness 70 or Brightness up")
        }
        controlPanelManager.setScreenBrightness(target)
        return VoiceCommandResult(true, "${stepPrefix}Brightness set to $target%", "Brightness $target percent")
    }

    private fun handleVolumeCommand(
        lower: String,
        controlPanelManager: ControlPanelManager,
        stepPrefix: String
    ): VoiceCommandResult {
        val numMatch = NUMBER_REGEX.find(lower)?.value?.toIntOrNull()
        val current = controlPanelManager.readCurrentState().mediaVolumePercent
        val target = when {
            lower.contains("mute") -> 0
            lower.contains("max") || lower.contains("full") -> 100
            numMatch != null -> numMatch.coerceIn(0, 100)
            lower.contains("up") || lower.contains("increase") || lower.contains("louder") -> (current + 15).coerceAtMost(100)
            lower.contains("down") || lower.contains("decrease") || lower.contains("quieter") || lower.contains("lower") ->
                (current - 15).coerceAtLeast(0)
            else -> return VoiceCommandResult(false, "Say e.g. Volume 50 or Volume up")
        }
        controlPanelManager.setStreamVolume(AudioManager.STREAM_MUSIC, target)
        return VoiceCommandResult(true, "${stepPrefix}Media volume set to $target%", "Volume $target percent")
    }

    private fun handleAlarmCommand(context: Context, lower: String, stepPrefix: String): VoiceCommandResult {
        val timeMatch = TIME_REGEX.find(lower)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            if (timeMatch != null) {
                var hour = timeMatch.groupValues[1].toIntOrNull() ?: 7
                val minute = timeMatch.groupValues[2].toIntOrNull() ?: 0
                val meridiem = timeMatch.groupValues[3].lowercase()
                if (meridiem.startsWith("p") && hour in 1..11) hour += 12
                if (meridiem.startsWith("a") && hour == 12) hour = 0
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            }
        }
        return runCatching {
            context.startActivity(intent)
            VoiceCommandResult(true, "${stepPrefix}Opened Alarm setup", "Opening alarm")
        }.getOrElse {
            VoiceCommandResult(false, "No Clock app available to set alarm")
        }
    }

    private fun handleTimerCommand(context: Context, lower: String, stepPrefix: String): VoiceCommandResult {
        val match = TIMER_REGEX.find(lower)
        val amount = match?.groupValues?.getOrNull(1)?.toIntOrNull()
        val unit = match?.groupValues?.getOrNull(2)?.lowercase().orEmpty()
        val seconds = when {
            amount == null -> 300
            unit.startsWith("hour") || unit.startsWith("hr") -> amount * 3600
            unit.startsWith("sec") -> amount
            else -> amount * 60
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        return runCatching {
            context.startActivity(intent)
            val label = if (amount != null) "$amount ${unit.ifBlank { "minute" }} timer" else "timer"
            VoiceCommandResult(true, "${stepPrefix}Opened $label", "Setting timer")
        }.getOrElse {
            VoiceCommandResult(false, "No Clock app available to set timer")
        }
    }

    private fun readRecentNotifications(context: Context): VoiceCommandResult {
        if (!GridNotificationListener.isEnabled(context)) {
            return VoiceCommandResult(false, "Enable Notification Access in Checklist")
        }
        val items = GridNotificationListener.notifications.value.take(3)
        if (items.isEmpty()) {
            return VoiceCommandResult(true, "No active notifications", "You have no new notifications.")
        }
        val spokenParts = items.map { item ->
            if (item.isRedactedOtp) {
                "${item.appLabel}: verification message with hidden code"
            } else {
                val msg = item.body.take(80)
                if (msg.isNotBlank()) "${item.appLabel}, ${item.title}: $msg" else "${item.appLabel}, ${item.title}"
            }
        }
        val digest = spokenParts.joinToString(". ")
        return VoiceCommandResult(
            ok = true,
            summary = "Reading ${items.size} notification(s)",
            spokenReply = digest
        )
    }

    private fun launchMatchedComponent(
        context: Context,
        label: String,
        component: ComponentName,
        stepPrefix: String
    ): VoiceCommandResult {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            this.component = component
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        return runCatching {
            context.startActivity(intent)
            VoiceCommandResult(true, "${stepPrefix}Opened $label", "Opening $label")
        }.getOrElse {
            VoiceCommandResult(false, "Unable to open $label")
        }
    }

    fun findBestInstalledApp(context: Context, query: String): Triple<String, ComponentName, Int>? {
        val q = FuzzyStringMatcher.stripLeadingArticles(FuzzyStringMatcher.normalizeSpeech(query))
        if (q.isBlank()) return null

        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        var best: Triple<String, ComponentName, Int>? = null
        for (item in resolved) {
            val label = item.loadLabel(pm).toString()
            val score = FuzzyStringMatcher.scoreCandidate(q, label) ?: continue
            val comp = ComponentName(item.activityInfo.packageName, item.activityInfo.name)
            if (best == null || score < best.third) {
                best = Triple(label, comp, score)
                if (score == 0) break
            }
        }
        return best
    }

    private val NUMBER_REGEX = Regex("\\b(\\d{1,3})\\b")
    private val TIME_REGEX = Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?\\b", RegexOption.IGNORE_CASE)
    private val TIMER_REGEX = Regex("\\b(\\d+)\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)\\b", RegexOption.IGNORE_CASE)
}
