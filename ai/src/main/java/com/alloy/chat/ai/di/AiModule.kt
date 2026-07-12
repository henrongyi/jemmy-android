package com.alloy.chat.ai.di

import com.alloy.chat.ai.providers.AnthropicProvider
import com.alloy.chat.ai.providers.GeminiProvider
import com.alloy.chat.ai.providers.OpenAiCompatibleProvider
import com.alloy.chat.ai.providers.ProviderRegistry
import com.alloy.chat.ai.repository.ChatRepositoryImpl
import com.alloy.chat.ai.repository.ConversationRepositoryImpl
import com.alloy.chat.domain.repository.ChatRepository
import com.alloy.chat.domain.repository.ConversationRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {
    @Provides @Singleton
    fun provideProviderRegistry(
        openAi: OpenAiCompatibleProvider,
        anthropic: AnthropicProvider,
        gemini: GeminiProvider
    ): ProviderRegistry = ProviderRegistry(openAi, anthropic, gemini)

    @Provides @Singleton
    fun provideChatRepository(registry: ProviderRegistry): ChatRepository =
        ChatRepositoryImpl(registry)

    @Provides @Singleton
    fun provideConversationRepository(
        impl: ConversationRepositoryImpl
    ): ConversationRepository = impl
}
