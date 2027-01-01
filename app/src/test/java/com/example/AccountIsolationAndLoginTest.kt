package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChatMessageEntity
import com.example.data.local.IcynigmaDatabase
import com.example.data.local.IcynigmaRepository
import com.example.firebase.CloudMemoryFact
import com.example.firebase.CloudPromptTemplate
import com.example.firebase.FirestoreCloudSchema
import com.example.ui.AppUiState
import com.example.ui.screens.LoginScreen
import com.example.ui.theme.IcynigmaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountIsolationAndLoginTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repositoryKeepsThreadsAndMessagesWithinTheirAccount() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        try {
            val repository = IcynigmaRepository(db)
            val aliceThreadId = repository.createThread("Alice's notes", "alice")
            val bobThreadId = repository.createThread("Bob's notes", "bob")
            val messageId = repository.insertMessage(
                ChatMessageEntity(threadId = aliceThreadId, role = "user", content = "private"),
                "alice"
            )

            assertEquals(listOf(aliceThreadId), repository.observeThreads("alice").first().map { it.id })
            assertEquals(listOf(bobThreadId), repository.observeThreads("bob").first().map { it.id })
            assertEquals(
                listOf("private"),
                repository.getMessagesSnapshot(aliceThreadId, "alice").map { it.content }
            )
            assertTrue(repository.getMessagesSnapshot(aliceThreadId, "bob").isEmpty())
            repository.updateMessage(messageId, "cross-account update", null, null, "bob")
            assertEquals(
                listOf("private"),
                repository.getMessagesSnapshot(aliceThreadId, "alice").map { it.content }
            )

            val rejected = runCatching {
                repository.insertMessage(
                    ChatMessageEntity(threadId = aliceThreadId, role = "user", content = "cross-account"),
                    "bob"
                )
            }.isFailure
            assertTrue(rejected)

            repository.deleteThread(aliceThreadId, "bob")
            assertEquals(listOf(aliceThreadId), repository.observeThreads("alice").first().map { it.id })
        } finally {
            db.close()
        }
    }

    @Test
    fun cloudRestoreRetainsDocumentIdsForFutureSyncs() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = IcynigmaDatabase.createInMemory(context)
        try {
            val repository = IcynigmaRepository(db)
            repository.mergeCloudMemories(
                "alice",
                listOf(CloudMemoryFact(id = "mem_remote_42", title = "Idea", content = "Keep this id"))
            )
            repository.mergeCloudPromptTemplates(
                listOf(CloudPromptTemplate(id = "tpl_remote_21", title = "Plan", content = "Keep this id"))
            )

            val memory = repository.getFactsForAccountSnapshot("alice").single()
            val template = repository.getAllTemplatesSnapshot().single()
            assertEquals("mem_remote_42", memory.cloudDocumentId)
            assertEquals("tpl_remote_21", template.cloudDocumentId)
            assertEquals(
                "mem_remote_42",
                FirestoreCloudSchema.fromEntity(memory, "uid").id
            )
            assertEquals(
                "tpl_remote_21",
                FirestoreCloudSchema.fromEntity(template, "uid").id
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun migrationThreeToFourPreservesMemoriesAndScopesThemToGuest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_3_4_memory_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `memory_facts` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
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
                            CREATE TABLE `ai_session_memories` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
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
                            "INSERT INTO `memory_facts` (`category`, `title`, `content`, `isPinned`, `updatedAt`) " +
                                "VALUES ('Vault', 'Legacy', 'Preserve this fact', 1, 7)"
                        )
                        db.execSQL(
                            "INSERT INTO `ai_session_memories` (`threadId`, `sessionTitle`, `memoryKey`, `summary`, " +
                                "`contextTags`, `importanceScore`, `isPinned`, `createdAt`, `updatedAt`) " +
                                "VALUES (5, 'Legacy thread', 'key', 'Preserve this summary', '', 3, 0, 6, 7)"
                        )
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )
        val supportDb = helper.writableDatabase

        IcynigmaDatabase.MIGRATION_3_4.migrate(supportDb)

        supportDb.query("SELECT id, accountHandle, content FROM memory_facts").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("guest", cursor.getString(1))
            assertEquals("Preserve this fact", cursor.getString(2))
        }
        supportDb.query("SELECT id, accountHandle, summary FROM ai_session_memories").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1L, cursor.getLong(0))
            assertEquals("guest", cursor.getString(1))
            assertEquals("Preserve this summary", cursor.getString(2))
        }
        helper.close()
        dbFile.delete()
    }

    @Test
    fun migrationSixToSevenPreservesLegacyRowsAndAssignsThemToGuest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_6_7_privacy_test.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `chat_threads` (
                                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                `title` TEXT NOT NULL,
                                `updatedAt` INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            CREATE TABLE `memory_facts` (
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
                            CREATE TABLE `prompt_templates` (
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
                        db.execSQL("INSERT INTO `chat_threads` (`title`, `updatedAt`) VALUES ('Legacy', 10)")
                        db.execSQL(
                            "INSERT INTO `memory_facts` (`accountHandle`, `category`, `title`, `content`, `isPinned`, `updatedAt`) " +
                                "VALUES ('alice', 'Vault', 'Legacy fact', 'Preserve me', 1, 10)"
                        )
                        db.execSQL(
                            "INSERT INTO `prompt_templates` (`title`, `category`, `content`, `isPreset`, `createdAt`, `updatedAt`) " +
                                "VALUES ('Legacy template', 'Custom', 'Preserve me', 0, 10, 10)"
                        )
                    }

                    override fun onUpgrade(
                        db: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int
                    ) = Unit
                })
                .build()
        )
        val supportDb = helper.writableDatabase

        IcynigmaDatabase.MIGRATION_6_7.migrate(supportDb)

        supportDb.query("SELECT title, accountHandle FROM chat_threads").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Legacy", cursor.getString(0))
            assertEquals("guest", cursor.getString(1))
        }
        supportDb.query("SELECT content, cloudDocumentId FROM memory_facts").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Preserve me", cursor.getString(0))
            assertEquals("", cursor.getString(1))
        }
        supportDb.query("SELECT content, cloudDocumentId FROM prompt_templates").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Preserve me", cursor.getString(0))
            assertEquals("", cursor.getString(1))
        }
        helper.close()
        dbFile.delete()
    }

    @Test
    fun loginPageOffersGoogleLocalAndOfflinePaths() {
        var localProfileOpened = false
        composeRule.setContent {
            IcynigmaTheme(themePresetId = "void_obsidian") {
                LoginScreen(
                    state = AppUiState(),
                    onGoogleAuthSuccess = {},
                    onGoogleAuthError = {},
                    onGoogleSignedOut = {},
                    onOpenLocalProfile = { localProfileOpened = true },
                    onContinue = {}
                )
            }
        }

        composeRule.onNodeWithTag("login_scroll_area")
            .performScrollToNode(hasTestTag("login_google_button"))
        composeRule.onNodeWithTag("login_google_button").assertIsDisplayed()
        composeRule.onNodeWithTag("login_scroll_area")
            .performScrollToNode(hasTestTag("login_local_profile_button"))
        composeRule.onNodeWithTag("login_local_profile_button").performClick()
        assertTrue(localProfileOpened)
        composeRule.onNodeWithTag("login_scroll_area")
            .performScrollToNode(hasTestTag("login_offline_button"))
        composeRule.onNodeWithTag("login_offline_button").assertIsDisplayed()
    }
}
