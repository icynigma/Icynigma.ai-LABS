package com.example

import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import com.example.firebase.CloudChatThread
import com.example.firebase.CloudMemoryFact
import com.example.firebase.CloudPromptTemplate
import com.example.firebase.CloudUserProfile
import com.example.firebase.FirestoreCloudSchema
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.PropertyName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreCloudSchemaTest {

    @Test
    fun profileMaps_enforceSchemaAndOmitNullEmail() {
        val profileNoEmail = CloudUserProfile(
            userId = "uid_123",
            displayName = "Alex",
            email = null,
            avatarId = 99L, // clamped to 8
            selectedModelId = "inomokgoko/icynigma.ai",
            themePresetId = "unknown_theme", // sanitized to void_obsidian
            hackerThemeEnabled = true,
            webSearchEnabled = false,
            voiceAutoSpeak = true,
            geminiFallbackEnabled = true
        )

        val createMap = profileNoEmail.toCreateMap("uid_123")
        assertFalse(createMap.containsKey("email"))
        assertFalse(createMap.containsKey("id"))
        assertEquals("uid_123", createMap["userId"])
        assertEquals(8L, createMap["avatarId"])
        assertEquals("void_obsidian", createMap["themePresetId"])
        assertTrue(createMap["createdAt"] is FieldValue)
        assertTrue(createMap["updatedAt"] is FieldValue)

        val updateMap = profileNoEmail.toUpdateMap()
        assertFalse(updateMap.containsKey("userId"))
        assertFalse(updateMap.containsKey("createdAt"))
        assertTrue(updateMap["updatedAt"] is FieldValue)
    }

    @Test
    fun templateAndMemoryMaps_matchFirestoreRulesBounds() {
        val tplEntity = PromptTemplateEntity(
            id = 42L,
            title = "A".repeat(100),
            category = "unsupported",
            content = "B".repeat(3000),
            isPreset = false
        )
        val cloudTpl = FirestoreCloudSchema.fromEntity(tplEntity, "uid_abc")
        assertEquals("tpl_42", cloudTpl.id)
        val tplCreate = cloudTpl.toCreateMap("uid_abc")
        assertFalse(tplCreate.containsKey("id"))
        assertEquals("uid_abc", tplCreate["userId"])
        assertEquals(64, (tplCreate["title"] as String).length)
        assertEquals("Custom", tplCreate["category"])
        assertEquals(2500, (tplCreate["content"] as String).length)

        val tplUpdate = cloudTpl.toUpdateMap()
        assertFalse(tplUpdate.containsKey("createdAt"))
        assertFalse(tplUpdate.containsKey("userId"))

        val memEntity = MemoryFactEntity(
            id = 7L,
            accountHandle = "alex",
            category = "Vault",
            title = "Project Goal",
            content = "Build reliable Android AI sync.",
            isPinned = true
        )
        val cloudMem = FirestoreCloudSchema.fromEntity(memEntity, "uid_abc")
        assertEquals("mem_7", cloudMem.id)
        val memCreate = cloudMem.toCreateMap("uid_abc")
        assertFalse(memCreate.containsKey("id"))
        assertEquals("Vault", memCreate["category"])
        assertEquals(true, memCreate["isPinned"])
    }

    @Test
    fun isPrefixedBooleans_preservePropertyNameAnnotations() {
        val tplGetter = CloudPromptTemplate::class.java.getMethod("isPreset")
        val memGetter = CloudMemoryFact::class.java.getMethod("isPinned")
        assertEquals("isPreset", tplGetter.getAnnotation(PropertyName::class.java)?.value)
        assertEquals("isPinned", memGetter.getAnnotation(PropertyName::class.java)?.value)
        assertNotNull(tplGetter.getAnnotation(PropertyName::class.java))
        assertNotNull(memGetter.getAnnotation(PropertyName::class.java))
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankPromptTemplate_isRejectedBeforeFirestoreWrite() {
        CloudPromptTemplate(
            userId = "uid_abc",
            title = "   ",
            category = "Custom",
            content = "Valid content"
        ).toCreateMap("uid_abc")
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankMemoryFact_isRejectedBeforeFirestoreWrite() {
        CloudMemoryFact(
            userId = "uid_abc",
            category = "Vault",
            title = "Title",
            content = "\n   \t"
        ).toUpdateMap()
    }

    @Test
    fun threadAndMessageMaps_clampSummaryAndOmitBlankOptionalFields() {
        val thread = CloudChatThread(
            id = "thread_10",
            userId = "uid_1",
            title = "Session ".repeat(30),
            messageCount = -5L,
            lastMessagePreview = "   "
        )
        val threadCreate = thread.toCreateMap("uid_1")
        assertEquals(120, (threadCreate["title"] as String).length)
        assertEquals(0L, threadCreate["messageCount"])
        assertFalse(threadCreate.containsKey("lastMessagePreview"))
        assertFalse(threadCreate.containsKey("id"))

        val msg = FirestoreCloudSchema.fromEntity(
            ChatMessageEntity(
                id = 12L,
                threadId = 10L,
                role = "USER",
                content = "Hello cloud sync",
                providerTag = "",
                attachmentName = "notes.txt"
            ),
            ownerUid = "uid_1"
        )
        val msgCreate = msg.toCreateMap("uid_1")
        assertEquals("user", msgCreate["role"])
        assertFalse(msgCreate.containsKey("providerTag"))
        assertEquals("notes.txt", msgCreate["attachmentName"])
    }

    @Test
    fun roleAndPrefsAndDigestHelpers_sanitizeSafely() {
        assertEquals("assistant", FirestoreCloudSchema.sanitizeRole("ADMIN"))
        assertEquals("user", FirestoreCloudSchema.sanitizeRole(" User "))
        assertEquals("badprefix_0", FirestoreCloudSchema.toSafeDocId("bad!prefix", -5L))
        assertEquals("doc_0", FirestoreCloudSchema.toSafeDocId("!!!", -5L))

        val mapped = FirestoreCloudSchema.profileFromPrefs(
            prefs = AppPreferences(themePresetId = "cryo_frost_glass"),
            ownerUid = "uid_1",
            displayName = "Operator",
            email = "op@example.com",
            avatarId = 4
        )
        assertEquals("cryo_frost_glass", mapped.themePresetId)
        assertEquals("op@example.com", mapped.email)
        assertEquals(4L, mapped.avatarId)

        val d1 = FirestoreCloudSchema.computeSyncDigest("uid_1", mapped, emptyList(), emptyList())
        val d2 = FirestoreCloudSchema.computeSyncDigest("uid_1", mapped, emptyList(), emptyList())
        val d3 = FirestoreCloudSchema.computeSyncDigest(
            "uid_1",
            mapped.copy(themePresetId = "void_obsidian"),
            emptyList(),
            emptyList()
        )
        assertEquals(d1, d2)
        assertNotEquals(d1, d3)
    }
}
