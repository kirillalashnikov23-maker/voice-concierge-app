package com.kiril.voiceconcierge.core.resources

import androidx.annotation.StringRes

interface StringProvider {
    fun get(@StringRes resId: Int, vararg args: Any): String
}
