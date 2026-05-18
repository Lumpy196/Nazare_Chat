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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConversationDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var conversationDao: ConversationDao
    private lateinit var messageDao: MessageDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        conversationDao = db.conversationDao()
        messageDao = db.messageDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `insert then getById returns entity`() = runTest {
        val conv = ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name)
        conversationDao.insert(conv)

        val result = conversationDao.getById("c1")
        assertNotNull(result)
        assertEquals("Test", result!!.title)
        assertEquals(ProviderId.DEEPSEEK.name, result.providerId)
    }

    @Test
    fun `getById returns null for missing id`() = runTest {
        val result = conversationDao.getById("nonexistent")
        assertNull(result)
    }

    @Test
    fun `insert REPLACE on same id updates fields`() = runTest {
        val conv = ConversationEntity("c1", "Original", 1000L, ProviderId.DEEPSEEK.name)
        conversationDao.insert(conv)

        val replaced = ConversationEntity("c1", "Updated", 2000L, "DEEPSEEK")
        conversationDao.insert(replaced)

        val result = conversationDao.getById("c1")
        assertNotNull(result)
        assertEquals("Updated", result!!.title)
        assertEquals(2000L, result.updatedAt)
        assertEquals("DEEPSEEK", result.providerId)
    }

    @Test
    fun `REPLACE on existing conversation does NOT cascade delete messages`() = runTest {
        val conv = ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name)
        conversationDao.insert(conv)
        messageDao.insert(MessageEntity("m1", "c1", "user", "Hello", "success", 1000L))

        // This simulates the bug from Week 2 Day 1: using insert(REPLACE) to update timestamp
        conversationDao.insert(conv.copy(updatedAt = 2000L))

        val messages = messageDao.getByConversationOnce("c1")
        assertTrue("messages were cascade-deleted by REPLACE — use update() instead", messages.isNotEmpty())
        assertEquals("Hello", messages[0].content)
    }

    @Test
    fun `update modifies existing entity without deleting related rows`() = runTest {
        val conv = ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name)
        conversationDao.insert(conv)
        messageDao.insert(MessageEntity("m1", "c1", "user", "Hello", "success", 1000L))

        conversationDao.update(conv.copy(updatedAt = 2000L, title = "Modified"))

        val result = conversationDao.getById("c1")
        assertEquals("Modified", result!!.title)
        assertEquals(2000L, result.updatedAt)

        val messages = messageDao.getByConversationOnce("c1")
        assertTrue(messages.isNotEmpty())
    }

    @Test
    fun `deleteById removes entity`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        conversationDao.deleteById("c1")

        val result = conversationDao.getById("c1")
        assertNull(result)
    }

    @Test
    fun `deleteById cascades to messages`() = runTest {
        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        messageDao.insert(MessageEntity("m1", "c1", "user", "Hello", "success", 1000L))

        conversationDao.deleteById("c1")

        val messages = messageDao.getByConversationOnce("c1")
        assertTrue(messages.isEmpty())
    }

    @Test
    fun `getRecent returns most recently updated`() = runTest {
        conversationDao.insert(ConversationEntity("older", "Older", 1000L, ProviderId.DEEPSEEK.name))
        conversationDao.insert(ConversationEntity("newer", "Newer", 3000L, "DEEPSEEK"))

        val recent = conversationDao.getRecent()
        assertNotNull(recent)
        assertEquals("newer", recent!!.id)
    }

    @Test
    fun `getRecent returns null when empty`() = runTest {
        val recent = conversationDao.getRecent()
        assertNull(recent)
    }

    @Test
    fun `getAll flow emits on insert`() = runTest {
        val initial = conversationDao.getAll().first()
        assertTrue(initial.isEmpty())

        conversationDao.insert(ConversationEntity("c1", "Test", 1000L, ProviderId.DEEPSEEK.name))
        val afterInsert = conversationDao.getAll().first()
        assertEquals(1, afterInsert.size)
    }
}
