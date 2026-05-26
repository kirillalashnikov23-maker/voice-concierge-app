package com.kiril.voiceconcierge.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import com.kiril.voiceconcierge.domain.repository.OnboardingRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidOnboardingRepository @Inject constructor(
    @param:ApplicationContext context: Context
) : OnboardingRepository {

    private val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun shouldShowAssistantOnboarding(): Boolean {
        return !preferences.getBoolean(KEY_ASSISTANT_ONBOARDING_SEEN, false)
    }

    override fun markAssistantOnboardingSeen() {
        preferences.edit().putBoolean(KEY_ASSISTANT_ONBOARDING_SEEN, true).apply()
    }

    private companion object {
        const val PREFS_NAME = "voice_concierge_prefs"
        const val KEY_ASSISTANT_ONBOARDING_SEEN = "assistant_onboarding_seen"
    }
}
