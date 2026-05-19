package com.nazare.assistant.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.nazare.assistant.common.NazareLog
import com.nazare.assistant.database.dao.ConversationDao
import com.nazare.assistant.database.dao.MessageDao
import com.nazare.assistant.database.dao.ProviderConfigDao
import com.nazare.assistant.database.dao.RequestLogDao
import com.nazare.assistant.database.dao.TokenBudgetDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        logger: NazareLog
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "nazare_assistant.db"
        )
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addMigrations(*AppMigrations.all())
            .apply {
                if (com.nazare.assistant.database.BuildConfig.DEBUG)
                    fallbackToDestructiveMigration()
            }
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    super.onOpen(db)
                    val cursor = db.query("PRAGMA journal_mode")
                    if (cursor.moveToFirst()) {
                        logger.d("DatabaseModule", "Journal mode: ${cursor.getString(0)}")
                    }
                    cursor.close()
                }
            })
            .build()
    }

    @Provides
    fun provideConversationDao(db: AppDatabase): ConversationDao = db.conversationDao()

    @Provides
    fun provideMessageDao(db: AppDatabase): MessageDao = db.messageDao()

    @Provides
    fun provideProviderConfigDao(db: AppDatabase): ProviderConfigDao = db.providerConfigDao()

    @Provides
    fun provideRequestLogDao(db: AppDatabase): RequestLogDao = db.requestLogDao()

    @Provides
    fun provideTokenBudgetDao(db: AppDatabase): TokenBudgetDao = db.tokenBudgetDao()
}
