package com.kiril.voiceconcierge.feature.assistant.domain.usecase

import com.kiril.voiceconcierge.R
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.domain.model.QuickAction
import javax.inject.Inject

class GetQuickActionsUseCase @Inject constructor(
    private val stringProvider: StringProvider
) {

    operator fun invoke(): List<QuickAction> = listOf(
        QuickAction(
            "call",
            stringProvider.get(R.string.quick_action_call),
            stringProvider.get(R.string.quick_action_call_utterance)
        ),
        QuickAction(
            "sms",
            stringProvider.get(R.string.quick_action_sms),
            stringProvider.get(R.string.quick_action_sms_utterance)
        ),
        QuickAction(
            "maps",
            stringProvider.get(R.string.quick_action_route),
            stringProvider.get(R.string.quick_action_route_utterance)
        ),
        QuickAction(
            "app",
            stringProvider.get(R.string.quick_action_open_app),
            stringProvider.get(R.string.quick_action_open_app_utterance)
        )
    )
}
