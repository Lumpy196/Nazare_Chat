package com.nazare.assistant.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.nazare.assistant.database.dao.ConversationDao
import com.nazare.assistant.database.dao.MessageDao
import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.database.dao.RequestLogDao
import com.nazare.assistant.database.dao.TokenBudgetDao
import com.nazare.assistant.database.entity.ConversationEntity
import com.nazare.assistant.database.entity.MessageEntity
import com.nazare.assistant.database.entity.ProviderConfigEntity
import com.nazare.assistant.database.entity.RequestLogEntity
import com.nazare.assistant.database.entity.TokenBudgetEntity

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ProviderConfigEntity::class,
        RequestLogEntity::class,
        TokenBudgetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun providerConfigDao(): ProviderConfigDao
    abstract fun requestLogDao(): RequestLogDao
    abstract fun tokenBudgetDao(): TokenBudgetDao
}
