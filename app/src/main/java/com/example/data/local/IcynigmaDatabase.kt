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
    version = 7,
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE `memory_facts_v4_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `accountHandle` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `memory_facts_v4_new`
                        (`id`, `accountHandle`, `category`, `title`, `content`, `isPinned`, `updatedAt`)
                    SELECT `id`, 'guest', `category`, `title`, `content`, `isPinned`, `updatedAt`
                    FROM `memory_facts`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `memory_facts`")
                db.execSQL("ALTER TABLE `memory_facts_v4_new` RENAME TO `memory_facts`")

                db.execSQL(
                    """
                    CREATE TABLE `ai_session_memories_v4_new` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `accountHandle` TEXT NOT NULL,
                        `threadId` INTEGER NOT NULL,
                        `sessionTitle` TEXT NOT NULL,
                        `memoryKey` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `contextTags` TEXT NOT NULL,
                        `importanceScore` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `ai_session_memories_v4_new`
                        (`id`, `accountHandle`, `threadId`, `sessionTitle`, `memoryKey`, `summary`,
                         `contextTags`, `importanceScore`, `isPinned`, `createdAt`, `updatedAt`)
                    SELECT `id`, 'guest', `threadId`, `sessionTitle`, `memoryKey`, `summary`,
                           `contextTags`, `importanceScore`, `isPinned`, `createdAt`, `updatedAt`
                    FROM `ai_session_memories`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `ai_session_memories`")
                db.execSQL("ALTER TABLE `ai_session_memories_v4_new` RENAME TO `ai_session_memories`")
            }
        }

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

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `chat_threads` ADD COLUMN `accountHandle` TEXT NOT NULL DEFAULT 'guest'")
                db.execSQL("ALTER TABLE `memory_facts` ADD COLUMN `cloudDocumentId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `prompt_templates` ADD COLUMN `cloudDocumentId` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): IcynigmaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IcynigmaDatabase::class.java,
                    "icynigma_core.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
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
