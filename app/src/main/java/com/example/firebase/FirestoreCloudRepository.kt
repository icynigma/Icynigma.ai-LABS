package com.example.firebase

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val FIRESTORE_TAG = "FirestoreCloudRepo"

enum class FirestoreOpType {
    GET,
    LIST,
    CREATE,
    UPDATE,
    DELETE
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Personal Profile",
    val email: String? = null,
    val avatarId: Long = 1L,
    val selectedModelId: String = "inomokgoko/icynigma.ai",
    val themePresetId: String = "void_obsidian",
    val hackerThemeEnabled: Boolean = false,
    val webSearchEnabled: Boolean = true,
    val voiceAutoSpeak: Boolean = true,
    val geminiFallbackEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap {
        put("userId", ownerUid)
        put("displayName", displayName.trim().ifBlank { "Personal Profile" }.take(80))
        email?.trim()?.takeIf { it.isNotEmpty() }?.take(254)?.let { put("email", it) }
        put("avatarId", avatarId.coerceIn(1L, 8L))
        put("selectedModelId", selectedModelId.trim().ifBlank { "inomokgoko/icynigma.ai" }.take(128))
        put("themePresetId", FirestoreCloudSchema.sanitizeThemePreset(themePresetId))
        put("hackerThemeEnabled", hackerThemeEnabled)
        put("webSearchEnabled", webSearchEnabled)
        put("voiceAutoSpeak", voiceAutoSpeak)
        put("geminiFallbackEnabled", geminiFallbackEnabled)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("displayName", displayName.trim().ifBlank { "Personal Profile" }.take(80))
        email?.trim()?.takeIf { it.isNotEmpty() }?.take(254)?.let { put("email", it) }
        put("avatarId", avatarId.coerceIn(1L, 8L))
        put("selectedModelId", selectedModelId.trim().ifBlank { "inomokgoko/icynigma.ai" }.take(128))
        put("themePresetId", FirestoreCloudSchema.sanitizeThemePreset(themePresetId))
        put("hackerThemeEnabled", hackerThemeEnabled)
        put("webSearchEnabled", webSearchEnabled)
        put("voiceAutoSpeak", voiceAutoSpeak)
        put("geminiFallbackEnabled", geminiFallbackEnabled)
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class CloudPromptTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Custom",
    val content: String = "",
    val isPreset: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "title" to title.trim().take(64).ifEmpty { "Template" },
        "category" to FirestoreCloudSchema.sanitizeTemplateCategory(category),
        "content" to content.trim().take(2500).ifEmpty { " " },
        "isPreset" to isPreset,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().take(64).ifEmpty { "Template" },
        "category" to FirestoreCloudSchema.sanitizeTemplateCategory(category),
        "content" to content.trim().take(2500).ifEmpty { " " },
        "isPreset" to isPreset,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudMemoryFact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Vault",
    val title: String = "",
    val content: String = "",
    val isPinned: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "category" to category.trim().ifEmpty { "Vault" }.take(40),
        "title" to title.trim().ifEmpty { "Memory" }.take(120),
        "content" to content.trim().ifEmpty { " " }.take(4000),
        "isPinned" to isPinned,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "category" to category.trim().ifEmpty { "Vault" }.take(40),
        "title" to title.trim().ifEmpty { "Memory" }.take(120),
        "content" to content.trim().ifEmpty { " " }.take(4000),
        "isPinned" to isPinned,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Conversation",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val content: String = "",
    val providerTag: String? = null,
    val attachmentName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object FirestoreCloudSchema {
    val allowedThemes = setOf(
        "void_obsidian",
        "cryo_frost_glass",
        "solar_amber_forge",
        "alabaster_jade_prism"
    )
    val allowedTemplateCategories = setOf("Coding", "Writing", "Strategy", "Creative", "Custom")
    val allowedRoles = setOf("user", "assistant", "system")

    fun sanitizeThemePreset(raw: String): String =
        raw.takeIf { it in allowedThemes } ?: "void_obsidian"

    fun sanitizeTemplateCategory(raw: String): String {
        val match = allowedTemplateCategories.firstOrNull { it.equals(raw.trim(), ignoreCase = true) }
        return match ?: "Custom"
    }

    fun sanitizeRole(raw: String): String {
        val lower = raw.trim().lowercase()
        return lower.takeIf { it in allowedRoles } ?: "assistant"
    }

    fun toSafeDocId(prefix: String, numericId: Long): String {
        val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "").ifEmpty { "doc" }
        return "${cleanPrefix}_${numericId.coerceAtLeast(0L)}".take(128)
    }

    fun fromEntity(template: PromptTemplateEntity, ownerUid: String): CloudPromptTemplate =
        CloudPromptTemplate(
            id = toSafeDocId("tpl", template.id),
            userId = ownerUid,
            title = template.title,
            category = sanitizeTemplateCategory(template.category),
            content = template.content,
            isPreset = template.isPreset
        )

    fun fromEntity(fact: MemoryFactEntity, ownerUid: String): CloudMemoryFact =
        CloudMemoryFact(
            id = toSafeDocId("mem", fact.id),
            userId = ownerUid,
            category = fact.category,
            title = fact.title,
            content = fact.content,
            isPinned = fact.isPinned
        )

    fun profileFromPrefs(
        prefs: AppPreferences,
        ownerUid: String,
        displayName: String,
        email: String?,
        avatarId: Int
    ): CloudUserProfile = CloudUserProfile(
        id = ownerUid,
        userId = ownerUid,
        displayName = displayName,
        email = email,
        avatarId = avatarId.toLong(),
        selectedModelId = prefs.selectedModelId,
        themePresetId = prefs.themePresetId,
        hackerThemeEnabled = prefs.hackerThemeEnabled,
        webSearchEnabled = prefs.webSearchEnabled,
        voiceAutoSpeak = prefs.voiceAutoSpeak,
        geminiFallbackEnabled = prefs.geminiFallbackEnabled
    )
}

data class CloudSyncSummary(
    val templatesSynced: Int = 0,
    val memoriesSynced: Int = 0,
    val profileSynced: Boolean = false
)

/**
 * Cloud Firestore repository strictly bound to the named database defined in
 * R.string.firestore_database_id. All operations are isolated under /users/{uid}/...
 */
class FirestoreCloudRepository(
    private val dbProvider: () -> FirebaseFirestore
) {
    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }
    )

    private val db: FirebaseFirestore by lazy { dbProvider() }

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun handleFirestoreError(error: Exception, op: FirestoreOpType, path: String) {
        val code = (error as? FirebaseFirestoreException)?.code?.name ?: error.javaClass.simpleName
        Log.e(FIRESTORE_TAG, "Firestore $op failed at $path [$code]: ${error.message}", error)
    }

    fun observeProfile(): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CloudUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePromptTemplates(): Flow<List<CloudPromptTemplate>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/prompt_templates"
        emitAll(
            db.collection("users").document(uid).collection("prompt_templates")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudPromptTemplate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(): Flow<List<CloudMemoryFact>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            db.collection("users").document(uid).collection("memories")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CloudMemoryFact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: (error as? Exception)
                    if (ex != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertProfile(profile: CloudUserProfile): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(profile.toUpdateMap()).await()
            } else {
                docRef.set(profile.toCreateMap(uid), SetOptions.merge()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertPromptTemplate(template: PromptTemplateEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("tpl", template.id)
        val docRef = db.collection("users").document(uid).collection("prompt_templates").document(docId)
        val model = FirestoreCloudSchema.fromEntity(template, uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(model.toUpdateMap()).await()
            } else {
                docRef.set(model.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePromptTemplate(localTemplateId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("tpl", localTemplateId)
        val docRef = db.collection("users").document(uid).collection("prompt_templates").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertMemoryFact(fact: MemoryFactEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("mem", fact.id)
        val docRef = db.collection("users").document(uid).collection("memories").document(docId)
        val model = FirestoreCloudSchema.fromEntity(fact, uid)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(model.toUpdateMap()).await()
            } else {
                docRef.set(model.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemoryFact(localFactId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("mem", localFactId)
        val docRef = db.collection("users").document(uid).collection("memories").document(docId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncAllFromLocal(
        profile: CloudUserProfile,
        templates: List<PromptTemplateEntity>,
        memories: List<MemoryFactEntity>
    ): Result<CloudSyncSummary> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        return try {
            val profileRes = upsertProfile(profile)
            var tplCount = 0
            templates.forEach { tpl ->
                if (upsertPromptTemplate(tpl).isSuccess) tplCount++
            }
            var memCount = 0
            memories.forEach { fact ->
                if (upsertMemoryFact(fact).isSuccess) memCount++
            }
            Result.success(
                CloudSyncSummary(
                    templatesSynced = tplCount,
                    memoriesSynced = memCount,
                    profileSynced = profileRes.isSuccess
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }
}
