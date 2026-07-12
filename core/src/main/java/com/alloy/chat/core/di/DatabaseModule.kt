package com.alloy.chat.core.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.alloy.chat.core.database.AlloyDatabase
import com.alloy.chat.core.database.dao.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE cached_models ADD COLUMN detected_brand TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN attachments TEXT NOT NULL DEFAULT '[]'")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN folder_name TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE conversations ADD COLUMN sort_order INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE conversations ADD COLUMN is_pinned INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN parts_json TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE cached_models ADD COLUMN service_type TEXT NOT NULL DEFAULT 'chat'")
        db.execSQL("ALTER TABLE cached_models ADD COLUMN input_modalities TEXT NOT NULL DEFAULT 'text'")
        db.execSQL("ALTER TABLE cached_models ADD COLUMN output_modalities TEXT NOT NULL DEFAULT 'text'")
        db.execSQL("ALTER TABLE cached_models ADD COLUMN abilities TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE cached_models SET input_modalities = CASE WHEN supports_vision = 1 THEN 'text,image' ELSE 'text' END")
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AlloyDatabase =
        Room.databaseBuilder(context, AlloyDatabase::class.java, "alloy.db")
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideConversationDao(db: AlloyDatabase) = db.conversationDao()
    @Provides fun provideMessageDao(db: AlloyDatabase) = db.messageDao()
    @Provides fun provideMemoryCardDao(db: AlloyDatabase) = db.memoryCardDao()
    @Provides fun provideProviderConfigDao(db: AlloyDatabase) = db.providerConfigDao()
    @Provides fun provideCachedModelDao(db: AlloyDatabase) = db.cachedModelDao()
    @Provides fun provideDebateDao(db: AlloyDatabase) = db.debateDao()
    @Provides fun provideDebateParticipantDao(db: AlloyDatabase) = db.debateParticipantDao()
}
