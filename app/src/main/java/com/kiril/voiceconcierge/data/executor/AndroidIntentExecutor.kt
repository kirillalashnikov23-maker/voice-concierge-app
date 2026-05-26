package com.kiril.voiceconcierge.data.executor

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.domain.model.ActionExecutionResult
import com.kiril.voiceconcierge.domain.model.ExecutableAction
import com.kiril.voiceconcierge.domain.model.IntentType
import com.kiril.voiceconcierge.domain.model.MediaCommand
import com.kiril.voiceconcierge.domain.model.ParsedIntent
import com.kiril.voiceconcierge.domain.model.SystemPanel
import com.kiril.voiceconcierge.domain.model.VolumeCommand
import com.kiril.voiceconcierge.domain.repository.ActionRepository
import com.kiril.voiceconcierge.domain.repository.CallStateRepository
import com.kiril.voiceconcierge.domain.repository.NotificationRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidIntentExecutor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val stringProvider: StringProvider,
    private val notificationRepository: NotificationRepository,
    private val callStateRepository: CallStateRepository
) : ActionRepository {

    override suspend fun execute(parsedIntent: ParsedIntent): ActionExecutionResult {
        return when (parsedIntent.type) {
            IntentType.CallContact -> buildDialAction(parsedIntent.payload)
            IntentType.SendSms -> buildSmsAction(parsedIntent)
            IntentType.OpenApp -> buildOpenAppAction(parsedIntent.payload)
            IntentType.OpenNavigation -> buildOpenNavigationAction(parsedIntent.payload)
            IntentType.SearchFiles -> buildSearchFilesAction(parsedIntent)
            IntentType.BatteryStatus -> buildBatteryStatusAction()
            IntentType.FlashlightControl -> buildFlashlightAction(parsedIntent.payload)
            IntentType.VolumeControl -> buildVolumeAction(parsedIntent.payload)
            IntentType.WifiControl -> buildWifiAction()
            IntentType.BluetoothControl -> buildBluetoothAction()
            IntentType.MediaControl -> buildMediaAction(parsedIntent.payload)
            IntentType.ReadNotifications -> buildReadNotificationsAction(parsedIntent)
            IntentType.ReplyToNotification -> buildReplyToNotificationAction(parsedIntent)
            IntentType.WifiStatus -> buildWifiStatusAction()
            IntentType.BluetoothStatus -> buildBluetoothStatusAction()
            IntentType.NetworkStatus -> buildNetworkStatusAction()
            IntentType.AnswerCall -> buildAnswerCallAction()
            IntentType.EndCall -> buildEndCallAction()
            IntentType.SpeakerphoneControl -> buildSpeakerphoneAction(parsedIntent.payload)
            IntentType.DeclineCallWithSms -> buildDeclineCallWithSmsAction(parsedIntent)
            else -> ActionExecutionResult(message = stringProvider.get(R.string.action_not_supported))
        }
    }

    private fun buildDialAction(payload: String): ActionExecutionResult {
        val phoneNumber = payload.filter { it.isDigit() || it == '+' }.takeIf { !it.isNullOrBlank() }
        return if (phoneNumber != null) {
            ActionExecutionResult(
                message = stringProvider.get(R.string.action_open_dial_number, phoneNumber),
                action = ExecutableAction.OpenDialer(phoneNumber)
            )
        } else {
            ActionExecutionResult(
                message = stringProvider.get(R.string.action_open_dial),
                action = ExecutableAction.OpenDialer(phoneNumber = null)
            )
        }
    }

    private fun buildSmsAction(parsedIntent: ParsedIntent): ActionExecutionResult {
        val phoneNumber = parsedIntent.payload.filter { it.isDigit() || it == '+' }.takeIf { !it.isNullOrBlank() }
        val message = parsedIntent.slots["message"].orEmpty()
        return if (phoneNumber != null) {
            ActionExecutionResult(
                message = stringProvider.get(R.string.action_open_sms_number, phoneNumber),
                action = ExecutableAction.OpenSms(phoneNumber, message)
            )
        } else {
            ActionExecutionResult(message = stringProvider.get(R.string.action_sms_number_missing))
        }
    }

    private fun buildOpenAppAction(payload: String): ActionExecutionResult {
        val normalizedQuery = payload.trim()
        val launchable = findLaunchableApp(normalizedQuery)
        return if (launchable != null) {
            ActionExecutionResult(
                message = stringProvider.get(R.string.action_open_app, normalizedQuery),
                action = ExecutableAction.OpenApp(launchable)
            )
        } else {
            ActionExecutionResult(message = stringProvider.get(R.string.action_app_not_found, normalizedQuery))
        }
    }

    private fun buildOpenNavigationAction(payload: String): ActionExecutionResult {
        val destination = payload.trim()
        val message = if (destination.isBlank()) {
            stringProvider.get(R.string.action_open_maps)
        } else {
            stringProvider.get(R.string.action_open_navigation, destination)
        }
        return ActionExecutionResult(
            message = message,
            action = ExecutableAction.OpenNavigation(destination)
        )
    }

    private fun buildSearchFilesAction(parsedIntent: ParsedIntent): ActionExecutionResult {
        val query = parsedIntent.payload.trim()
        if (query.isBlank()) {
            return ActionExecutionResult(message = "Скажите название файла для поиска.")
        }

        val kind = parsedIntent.slots["kind"].orEmpty().ifBlank { "any" }
        if (!hasRequiredFilePermission(kind)) {
            return ActionExecutionResult(message = "Для поиска файлов нужен доступ к фото и видео в настройках приложения.")
        }

        val result = runCatching { findMatchingFile(query, kind) }
            .getOrElse { error ->
                return ActionExecutionResult(
                    message = "Не удалось выполнить поиск файлов: ${error.localizedMessage ?: "неизвестная ошибка"}"
                )
            }

        return if (result != null) {
            ActionExecutionResult(
                message = "РќР°С€РµР» С„Р°Р№Р» ${result.displayName}. РћС‚РєСЂС‹РІР°СЋ.",
                action = ExecutableAction.OpenContentUri(result.uri.toString(), result.mimeType)
            )
        } else if (kind == "document" || kind == "any") {
            ActionExecutionResult(
                message = "\u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438 \u043d\u0435 \u0441\u043c\u043e\u0433 \u043d\u0430\u0439\u0442\u0438 \u0434\u043e\u043a\u0443\u043c\u0435\u043d\u0442. \u041e\u0442\u043a\u0440\u044b\u0432\u0430\u044e \u0441\u043f\u0438\u0441\u043e\u043a \u0434\u043e\u043a\u0443\u043c\u0435\u043d\u0442\u043e\u0432.",
                action = ExecutableAction.OpenDocumentPicker(
                    query = query,
                    mimeTypes = listOf(
                        "application/pdf",
                        "application/msword",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/vnd.ms-excel",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-powerpoint",
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "text/plain"
                    )
                )
            )
        } else {
            ActionExecutionResult(message = "РќРµ СѓРґР°Р»РѕСЃСЊ РЅР°Р№С‚Рё С„Р°Р№Р» РїРѕ РЅР°Р·РІР°РЅРёСЋ: $query")
        }
    }

    private fun buildBatteryStatusAction(): ActionExecutionResult {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        return if (level in 0..100) {
            ActionExecutionResult(message = stringProvider.get(R.string.action_battery_level, level))
        } else {
            ActionExecutionResult(message = stringProvider.get(R.string.action_battery_unavailable))
        }
    }

    private fun buildFlashlightAction(payload: String): ActionExecutionResult {
        val hasFlash = context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        if (!hasFlash) {
            return ActionExecutionResult(message = stringProvider.get(R.string.action_flashlight_unavailable))
        }
        val enabled = payload != "off"
        return ActionExecutionResult(
            message = if (enabled) stringProvider.get(R.string.action_flashlight_on) else stringProvider.get(R.string.action_flashlight_off),
            action = ExecutableAction.ToggleFlashlight(enabled)
        )
    }

    private fun buildVolumeAction(payload: String): ActionExecutionResult {
        val command = when (payload) {
            "max" -> VolumeCommand.Max
            "mute" -> VolumeCommand.Mute
            "down" -> VolumeCommand.Down
            else -> VolumeCommand.Up
        }
        val messageRes = when (command) {
            VolumeCommand.Up -> R.string.action_volume_up
            VolumeCommand.Down -> R.string.action_volume_down
            VolumeCommand.Mute -> R.string.action_volume_mute
            VolumeCommand.Max -> R.string.action_volume_max
        }
        return ActionExecutionResult(
            message = stringProvider.get(messageRes),
            action = ExecutableAction.AdjustVolume(command)
        )
    }

    private fun buildWifiAction(): ActionExecutionResult = ActionExecutionResult(
        message = stringProvider.get(R.string.action_open_wifi_panel),
        action = ExecutableAction.OpenSystemPanel(SystemPanel.Wifi)
    )

    private fun buildBluetoothAction(): ActionExecutionResult = ActionExecutionResult(
        message = stringProvider.get(R.string.action_open_bluetooth_panel),
        action = ExecutableAction.OpenSystemPanel(SystemPanel.Bluetooth)
    )

    private fun buildMediaAction(payload: String): ActionExecutionResult {
        val command = when (payload) {
            "pause" -> MediaCommand.Pause
            "next" -> MediaCommand.Next
            "previous" -> MediaCommand.Previous
            "play" -> MediaCommand.Play
            else -> MediaCommand.PlayPause
        }
        val messageRes = when (command) {
            MediaCommand.Play -> R.string.action_media_play
            MediaCommand.Pause -> R.string.action_media_pause
            MediaCommand.Next -> R.string.action_media_next
            MediaCommand.Previous -> R.string.action_media_previous
            MediaCommand.PlayPause -> R.string.action_media_toggle
        }
        return ActionExecutionResult(
            message = stringProvider.get(messageRes),
            action = ExecutableAction.ControlMedia(command)
        )
    }

    private fun buildReadNotificationsAction(parsedIntent: ParsedIntent): ActionExecutionResult {
        if (!notificationRepository.hasListenerAccess()) {
            return ActionExecutionResult(
                message = stringProvider.get(R.string.action_notification_access_needed),
                action = ExecutableAction.OpenSystemPanel(SystemPanel.NotificationAccess)
            )
        }
        val appFilter = parsedIntent.slots["app"]?.lowercase().orEmpty()
        val latestOnly = parsedIntent.slots["latest_only"] == "true"
        val recent = notificationRepository.getRecentNotifications(limit = 10)
            .filter { entry ->
                if (appFilter.isBlank()) {
                    true
                } else {
                    entry.appName.lowercase().contains(appFilter) || entry.packageName.lowercase().contains(appFilter)
                }
            }
            .let { entries -> if (latestOnly) entries.take(1) else entries.take(5) }
        if (recent.isEmpty()) {
            return ActionExecutionResult(message = stringProvider.get(R.string.action_notifications_empty))
        }
        val summary = recent.joinToString(separator = ". ") { entry ->
            when {
                entry.title.isNotBlank() && entry.text.isNotBlank() -> "${entry.appName}: ${entry.title}, ${entry.text}"
                entry.text.isNotBlank() -> "${entry.appName}: ${entry.text}"
                entry.title.isNotBlank() -> "${entry.appName}: ${entry.title}"
                else -> "${entry.appName}: \u043d\u043e\u0432\u043e\u0435 \u0443\u0432\u0435\u0434\u043e\u043c\u043b\u0435\u043d\u0438\u0435"
            }
        }
        val prefix = if (latestOnly) {
            "\u041f\u043e\u0441\u043b\u0435\u0434\u043d\u0435\u0435 \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435"
        } else {
            "\u041f\u043e\u0441\u043b\u0435\u0434\u043d\u0438\u0435 \u0443\u0432\u0435\u0434\u043e\u043c\u043b\u0435\u043d\u0438\u044f"
        }
        return ActionExecutionResult(message = "$prefix: $summary")
    }

    private suspend fun buildReplyToNotificationAction(parsedIntent: ParsedIntent): ActionExecutionResult {
        if (!notificationRepository.hasListenerAccess()) {
            return ActionExecutionResult(
                message = stringProvider.get(R.string.action_notification_access_needed),
                action = ExecutableAction.OpenSystemPanel(SystemPanel.NotificationAccess)
            )
        }
        val message = parsedIntent.slots["message"].orEmpty().ifBlank { parsedIntent.payload }
        if (message.isBlank()) {
            return ActionExecutionResult(message = stringProvider.get(R.string.action_notification_reply_missing_text))
        }
        val appFilter = parsedIntent.slots["app"]
        val result = notificationRepository.replyToLatest(message, appFilter)
        return if (result.success) {
            ActionExecutionResult(message = stringProvider.get(R.string.action_notification_reply_sent, result.appName ?: stringProvider.get(R.string.app_name)))
        } else {
            ActionExecutionResult(message = stringProvider.get(R.string.action_notification_reply_failed))
        }
    }

    private fun buildWifiStatusAction(): ActionExecutionResult {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val enabled = wifiManager?.isWifiEnabled
        return when (enabled) {
            true -> ActionExecutionResult(stringProvider.get(R.string.action_wifi_enabled))
            false -> ActionExecutionResult(stringProvider.get(R.string.action_wifi_disabled))
            null -> ActionExecutionResult(stringProvider.get(R.string.action_wifi_unavailable))
        }
    }

    private fun buildBluetoothStatusAction(): ActionExecutionResult {
        val enabled = runCatching { BluetoothAdapter.getDefaultAdapter()?.isEnabled }.getOrNull()
        return when (enabled) {
            true -> ActionExecutionResult(stringProvider.get(R.string.action_bluetooth_enabled))
            false -> ActionExecutionResult(stringProvider.get(R.string.action_bluetooth_disabled))
            null -> ActionExecutionResult(stringProvider.get(R.string.action_bluetooth_unavailable))
        }
    }

    private fun buildNetworkStatusAction(): ActionExecutionResult {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val capabilities = connectivityManager?.getNetworkCapabilities(connectivityManager.activeNetwork)
        val message = when {
            capabilities == null -> stringProvider.get(R.string.action_network_disconnected)
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> stringProvider.get(R.string.action_network_wifi)
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> stringProvider.get(R.string.action_network_mobile)
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> stringProvider.get(R.string.action_network_ethernet)
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> stringProvider.get(R.string.action_network_connected)
            else -> stringProvider.get(R.string.action_network_disconnected)
        }
        return ActionExecutionResult(message = message)
    }

    private fun buildAnswerCallAction(): ActionExecutionResult {
        val snapshot = callStateRepository.getSnapshot()
        if (!snapshot.isRinging) {
            return ActionExecutionResult(stringProvider.get(R.string.action_call_no_incoming))
        }
        return if (callStateRepository.answerRingingCall()) {
            ActionExecutionResult(stringProvider.get(R.string.action_call_answered))
        } else {
            ActionExecutionResult(stringProvider.get(R.string.action_call_answer_failed))
        }
    }

    private fun buildEndCallAction(): ActionExecutionResult {
        val snapshot = callStateRepository.getSnapshot()
        if (!snapshot.isRinging && !snapshot.isInCall) {
            return ActionExecutionResult(stringProvider.get(R.string.action_call_no_active))
        }
        return if (callStateRepository.endCurrentCall()) {
            ActionExecutionResult(stringProvider.get(R.string.action_call_ended))
        } else {
            ActionExecutionResult(stringProvider.get(R.string.action_call_end_failed))
        }
    }

    private fun buildSpeakerphoneAction(payload: String): ActionExecutionResult {
        val snapshot = callStateRepository.getSnapshot()
        if (!snapshot.isRinging && !snapshot.isInCall) {
            return ActionExecutionResult(stringProvider.get(R.string.action_call_no_active))
        }
        val enabled = payload != "off"
        return if (callStateRepository.setSpeakerphone(enabled)) {
            val messageRes = if (enabled) R.string.action_speakerphone_on else R.string.action_speakerphone_off
            ActionExecutionResult(stringProvider.get(messageRes))
        } else {
            ActionExecutionResult(stringProvider.get(R.string.action_speakerphone_failed))
        }
    }

    private fun buildDeclineCallWithSmsAction(parsedIntent: ParsedIntent): ActionExecutionResult {
        val snapshot = callStateRepository.getSnapshot()
        if (!snapshot.isRinging) {
            return ActionExecutionResult(stringProvider.get(R.string.action_call_no_incoming))
        }
        if (!callStateRepository.endCurrentCall()) {
            return ActionExecutionResult(stringProvider.get(R.string.action_call_end_failed))
        }
        val phoneNumber = snapshot.lastIncomingNumber.orEmpty().filter { it.isDigit() || it == '+' }
        if (phoneNumber.isBlank()) {
            return ActionExecutionResult(stringProvider.get(R.string.action_decline_sms_number_missing))
        }
        val message = parsedIntent.slots["message"].orEmpty().ifBlank { parsedIntent.payload }
        return ActionExecutionResult(
            message = stringProvider.get(R.string.action_decline_sms_open, phoneNumber),
            action = ExecutableAction.OpenSms(phoneNumber, message)
        )
    }

    private fun findLaunchableApp(query: String): String? {
        val lowerQuery = query.lowercase()
        val packageManager = context.packageManager
        val aliasCandidates = aliasCandidatesFor(lowerQuery)
        aliasCandidates.forEach { candidate ->
            val directLaunchIntent = packageManager.getLaunchIntentForPackage(candidate)
            if (directLaunchIntent != null) return candidate
        }
        val directLaunchIntent = packageManager.getLaunchIntentForPackage(lowerQuery)
        if (directLaunchIntent != null) return lowerQuery
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN, null).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        }
        val apps = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        aliasCandidates.forEach { candidate ->
            val matchedPackage = apps.firstOrNull { resolveInfo ->
                val label = resolveInfo.loadLabel(packageManager).toString().lowercase()
                val packageName = resolveInfo.activityInfo.packageName.lowercase()
                label.contains(candidate) || packageName.contains(candidate)
            }?.activityInfo?.packageName
            if (matchedPackage != null) return matchedPackage
        }
        return apps.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(packageManager).toString().lowercase()
            val packageName = resolveInfo.activityInfo.packageName.lowercase()
            label.contains(lowerQuery) || packageName.contains(lowerQuery)
        }?.activityInfo?.packageName
    }

    private fun aliasCandidatesFor(query: String): List<String> {
        return when {
            query.contains("телеграм") || query.contains("telegram") || query == "тг" -> listOf("org.telegram.messenger", "telegram", "телеграм", "tg")
            query == "вк" || query.contains("vk") || query.contains("вконтакте") -> listOf("com.vkontakte.android", "vk", "вк", "вконтакте")
            query.contains("музык") || query.contains("янд") -> listOf("ru.yandex.music", "я.музыка", "яндекс музыка", "yandex music")
            query.contains("vpn") || query.contains("v2ray") || query.contains("v2raytun") -> listOf("v2raytun", "v2ray tun", "ru.v2raytun.android", "com.v2raytun.android")
            query.contains("галере") || query.contains("фото") || query.contains("сним") -> listOf("фотоснимки", "photos", "gallery", "com.google.android.apps.photos")
            query.contains("карт") || query.contains("map") || query.contains("maps") -> listOf("com.google.android.apps.maps", "яндекс карты", "yandex maps", "2гис", "maps", "карты")
            else -> listOf(query)
        }
    }

    private fun hasRequiredFilePermission(kind: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }

        return when (kind) {
            "image" -> ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
            "video" -> ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
            "document" -> true
            else -> true
        }
    }

    private fun findMatchingFile(query: String, kind: String): FileSearchResult? {
        val trimmedQuery = query.trim()
        val order = when (kind) {
            "image" -> listOf(SearchKind.Image)
            "video" -> listOf(SearchKind.Video)
            "document" -> listOf(SearchKind.Document)
            else -> listOf(SearchKind.Document, SearchKind.Image, SearchKind.Video)
        }
        order.forEach { searchKind ->
            findByKind(searchKind, trimmedQuery)?.let { return it }
        }
        return null
    }

    private fun findByKind(kind: SearchKind, query: String): FileSearchResult? {
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE
        )

        val (collection, selection, args) = when (kind) {
            SearchKind.Image -> Triple(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%")
            )
            SearchKind.Video -> Triple(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%")
            )
            SearchKind.Document -> return findDocumentByName(query)
        }

        resolver.query(
            collection,
            projection,
            selection,
            args,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)

            if (cursor.moveToFirst()) {
                val id = cursor.getLong(idIndex)
                val displayName = cursor.getString(nameIndex).orEmpty()
                val mimeType = cursor.getString(mimeIndex)
                val uri = ContentUris.withAppendedId(collection, id)
                return FileSearchResult(uri = uri, displayName = displayName, mimeType = mimeType)
            }
        }

        return null
    }

    private fun findDocumentByName(query: String): FileSearchResult? {
        val candidates = buildList {
            addAll(queryDocumentCollection(MediaStore.Downloads.EXTERNAL_CONTENT_URI, query))
            addAll(queryDocumentCollection(MediaStore.Files.getContentUri("external"), query))
        }
            .distinctBy { "${it.displayName}|${it.uri}" }

        if (candidates.isEmpty()) return null

        val normalizedQuery = normalizeFileSearchValue(query)
        return candidates
            .map { candidate -> scoreDocumentMatch(normalizedQuery, candidate) to candidate }
            .filter { it.first > 0 }
            .maxByOrNull { it.first }
            ?.second
            ?: candidates.firstOrNull()
    }

    private fun queryDocumentCollection(collection: Uri, query: String): List<FileSearchResult> {
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE
        )
        val results = linkedMapOf<String, FileSearchResult>()

        resolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            var scanned = 0

            while (cursor.moveToNext() && scanned < 500) {
                scanned++
                val id = cursor.getLong(idIndex)
                val displayName = cursor.getString(nameIndex).orEmpty()
                val mimeType = cursor.getString(mimeIndex)
                if (!looksLikeDocument(displayName, mimeType)) continue
                val uri = ContentUris.withAppendedId(collection, id)
                val result = FileSearchResult(uri = uri, displayName = displayName, mimeType = mimeType)
                results.putIfAbsent("${result.displayName}|${result.uri}", result)
            }
        }
        return results.values.toList()
    }

    private fun scoreDocumentMatch(normalizedQuery: String, candidate: FileSearchResult): Int {
        val normalizedName = normalizeFileSearchValue(candidate.displayName)
        if (normalizedName.isBlank()) return 0
        if (normalizedName == normalizedQuery) return 1000

        var score = 0
        if (normalizedName.contains(normalizedQuery)) score += 500

        normalizedQuery.split(" ")
            .filter { it.isNotBlank() }
            .forEach { token ->
                if (normalizedName.contains(token)) {
                    score += 100 + token.length
                }
            }

        return score
    }

    private fun normalizeFileSearchValue(value: String): String {
        return value
            .lowercase()
            .replace('ё', 'е')
            .replace(Regex("\\.[a-zа-я0-9]{1,5}$"), "")
            .replace(Regex("[^a-zа-я0-9]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun looksLikeDocument(displayName: String, mimeType: String?): Boolean {
        val normalizedName = displayName.lowercase()
        if (mimeType != null) {
            if (mimeType.startsWith("image/")) return false
            if (mimeType.startsWith("video/")) return false
            if (mimeType.startsWith("audio/")) return false
            return true
        }

        return normalizedName.endsWith(".pdf") ||
            normalizedName.endsWith(".doc") ||
            normalizedName.endsWith(".docx") ||
            normalizedName.endsWith(".xls") ||
            normalizedName.endsWith(".xlsx") ||
            normalizedName.endsWith(".ppt") ||
            normalizedName.endsWith(".pptx") ||
            normalizedName.endsWith(".txt") ||
            normalizedName.endsWith(".rtf") ||
            normalizedName.endsWith(".odt") ||
            normalizedName.endsWith(".ods") ||
            normalizedName.endsWith(".odp")
    }

    private data class FileSearchResult(
        val uri: Uri,
        val displayName: String,
        val mimeType: String?
    )

    private enum class SearchKind {
        Image,
        Video,
        Document
    }
}
