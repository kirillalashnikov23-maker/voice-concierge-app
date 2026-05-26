package com.kiril.voiceconcierge.domain.model

sealed interface ContactLookupResult {
    data class Success(val contacts: List<ContactMatch>) : ContactLookupResult
    data object PermissionDenied : ContactLookupResult
    data object NoMatches : ContactLookupResult
}
