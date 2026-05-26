package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.domain.repository.OnboardingRepository
import javax.inject.Inject

class ShouldShowAssistantOnboardingUseCase @Inject constructor(
    private val onboardingRepository: OnboardingRepository
) {
    operator fun invoke(): Boolean = onboardingRepository.shouldShowAssistantOnboarding()
}
