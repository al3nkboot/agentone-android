package com.midroid.agentone.data.db

import kotlinx.coroutines.flow.Flow

class ConversationRepository(private val dao: ConversationDao) {

    val conversations: Flow<List<Conversation>> = dao.getAll()

    fun getMessages(conversationId: Long): Flow<List<Message>> =
        dao.getMessages(conversationId)

    fun getMostRecentConversation(): Flow<Conversation?> = dao.getMostRecent()

    suspend fun createConversation(title: String, model: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            Conversation(
                title = title,
                createdAt = now,
                updatedAt = now,
                model = model
            )
        )
    }

    suspend fun renameConversation(id: Long, title: String) {
        dao.updateTitle(id, title)
    }

    suspend fun deleteConversation(conversation: Conversation) {
        dao.deleteConversation(conversation)
    }

    suspend fun addMessage(conversationId: Long, role: String, content: String) {
        dao.insertMessage(
            Message(
                conversationId = conversationId,
                role = role,
                content = content
            )
        )
    }
}
