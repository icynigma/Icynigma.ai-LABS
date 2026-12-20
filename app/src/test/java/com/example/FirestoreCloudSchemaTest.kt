package com.example

import com.example.data.local.AppPreferences
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import com.example.firebase.CloudUserProfile
import com.example.firebase.FirestoreCloudSchema
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun roleAndPrefsHelpers_sanitizeSafely() {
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
    }
}
