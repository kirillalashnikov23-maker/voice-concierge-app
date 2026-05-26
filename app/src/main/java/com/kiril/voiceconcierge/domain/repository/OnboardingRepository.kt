package com.kiril.voiceconcierge.domain.repository

interface OnboardingRepository {
    fun shouldShowAssistantOnboarding(): Boolean
    fun markAssistantOnboardingSeen()
}
