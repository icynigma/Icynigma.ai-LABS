package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ImeAccountEntity::class,
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        MemoryFactEntity::class,
        AiSessionMemoryEntity::class,
        UserPreferencesEntity::class,
        GgufModelEntity::class,
        McpConnectorEntity::class,
        PromptTemplateEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class IcynigmaDatabase : RoomDatabase() {
    abstract fun imeAccountDao(): ImeAccountDao
    abstract fun chatDao(): ChatDao
    abstract fun memoryDao(): MemoryDao
    abstract fun aiSessionMemoryDao(): AiSessionMemoryDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun ggufDao(): GgufDao
    abstract fun mcpDao(): McpDao
    abstract fun promptTemplateDao(): PromptTemplateDao

    companion object {
        @Volatile
        private var INSTANCE: IcynigmaDatabase? = null

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `prompt_templates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `isPreset` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `identityRole` TEXT NOT NULL DEFAULT 'GENERAL'")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `sha256` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `ggufVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `tensorCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `fileSizeBytes` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `isVerified` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `contextLength` INTEGER NOT NULL DEFAULT 4096")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `lastError` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `gguf_models` ADD COLUMN `lastLoadedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): IcynigmaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IcynigmaDatabase::class.java,
                    "icynigma_core.db"
                )
                    .addMigrations(MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(true)
                    .addCallback(SeedCallback())
                    .build()
                    .also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): IcynigmaDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                IcynigmaDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }

    private class SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val instance = INSTANCE ?: return
            CoroutineScope(Dispatchers.IO).launch {
                val memoryDao = instance.memoryDao()
                val sessionMemoryDao = instance.aiSessionMemoryDao()
                val userPrefsDao = instance.userPreferencesDao()
                val ggufDao = instance.ggufDao()
                val chatDao = instance.chatDao()

                userPrefsDao.upsertPreferences(UserPreferencesEntity())

                ggufDao.insertModel(
                    GgufModelEntity(
                        name = "inomokgoko-icynigma.ai-q4_k_m.gguf",
                        fileUri = "loci://inomokgoko/icynigma.ai",
                        sizeLabel = "2.1 GB (Default Companion)",
                        quantization = "Q4_K_M",
                        isConfiguredDefault = true
                    )
                )
                ggufDao.insertModel(
                    GgufModelEntity(
                        name = "Qwen2.5-7B-Instruct-Q4_K_M.gguf",
                        fileUri = "catalog://qwen2.5-7b-instruct-q4_k_m",
                        sizeLabel = "4.68 GB (Open-Weight)",
                        quantization = "Q4_K_M",
                        isConfiguredDefault = false
                    )
                )

                chatDao.insertThread(
                    ChatThreadEntity(
                        title = "Welcome"
                    )
                )

                val promptTemplateDao = instance.promptTemplateDao()
                if (promptTemplateDao.countTemplates() == 0) {
                    promptTemplateDao.insertTemplates(IcynigmaRepository.defaultPromptTemplates())
                }
            }
        }
    }
}
