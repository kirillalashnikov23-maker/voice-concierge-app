package com.kiril.voiceconcierge.di

import com.kiril.voiceconcierge.core.resources.AndroidStringProvider
import com.kiril.voiceconcierge.core.resources.StringProvider
import com.kiril.voiceconcierge.data.executor.AndroidIntentExecutor
import com.kiril.voiceconcierge.data.repository.AndroidCallStateRepository
import com.kiril.voiceconcierge.data.repository.AndroidContactsRepository
import com.kiril.voiceconcierge.data.repository.AndroidNotificationRepository
import com.kiril.voiceconcierge.data.repository.AndroidOnboardingRepository
import com.kiril.voiceconcierge.data.repository.AndroidTelegramLinkRepository
import com.kiril.voiceconcierge.data.repository.AndroidVoiceRepository
import com.kiril.voiceconcierge.data.repository.InMemoryCommandRepository
import com.kiril.voiceconcierge.domain.repository.ActionRepository
import com.kiril.voiceconcierge.domain.repository.CallStateRepository
import com.kiril.voiceconcierge.domain.repository.CommandRepository
import com.kiril.voiceconcierge.domain.repository.ContactsRepository
import com.kiril.voiceconcierge.domain.repository.NotificationRepository
import com.kiril.voiceconcierge.domain.repository.OnboardingRepository
import com.kiril.voiceconcierge.domain.repository.TelegramLinkRepository
import com.kiril.voiceconcierge.domain.repository.VoiceRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindVoiceRepository(impl: AndroidVoiceRepository): VoiceRepository

    @Binds
    @Singleton
    abstract fun bindActionRepository(impl: AndroidIntentExecutor): ActionRepository

    @Binds
    @Singleton
    abstract fun bindContactsRepository(impl: AndroidContactsRepository): ContactsRepository

    @Binds
    @Singleton
    abstract fun bindCommandRepository(impl: InMemoryCommandRepository): CommandRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: AndroidNotificationRepository): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindCallStateRepository(impl: AndroidCallStateRepository): CallStateRepository

    @Binds
    @Singleton
    abstract fun bindOnboardingRepository(impl: AndroidOnboardingRepository): OnboardingRepository

    @Binds
    @Singleton
    abstract fun bindTelegramLinkRepository(impl: AndroidTelegramLinkRepository): TelegramLinkRepository

    @Binds
    @Singleton
    abstract fun bindStringProvider(impl: AndroidStringProvider): StringProvider
}
