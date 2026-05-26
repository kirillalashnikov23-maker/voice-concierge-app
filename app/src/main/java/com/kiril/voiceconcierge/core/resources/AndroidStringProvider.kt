package com.kiril.voiceconcierge.core.resources

import android.content.Context
import com.kiril.voiceconcierge.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidStringProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : StringProvider {
    override fun get(resId: Int, vararg args: Any): String = context.getString(resId, *args)
}
