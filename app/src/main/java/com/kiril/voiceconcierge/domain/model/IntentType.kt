package com.kiril.voiceconcierge.domain.model

enum class IntentType {
    Unknown,
    CallContact,
    SendSms,
    OpenApp,
    OpenNavigation,
    SearchFiles,
    MediaControl,
    BatteryStatus,
    FlashlightControl,
    VolumeControl,
    WifiControl,
    BluetoothControl,
    ReadNotifications,
    ReplyToNotification,
    WifiStatus,
    BluetoothStatus,
    NetworkStatus,
    AnswerCall,
    EndCall,
    SpeakerphoneControl,
    DeclineCallWithSms
}
