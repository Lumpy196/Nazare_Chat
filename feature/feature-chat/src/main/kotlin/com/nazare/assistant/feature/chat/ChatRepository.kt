package com.nazare.assistant.feature.chat

import android.util.Log
import com.nazare.assistant.common.LogTags
import com.nazare.assistant.common.Result
import com.nazare.assistant.database.dao.ConversationDao
import com.nazare.assistant.database.dao.MessageDao
import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.database.entity.MessageEntity
import com.nazare.assistant.model.ChatEvent
import com.nazare.assistant.model.ChatMessage
import com.nazare.assistant.model.ChatRequest
import com.nazare.assistant.model.ChatResult
import com.nazare.assistant.model.ProviderId
import com.nazare.assistant.network.ChatException
import com.nazare.assistant.network.ErrorMapper
import com.nazare.assistant.network.ProviderFactory
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val providerFactory: ProviderFactory,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao
) {

    suspend fun sendMessage(
        conversationId: String,
        providerId: ProviderId,
        request: ChatRequest,
        userMessageId: String
    ): Result<ChatResult> {
        val userContent = request.messages.last().content
        return try {
            // 1. Persist user message as SENDING
            messageDao.insert(
                MessageEntity(
                    id = userMessageId,
                    conversationId = conversationId,
                    role = "user",
                    content = userContent,
                    status = "sending",
                    createdAt = System.currentTimeMillis()
                )
            )

            // 2. Call provider API
            val provider = providerFactory.select(providerId)
            val result = provider.nonStreamChat(request)
            Log.d(LogTags.API, "apiResponse: endpoint=${providerId.name}/chat, status=success, bodyLength=${result.message.content.length}")

            // 3. Update user message to SUCCESS
            messageDao.update(userMessageId, userContent, "success")

            // 4. Persist assistant message
            messageDao.insert(
                MessageEntity(
                    id = result.message.id,
                    conversationId = conversationId,
                    role = "assistant",
                    content = result.message.content,
                    status = "success",
                    createdAt = System.currentTimeMillis()
                )
            )

            // 5. Update conversation timestamp (use update, not insert, to avoid
            //    REPLACE triggering ON DELETE CASCADE on messages)
            conversationDao.getById(conversationId)?.let { conv ->
                conversationDao.update(conv.copy(updatedAt = System.currentTimeMillis()))
            }

            Result.Success(result)
        } catch (e: Exception) {
            // 6. On failure, update user message to ERROR
            Log.d(LogTags.API, "apiResponse: endpoint=${providerId.name}/chat, status=error, error=${e.message}")
            messageDao.update(userMessageId, userContent, "error")
            val chatError = ErrorMapper.map(e)
            Result.Error(ChatException(chatError))
        }
    }

    fun streamMessage(providerId: ProviderId, request: ChatRequest): Flow<ChatEvent> {
        val provider = providerFactory.select(providerId)
        return provider.streamChat(request)
    }

    /** Returns the other registered provider, or null if only one is available. */
    fun fallbackProviderId(primary: ProviderId): ProviderId? {
        val other = when (primary) {
            ProviderId.COPILOT -> ProviderId.DEEPSEEK
            ProviderId.DEEPSEEK -> ProviderId.ZHIPU
            ProviderId.ZHIPU -> ProviderId.CLAUDE
            ProviderId.CLAUDE -> ProviderId.DEEPSEEK
        }
        return if (providerFactory.hasProvider(other)) other else null
    }

    /**
     * Attempts a non-streaming call via [fallbackProviderId].
     * Returns null if no fallback is available or if the fallback also fails.
     */
    suspend fun tryFallbackNonStream(
        fallbackId: ProviderId,
        request: ChatRequest
    ): ChatResult? {
        return try {
            val provider = providerFactory.select(fallbackId)
            val result = provider.nonStreamChat(request)
            Log.d(LogTags.API, "apiResponse: endpoint=${fallbackId.name}/chat (fallback), status=success, bodyLength=${result.message.content.length}")
            result
        } catch (e: Exception) {
            Log.d(LogTags.API, "apiResponse: endpoint=${fallbackId.name}/chat (fallback), status=error, error=${e.message}")
            null
        }
    }

    suspend fun persistUserMessage(
        messageId: String,
        conversationId: String,
        content: String,
        status: String = "sending"
    ) {
        messageDao.insert(
            MessageEntity(
                id = messageId,
                conversationId = conversationId,
                role = "user",
                content = content,
                status = status,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun persistAssistantMessage(
        messageId: String,
        conversationId: String,
        content: String,
        status: String = "success"
    ) {
        messageDao.insert(
            MessageEntity(
                id = messageId,
                conversationId = conversationId,
                role = "assistant",
                content = content,
                status = status,
                createdAt = System.currentTimeMillis()
            )
        )
        conversationDao.getById(conversationId)?.let { conv ->
            conversationDao.update(conv.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun markUserMessageSent(messageId: String, content: String) {
        messageDao.update(messageId, content, "success")
    }

    suspend fun markUserMessageFailed(messageId: String, content: String) {
        messageDao.update(messageId, content, "error")
    }

    suspend fun createConversation(
        providerId: ProviderId,
        title: String = ChatConstants.DEFAULT_CONVERSATION_TITLE
    ): ConversationEntity {
        val conversation = ConversationEntity(
            id = java.util.UUID.randomUUID().toString(),
            title = title,
            updatedAt = System.currentTimeMillis(),
            providerId = providerId.name
        )
        conversationDao.insert(conversation)
        return conversation
    }

    suspend fun loadMessages(conversationId: String): List<ChatMessage> =
        messageDao.getByConversationOnce(conversationId).map { it.toChatMessage() }

    suspend fun getRecentConversation(): ConversationEntity? =
        conversationDao.getRecent()

    suspend fun getConversation(id: String): ConversationEntity? =
        conversationDao.getById(id)

    suspend fun deleteConversation(id: String) {
        conversationDao.deleteById(id)
    }

    suspend fun conversationExists(id: String): Boolean =
        conversationDao.getById(id) != null

    suspend fun getRecentConversationWithMessages(): Pair<ConversationEntity?, List<ChatMessage>> {
        val conv = conversationDao.getRecent()
        val messages = if (conv != null) loadMessages(conv.id) else emptyList()
        return conv to messages
    }
}
