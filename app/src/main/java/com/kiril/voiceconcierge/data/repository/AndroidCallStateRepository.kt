package com.kiril.voiceconcierge.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.kiril.voiceconcierge.domain.model.CallStateSnapshot
import com.kiril.voiceconcierge.domain.repository.CallStateRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidCallStateRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : CallStateRepository {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Volatile
    private var phoneState: String = TelephonyManager.EXTRA_STATE_IDLE

    @Volatile
    private var lastIncomingNumber: String? = null

    private val phoneStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            phoneState = state
            if (state == TelephonyManager.EXTRA_STATE_RINGING) {
                intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { lastIncomingNumber = it }
            }
        }
    }

    init {
        registerPhoneStateReceiver()
    }

    override fun getSnapshot(): CallStateSnapshot = CallStateSnapshot(
        isRinging = phoneState == TelephonyManager.EXTRA_STATE_RINGING,
        isInCall = phoneState == TelephonyManager.EXTRA_STATE_OFFHOOK,
        lastIncomingNumber = lastIncomingNumber,
        isSpeakerphoneOn = audioManager.isSpeakerphoneOn
    )

    override fun answerRingingCall(): Boolean {
        if (phoneState != TelephonyManager.EXTRA_STATE_RINGING) return false
        val telecomManager = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                telecomManager.acceptRingingCall()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    override fun endCurrentCall(): Boolean {
        if (phoneState != TelephonyManager.EXTRA_STATE_RINGING && phoneState != TelephonyManager.EXTRA_STATE_OFFHOOK) {
            return false
        }
        val telecomManager = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                telecomManager.endCall()
            } else {
                false
            }
        }.getOrDefault(false)
    }

    override fun setSpeakerphone(enabled: Boolean): Boolean {
        if (phoneState != TelephonyManager.EXTRA_STATE_RINGING && phoneState != TelephonyManager.EXTRA_STATE_OFFHOOK) {
            return false
        }
        return runCatching {
            if (enabled) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            audioManager.isSpeakerphoneOn = enabled
            if (!enabled) {
                audioManager.mode = AudioManager.MODE_NORMAL
            }
            true
        }.getOrDefault(false)
    }

    private fun registerPhoneStateReceiver() {
        val filter = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(phoneStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(phoneStateReceiver, filter)
            }
        }
    }
}
