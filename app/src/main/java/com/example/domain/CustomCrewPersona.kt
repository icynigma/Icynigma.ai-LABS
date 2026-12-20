package com.example.domain

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * User-defined AI crew persona persisted as JSON in SettingsStore (zero Room schema migration).
 */
data class CustomCrewPersona(
    val id: String = "custom_${UUID.randomUUID().toString().take(8)}",
    val codename: String,
    val role: String,
    val systemPrompt: String,
    val model: String,
    val colorHex: String = PersonaColorTags.DEFAULT_HEX,
    val createdAt: Long = System.currentTimeMillis()
)

object PersonaColorTags {
    const val DEFAULT_HEX = "#00F0FF"

    val palette: List<Pair<String, String>> = listOf(
        "Cyan" to "#00F0FF",
        "Emerald" to "#10B981",
        "Amber" to "#F59E0B",
        "Crimson" to "#FF2A6D",
        "Violet" to "#8B5CF6",
        "Sky" to "#38BDF8",
        "Coral" to "#FB7185",
        "Gold" to "#D4AF37"
    )

    fun normalizeHex(raw: String): String {
        val clean = raw.trim()
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(clean)) clean.uppercase() else DEFAULT_HEX
    }

    fun toColorLong(hex: String): Long {
        val clean = normalizeHex(hex).removePrefix("#")
        return ("FF$clean").toLongOrNull(16) ?: 0xFF00F0FFL
    }
}

object CustomCrewPersonaCodec {
    fun decodeList(rawJson: String): List<CustomCrewPersona> {
        if (rawJson.isBlank() || rawJson == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val codename = obj.optString("codename").trim()
                    if (id.isEmpty() || codename.isEmpty()) continue
                    add(
                        CustomCrewPersona(
                            id = id,
                            codename = codename.take(32),
                            role = obj.optString("role").trim().take(64).ifBlank { "Custom Agent" },
                            systemPrompt = obj.optString("systemPrompt").trim().take(2400),
                            model = obj.optString("model").trim().take(128)
                                .ifBlank { IcynigmaDefaults.DEFAULT_IENIGMA_MODEL_ID },
                            colorHex = PersonaColorTags.normalizeHex(obj.optString("colorHex")),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeList(personas: List<CustomCrewPersona>): String {
        val arr = JSONArray()
        personas.forEach { persona ->
            arr.put(
                JSONObject()
                    .put("id", persona.id.trim())
                    .put("codename", persona.codename.trim().take(32))
                    .put("role", persona.role.trim().take(64))
                    .put("systemPrompt", persona.systemPrompt.trim().take(2400))
                    .put("model", persona.model.trim().take(128))
                    .put("colorHex", PersonaColorTags.normalizeHex(persona.colorHex))
                    .put("createdAt", persona.createdAt)
            )
        }
        return arr.toString()
    }
}
