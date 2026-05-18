package com.nazare.assistant.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nazare.assistant.database.AppDatabase
import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.database.entity.MessageEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MessageDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var messageDao: MessageDao
    private lateinit var conversationDao: ConversationDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        messageDao = db.messageDao()
        conversationDao = db.conversationDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `insert then getByConversationOnce returns messages ASC by createdAt`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        messageDao.insert(MessageEntity("m2", "c1", "user", "Second", "success", 2000L))
        messageDao.insert(MessageEntity("m1", "c1", "user", "First", "success", 1000L))

        val messages = messageDao.getByConversationOnce("c1")
        assertEquals(2, messages.size)
        assertEquals("First", messages[0].content)
        assertEquals("Second", messages[1].content)
    }

    @Test
    fun `insert REPLACE on same id updates row`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        messageDao.insert(MessageEntity("m1", "c1", "user", "Original", "sending", 1000L))
        messageDao.insert(MessageEntity("m1", "c1", "user", "Updated", "success", 1000L))

        val messages = messageDao.getByConversationOnce("c1")
        assertEquals(1, messages.size)
        assertEquals("Updated", messages[0].content)
        assertEquals("success", messages[0].status)
    }

    @Test
    fun `update modifies content and status by id`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        messageDao.insert(MessageEntity("m1", "c1", "user", "Hello", "sending", 1000L))

        messageDao.update("m1", "Hello", "success")

        val messages = messageDao.getByConversationOnce("c1")
        assertEquals("success", messages[0].status)
    }

    @Test
    fun `getByConversationOnce returns empty for missing conversation`() = runTest {
        val messages = messageDao.getByConversationOnce("nonexistent")
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `deleteByConversation removes all messages for that conversation`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        conversationDao.insert(ConversationEntity("c2", "Other", 1000L, "DEEPSEEK"))
        messageDao.insert(MessageEntity("m1", "c1", "user", "A", "success", 1000L))
        messageDao.insert(MessageEntity("m2", "c1", "user", "B", "success", 2000L))
        messageDao.insert(MessageEntity("m3", "c2", "user", "C", "success", 3000L))

        messageDao.deleteByConversation("c1")

        assertTrue(messageDao.getByConversationOnce("c1").isEmpty())
        assertEquals(1, messageDao.getByConversationOnce("c2").size)
    }

    @Test
    fun `getByConversation flow emits on insert`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))

        val initial = messageDao.getByConversation("c1").first()
        assertTrue(initial.isEmpty())

        messageDao.insert(MessageEntity("m1", "c1", "user", "Hello", "success", 1000L))
        val afterInsert = messageDao.getByConversation("c1").first()
        assertEquals(1, afterInsert.size)
    }
}
