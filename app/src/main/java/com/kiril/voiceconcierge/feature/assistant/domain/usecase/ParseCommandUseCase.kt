package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.model.IntentType
import com.kiril.voiceconcierge.domain.model.ParsedIntent
import javax.inject.Inject

class ParseCommandUseCase @Inject constructor() {

    operator fun invoke(text: String): ParsedIntent {
        val normalized = normalizeCommand(text)

        return when {
            isDeclineWithSmsCommand(normalized) -> parseDeclineWithSmsIntent(text)
            isAnswerCallCommand(normalized) -> ParsedIntent(IntentType.AnswerCall, text.trim(), false)
            isEndCallCommand(normalized) -> ParsedIntent(IntentType.EndCall, text.trim(), false)
            isSpeakerphoneOffCommand(normalized) -> ParsedIntent(IntentType.SpeakerphoneControl, "off", false)
            isSpeakerphoneOnCommand(normalized) -> ParsedIntent(IntentType.SpeakerphoneControl, "on", false)
            isReadNotificationsCommand(normalized) -> ParsedIntent(IntentType.ReadNotifications, text.trim(), false)
            isOpenMapsCommand(normalized) -> ParsedIntent(IntentType.OpenApp, "Карты", false)
            isFileSearchCommand(normalized) -> parseFileSearchIntent(text)
            normalized.contains("позвон") || normalized.contains("набери") -> ParsedIntent(IntentType.CallContact, extractCallPayload(text), false)
            isSmsCommand(normalized) -> parseSmsIntent(text)
            normalized.startsWith("ответь") || normalized.startsWith("ответь:") || normalized.startsWith("ответь в") -> parseReplyIntent(text)
            normalized.contains("есть интернет") || normalized.contains("работает интернет") || normalized.contains("состояние сети") || normalized.contains("какая сеть") -> ParsedIntent(IntentType.NetworkStatus, text.trim(), false)
            normalized.contains("статус wifi") || normalized.contains("статус wi-fi") || normalized.contains("статус вайфай") || normalized.contains("wifi включен") || normalized.contains("wi-fi включен") || normalized.contains("вайфай включен") -> ParsedIntent(IntentType.WifiStatus, text.trim(), false)
            normalized.contains("статус bluetooth") || normalized.contains("статус блютуз") || normalized.contains("bluetooth включен") || normalized.contains("блютуз включен") -> ParsedIntent(IntentType.BluetoothStatus, text.trim(), false)
            normalized.contains("заряд") || normalized.contains("батаре") -> ParsedIntent(IntentType.BatteryStatus, text.trim(), false)
            normalized.contains("выключи фонарик") || normalized.contains("отключи фонарик") -> ParsedIntent(IntentType.FlashlightControl, "off", false)
            normalized.contains("включи фонарик") || normalized == "фонарик" || normalized.contains("вруби фонарик") -> ParsedIntent(IntentType.FlashlightControl, "on", false)
            normalized.contains("максимальную громкость") || normalized.contains("громкость на максимум") -> ParsedIntent(IntentType.VolumeControl, "max", false)
            normalized.contains("выключи звук") || normalized.contains("без звука") || normalized.contains("убери звук") -> ParsedIntent(IntentType.VolumeControl, "mute", false)
            normalized.contains("громче") || normalized.contains("увеличь громкость") || normalized.contains("сделай громче") -> ParsedIntent(IntentType.VolumeControl, "up", false)
            normalized.contains("тише") || normalized.contains("уменьши громкость") || normalized.contains("сделай тише") -> ParsedIntent(IntentType.VolumeControl, "down", false)
            normalized.contains("включи wifi") || normalized.contains("включи wi-fi") || normalized.contains("включи вайфай") || normalized.contains("открой wifi") || normalized.contains("открой wi-fi") || normalized.contains("открой вайфай") -> ParsedIntent(IntentType.WifiControl, "open", false)
            normalized.contains("включи bluetooth") || normalized.contains("включи блютуз") || normalized.contains("открой bluetooth") || normalized.contains("открой блютуз") -> ParsedIntent(IntentType.BluetoothControl, "open", false)
            normalized.contains("следующий трек") || normalized.contains("следующая песня") || normalized.contains("переключи трек") -> ParsedIntent(IntentType.MediaControl, "next", false)
            normalized.contains("предыдущий трек") || normalized.contains("предыдущая песня") -> ParsedIntent(IntentType.MediaControl, "previous", false)
            normalized == "пауза" || normalized.contains("поставь на паузу") || normalized.contains("пауза музыки") -> ParsedIntent(IntentType.MediaControl, "pause", false)
            normalized.contains("продолжи музыку") || normalized.contains("возобнови музыку") -> ParsedIntent(IntentType.MediaControl, "play", false)
            normalized.contains("включи музыку") || normalized.contains("запусти музыку") || normalized.contains("открой музыку") -> ParsedIntent(IntentType.OpenApp, "Я.Музыка", false)
            normalized.contains("открой телеграм") || normalized.contains("открой тг") || normalized.contains("открой telegram") || normalized.contains("запусти телеграм") -> ParsedIntent(IntentType.OpenApp, "Telegram", false)
            normalized.contains("открой вк") || normalized.contains("открой vk") || normalized.contains("запусти вк") || normalized.contains("запусти vk") -> ParsedIntent(IntentType.OpenApp, "VK", false)
            normalized.contains("открой vpn") || normalized.contains("включи vpn") || normalized.contains("запусти vpn") || normalized.contains("открой впн") || normalized.contains("включи впн") -> ParsedIntent(IntentType.OpenApp, "v2RayTun", false)
            normalized.contains("открой галерею") || normalized.contains("открой фотографии") || normalized.contains("открой фотоснимки") -> ParsedIntent(IntentType.OpenApp, "Фотоснимки", false)
            normalized.contains("открой") && !normalized.contains("карт") && !normalized.contains("маршрут") -> ParsedIntent(IntentType.OpenApp, extractOpenAppPayload(text), false)
            normalized.contains("маршрут") || normalized.contains("карт") || normalized.contains("навигац") -> ParsedIntent(IntentType.OpenNavigation, extractNavigationPayload(text), false)
            else -> ParsedIntent(IntentType.Unknown, text.trim(), false)
        }
    }

    private fun normalizeCommand(text: String): String {
        return text
            .lowercase()
            .replace('ё', 'е')
            .replace(Regex("[!?,.;:]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isSmsCommand(normalized: String): Boolean {
        return (normalized.startsWith("отправь") || normalized.startsWith("напиши")) &&
            (normalized.contains("смс") || normalized.contains("sms") || normalized.contains("сообщение"))
    }

    private fun isReadNotificationsCommand(normalized: String): Boolean {
        return normalized.contains("уведомлен") ||
            normalized.contains("непрочитан") ||
            normalized.contains("новые сообщения") ||
            normalized.contains("что пришло") ||
            normalized.contains("есть новые сообщения")
    }

    private fun isOpenMapsCommand(normalized: String): Boolean {
        return normalized == "открой карты" ||
            normalized == "запусти карты" ||
            normalized == "открой map" ||
            normalized == "открой maps"
    }

    private fun isFileSearchCommand(normalized: String): Boolean {
        return normalized.startsWith("найди фото") ||
            normalized.startsWith("открой фото") ||
            normalized.startsWith("покажи фото") ||
            normalized.startsWith("найди видео") ||
            normalized.startsWith("открой видео") ||
            normalized.startsWith("покажи видео") ||
            normalized.startsWith("найди документ") ||
            normalized.startsWith("найди документы") ||
            normalized.startsWith("открой документ") ||
            normalized.startsWith("покажи документ") ||
            normalized.startsWith("найди файл") ||
            normalized.startsWith("открой файл") ||
            normalized.startsWith("покажи файл")
    }

    private fun isDeclineWithSmsCommand(normalized: String): Boolean {
        val mentionsSms = normalized.contains("смс") || normalized.contains("sms")
        val mentionsDecline = normalized.contains("отклони") || normalized.contains("сбрось") || normalized.contains("отбой") || normalized.contains("заверши")
        return mentionsSms && mentionsDecline
    }

    private fun isAnswerCallCommand(normalized: String): Boolean {
        return normalized.contains("ответь на звонок") ||
            normalized.contains("ответь на вызов") ||
            normalized.contains("прими звонок") ||
            normalized.contains("прими вызов")
    }

    private fun isEndCallCommand(normalized: String): Boolean {
        return normalized.contains("сбрось звонок") ||
            normalized.contains("сбрось вызов") ||
            normalized.contains("отклони звонок") ||
            normalized.contains("отклони вызов") ||
            normalized.contains("заверши звонок") ||
            normalized.contains("заверши вызов") ||
            normalized == "отбой"
    }

    private fun isSpeakerphoneOnCommand(normalized: String): Boolean {
        return normalized.contains("включи громкую связь") ||
            normalized.contains("включи громкий режим") ||
            normalized.contains("включи динамик")
    }

    private fun isSpeakerphoneOffCommand(normalized: String): Boolean {
        return normalized.contains("выключи громкую связь") ||
            normalized.contains("отключи громкую связь") ||
            normalized.contains("выключи динамик") ||
            normalized.contains("отключи динамик")
    }

    private fun extractCallPayload(text: String): String {
        val digits = text.filter { it.isDigit() || it == '+' }
        if (digits.isNotBlank()) return digits
        return extractPayloadAfterKeywords(text, "позвони", "набери")
    }

    private fun parseSmsIntent(text: String): ParsedIntent {
        val cleaned = extractPayloadAfterKeywords(text, "отправь", "напиши")
            .removePrefix("смс")
            .removePrefix("SMS")
            .removePrefix("sms")
            .removePrefix("сообщение")
            .trim()

        val parts = if (cleaned.contains(':')) {
            cleaned.split(':', limit = 2)
        } else {
            val tokens = cleaned.split(Regex("\\s+"))
            if (tokens.size >= 2) {
                listOf(tokens.first(), tokens.drop(1).joinToString(" "))
            } else {
                listOf(cleaned)
            }
        }

        val contact = parts.firstOrNull()?.trim().orEmpty()
        val message = parts.getOrNull(1)?.trim().orEmpty()

        return ParsedIntent(
            type = IntentType.SendSms,
            payload = contact.ifBlank { text.trim() },
            requiresConfirmation = false,
            slots = buildMap {
                put("contact", contact.ifBlank { text.trim() })
                if (message.isNotBlank()) put("message", message)
            }
        )
    }

    private fun parseReplyIntent(text: String): ParsedIntent {
        val trimmed = text.trim()
        val lowered = normalizeCommand(trimmed)
        val explicitApp = when {
            lowered.contains("telegram") || lowered.contains("телеграм") -> "telegram"
            lowered.contains("whatsapp") || lowered.contains("ватсап") || lowered.contains("вацап") -> "whatsapp"
            else -> ""
        }
        val message = when {
            trimmed.contains(":") -> trimmed.substringAfter(":").trim()
            lowered.startsWith("ответь в ") -> trimmed.substringAfter(" ").substringAfter(" ").trim()
            lowered.startsWith("ответь ") -> trimmed.substringAfter("ответь", "").trim()
            else -> ""
        }
        return ParsedIntent(
            type = IntentType.ReplyToNotification,
            payload = message,
            requiresConfirmation = false,
            slots = buildMap {
                if (explicitApp.isNotBlank()) put("app", explicitApp)
                if (message.isNotBlank()) put("message", message)
            }
        )
    }

    private fun parseDeclineWithSmsIntent(text: String): ParsedIntent {
        val trimmed = text.trim()
        val lowered = normalizeCommand(trimmed)
        val message = when {
            trimmed.contains(":") -> trimmed.substringAfter(":").trim()
            lowered.contains("смс") -> trimmed.substringAfterLast("смс", "").trim()
            lowered.contains("sms") -> trimmed.substringAfterLast("sms", "").trim()
            else -> ""
        }
        return ParsedIntent(
            type = IntentType.DeclineCallWithSms,
            payload = message,
            requiresConfirmation = false,
            slots = buildMap {
                if (message.isNotBlank()) put("message", message)
            }
        )
    }

    private fun parseFileSearchIntent(text: String): ParsedIntent {
        val trimmed = text.trim()
        val normalized = normalizeCommand(trimmed)
        val (kind, markers) = when {
            normalized.startsWith("найди фото") || normalized.startsWith("открой фото") || normalized.startsWith("покажи фото") ->
                "image" to arrayOf("найди фото", "открой фото", "покажи фото")
            normalized.startsWith("найди видео") || normalized.startsWith("открой видео") || normalized.startsWith("покажи видео") ->
                "video" to arrayOf("найди видео", "открой видео", "покажи видео")
            normalized.startsWith("найди документ") || normalized.startsWith("найди документы") || normalized.startsWith("открой документ") || normalized.startsWith("покажи документ") ->
                "document" to arrayOf("найди документ", "найди документы", "открой документ", "покажи документ")
            else -> "any" to arrayOf("найди файл", "открой файл", "покажи файл")
        }
        val query = extractPayloadAfterKeywords(trimmed, *markers)
        return ParsedIntent(
            type = IntentType.SearchFiles,
            payload = query,
            requiresConfirmation = false,
            slots = mapOf("kind" to kind)
        )
    }

    private fun extractOpenAppPayload(text: String): String = extractPayloadAfterKeywords(text, "открой")

    private fun extractNavigationPayload(text: String): String {
        val trimmed = text.trim()
        val lowered = normalizeCommand(trimmed)
        val destinationIndex = lowered.indexOf(" до ")
        return if (destinationIndex >= 0) trimmed.substring(destinationIndex + 4).trim().ifBlank { trimmed } else ""
    }

    private fun extractPayloadAfterKeywords(text: String, vararg keywords: String): String {
        val trimmed = text.trim()
        val lowered = normalizeCommand(trimmed)
        keywords.forEach { keyword ->
            val keywordIndex = lowered.indexOf(keyword)
            if (keywordIndex >= 0) {
                val payloadStart = keywordIndex + keyword.length
                return trimmed.substring(payloadStart.coerceAtMost(trimmed.length)).trim().ifBlank { trimmed }
            }
        }
        return trimmed
    }
}
