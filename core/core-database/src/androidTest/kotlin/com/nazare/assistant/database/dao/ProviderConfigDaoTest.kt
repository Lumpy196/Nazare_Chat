package com.nazare.assistant.database.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nazare.assistant.database.AppDatabase
import com.nazare.assistant.database.entity.ProviderConfigEntity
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
class ProviderConfigDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: ProviderConfigDao

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        dao = db.providerConfigDao()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `insert then getById returns entity`() = runTest {
        val config = ProviderConfigEntity("DEEPSEEK", "gpt-4.1", 0.7, 0.9, 4096)
        dao.insert(config)

        val result = dao.getById("DEEPSEEK")
        assertNotNull(result)
        assertEquals("gpt-4.1", result!!.model)
        assertEquals(0.7, result.temperature, 0.001)
        assertEquals(0.9, result.topP, 0.001)
        assertEquals(4096, result.maxTokens)
    }

    @Test
    fun `getById returns null for missing id`() = runTest {
        assertNull(dao.getById("UNKNOWN"))
    }

    @Test
    fun `insert REPLACE on same id updates config`() = runTest {
        dao.insert(ProviderConfigEntity("DEEPSEEK", "gpt-4.1", 0.7, 0.9, 4096))
        dao.insert(ProviderConfigEntity("DEEPSEEK", "gpt-4o", 0.5, 0.8, 8192))

        val result = dao.getById("DEEPSEEK")
        assertNotNull(result)
        assertEquals("gpt-4o", result!!.model)
        assertEquals(0.5, result.temperature, 0.001)
        assertEquals(8192, result.maxTokens)
    }

    @Test
    fun `getAll flow emits on insert`() = runTest {
        val initial = dao.getAll().first()
        assertTrue(initial.isEmpty())

        dao.insert(ProviderConfigEntity("DEEPSEEK", "gpt-4.1", 0.7, 0.9, 4096))
        val afterInsert = dao.getAll().first()
        assertEquals(1, afterInsert.size)
    }
}
