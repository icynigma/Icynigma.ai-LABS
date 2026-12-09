package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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
        McpConnectorEntity::class
    ],
    version = 3,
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

    companion object {
        @Volatile
        private var INSTANCE: IcynigmaDatabase? = null

        fun getInstance(context: Context): IcynigmaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IcynigmaDatabase::class.java,
                    "icynigma_core.db"
                )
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

                memoryDao.insertFact(
                    MemoryFactEntity(
                        category = "Profile",
                        title = "Iconic Media Entertainment (IME) • Iconic.ice",
                        content = "Icynigma.ai [R.I] Systems v2.1 FROSTBITE — built by Inolofatseng Mokgoko (Iconic.ice) under Iconic Media Entertainment. Intelligence, gone rogue.",
                        isPinned = true
                    )
                )
                memoryDao.insertFact(
                    MemoryFactEntity(
                        category = "2026 Context",
                        title = "Temporal Grounding — December 2026",
                        content = "Current operating timeline is December 2026 (v2.1 FROSTBITE). Prioritize current 2026 affairs, live web research when needed, and modern software/AI standards.",
                        isPinned = true
                    )
                )
                memoryDao.insertFact(
                    MemoryFactEntity(
                        category = "R.I System",
                        title = "The 5-Mind [R.I] Crew & Switchboard",
                        content = "Crew: THE ORACLE (Icynigma.ai), THE ROGUE (icynigma-ri), THE FORGE (icynigma-ri-coder), THE EYE (icynigma-ri-vision), THE PULSE (icynigma-ri-pulse). Fallback: Pulse -> Rogue -> Oracle -> Gemini Free Tier.",
                        isPinned = true
                    )
                )

                ggufDao.insertModel(
                    GgufModelEntity(
                        name = "inomokgoko-icynigma.ai-q4_k_m.gguf",
                        fileUri = "loci://inomokgoko/icynigma.ai",
                        sizeLabel = "2.1 GB (inomokgoko Default)",
                        quantization = "Q4_K_M",
                        isConfiguredDefault = true
                    )
                )
                ggufDao.insertModel(
                    GgufModelEntity(
                        name = "inomokgoko-icynigma-ri-2.1-q4_k_m.gguf",
                        fileUri = "loci://inomokgoko/icynigma-ri:2.1",
                        sizeLabel = "2.1 GB (inomokgoko Crew)",
                        quantization = "Q4_K_M",
                        isConfiguredDefault = false
                    )
                )
                ggufDao.insertModel(
                    GgufModelEntity(
                        name = "Qwen2.5-7B-Instruct-Q4_K_M.gguf",
                        fileUri = "catalog://qwen2.5-7b-instruct-q4_k_m",
                        sizeLabel = "4.68 GB (Secondary Fallback)",
                        quantization = "Q4_K_M",
                        isConfiguredDefault = false
                    )
                )

                val initialThreadId = chatDao.insertThread(
                    ChatThreadEntity(
                        title = "R.I Command Session"
                    )
                )
                sessionMemoryDao.insertOrUpdateMemory(
                    AiSessionMemoryEntity(
                        threadId = initialThreadId,
                        sessionTitle = "R.I Command Session",
                        memoryKey = "boot_context",
                        summary = "Initialized R.I Command Session with inomokgoko/icynigma.ai primary routing and November 2026 temporal anchor.",
                        contextTags = "boot,routing,2026",
                        importanceScore = 4,
                        isPinned = true
                    )
                )
            }
        }
    }
}
