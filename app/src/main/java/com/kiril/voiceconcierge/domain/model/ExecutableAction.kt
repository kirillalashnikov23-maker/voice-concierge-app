package com.kiril.voiceconcierge.domain.model

enum class VolumeCommand {
    Up,
    Down,
    Mute,
    Max
}

enum class MediaCommand {
    Play,
    Pause,
    Next,
    Previous,
    PlayPause
}

enum class SystemPanel {
    Wifi,
    Bluetooth,
    NotificationAccess
}

sealed interface ExecutableAction {
    data class OpenDialer(val phoneNumber: String?) : ExecutableAction
    data class OpenSms(val phoneNumber: String, val message: String) : ExecutableAction
    data class OpenApp(val packageName: String) : ExecutableAction
    data class OpenExternalUri(val uri: String) : ExecutableAction
    data class OpenTelegramChat(val username: String, val draftText: String?) : ExecutableAction
    data class OpenTelegramLink(val link: String, val draftText: String?) : ExecutableAction
    data class OpenContentUri(val uri: String, val mimeType: String?) : ExecutableAction
    data class OpenDocumentPicker(val query: String?, val mimeTypes: List<String>) : ExecutableAction
    data class OpenNavigation(val destination: String) : ExecutableAction
    data class ToggleFlashlight(val enabled: Boolean) : ExecutableAction
    data class AdjustVolume(val command: VolumeCommand) : ExecutableAction
    data class OpenSystemPanel(val panel: SystemPanel) : ExecutableAction
    data class ControlMedia(val command: MediaCommand) : ExecutableAction
}
