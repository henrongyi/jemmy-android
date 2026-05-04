package com.alloy.chat.core.di

import com.alloy.chat.data.repository.ChatRepositoryImpl
import com.alloy.chat.data.repository.ConversationRepositoryImpl
import com.alloy.chat.domain.repository.ChatRepository
import com.alloy.chat.domain.repository.ConversationRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module @InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository
    @Binds abstract fun bindConversationRepository(impl: ConversationRepositoryImpl): ConversationRepository
}
