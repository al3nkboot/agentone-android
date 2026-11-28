package com.midroid.agentone

import androidx.room.Room
import com.midroid.agentone.data.db.AppDatabase
import com.midroid.agentone.data.db.Conversation
import com.midroid.agentone.data.db.ConversationDao
import com.midroid.agentone.data.db.Message
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConversationDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: ConversationDao

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.conversationDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert conversation and messages`() = runBlocking {
        val conversationId = dao.insertConversation(
            Conversation(title = "Test chat", model = "openrouter/auto")
        )

        dao.insertMessage(
            Message(conversationId = conversationId, role = "user", content = "Hello")
        )
        dao.insertMessage(
            Message(conversationId = conversationId, role = "assistant", content = "Hi!")
        )

        val messages = dao.getMessages(conversationId).first()
        assertEquals(2, messages.size)
        assertEquals("user", messages[0].role)
        assertEquals("Hello", messages[0].content)
        assertEquals("assistant", messages[1].role)
    }

    @Test
    fun `rename conversation updates title`() = runBlocking {
        val conversationId = dao.insertConversation(
            Conversation(title = "Old title", model = "openrouter/auto")
        )

        dao.updateTitle(conversationId, "New title")

        val updated = dao.getAll().first().first()
        assertEquals("New title", updated.title)
    }

    @Test
    fun `most recent conversation uses id to break timestamp ties`() = runBlocking {
        val firstId = dao.insertConversation(
            Conversation(title = "", model = "openrouter/auto", createdAt = 1, updatedAt = 10)
        )
        val secondId = dao.insertConversation(
            Conversation(title = "", model = "openrouter/auto", createdAt = 1, updatedAt = 10)
        )

        assertEquals(secondId, dao.getMostRecent().first()?.id)
        assertEquals(listOf(secondId, firstId), dao.getAll().first().map { it.id })
    }

    @Test
    fun `delete conversation cascades messages`() = runBlocking {
        val conversationId = dao.insertConversation(
            Conversation(title = "To delete", model = "openrouter/auto")
        )
        dao.insertMessage(
            Message(conversationId = conversationId, role = "user", content = "Bye")
        )

        val conversation = dao.getAll().first().first()
        dao.deleteConversation(conversation)

        val conversations = dao.getAll().first()
        val messages = dao.getMessages(conversationId).first()
        assertTrue(conversations.isEmpty())
        assertTrue(messages.isEmpty())
    }
}
