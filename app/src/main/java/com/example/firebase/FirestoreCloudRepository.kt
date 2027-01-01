package com.example.firebase

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.PromptTemplateEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private const val FIRESTORE_TAG = "FirestoreError"

enum class FirestoreOpType(val wireName: String) {
    GET("get"),
    LIST("list"),
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    WRITE("write")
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
    val ttsSpeechRate: Double = 1.0,
    val ttsPitch: Double = 1.0,
    val ttsVoiceName: String = "",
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
        put("ttsSpeechRate", ttsSpeechRate.coerceIn(0.6, 2.0))
        put("ttsPitch", ttsPitch.coerceIn(0.7, 1.4))
        put("ttsVoiceName", ttsVoiceName.trim().take(128))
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
        put("ttsSpeechRate", ttsSpeechRate.coerceIn(0.6, 2.0))
        put("ttsPitch", ttsPitch.coerceIn(0.7, 1.4))
        put("ttsVoiceName", ttsVoiceName.trim().take(128))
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
    @get:PropertyName("isPreset")
    @PropertyName("isPreset")
    val isPreset: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val cleanTitle = title.trim().take(64)
        val cleanContent = content.trim().take(2500)
        require(cleanTitle.isNotEmpty()) { "Prompt template title cannot be blank." }
        require(cleanContent.isNotEmpty()) { "Prompt template content cannot be blank." }
        return mapOf(
            "userId" to ownerUid,
            "title" to cleanTitle,
            "category" to FirestoreCloudSchema.sanitizeTemplateCategory(category),
            "content" to cleanContent,
            "isPreset" to isPreset,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanTitle = title.trim().take(64)
        val cleanContent = content.trim().take(2500)
        require(cleanTitle.isNotEmpty()) { "Prompt template title cannot be blank." }
        require(cleanContent.isNotEmpty()) { "Prompt template content cannot be blank." }
        return mapOf(
            "title" to cleanTitle,
            "category" to FirestoreCloudSchema.sanitizeTemplateCategory(category),
            "content" to cleanContent,
            "isPreset" to isPreset,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudMemoryFact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "Vault",
    val title: String = "",
    val content: String = "",
    @get:PropertyName("isPinned")
    @PropertyName("isPinned")
    val isPinned: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val cleanTitle = title.trim().take(120)
        val cleanContent = content.trim().take(4000)
        require(cleanTitle.isNotEmpty()) { "Memory title cannot be blank." }
        require(cleanContent.isNotEmpty()) { "Memory content cannot be blank." }
        return mapOf(
            "userId" to ownerUid,
            "category" to category.trim().ifEmpty { "Vault" }.take(40),
            "title" to cleanTitle,
            "content" to cleanContent,
            "isPinned" to isPinned,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanTitle = title.trim().take(120)
        val cleanContent = content.trim().take(4000)
        require(cleanTitle.isNotEmpty()) { "Memory title cannot be blank." }
        require(cleanContent.isNotEmpty()) { "Memory content cannot be blank." }
        return mapOf(
            "category" to category.trim().ifEmpty { "Vault" }.take(40),
            "title" to cleanTitle,
            "content" to cleanContent,
            "isPinned" to isPinned,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Conversation",
    val messageCount: Long = 0L,
    val lastMessagePreview: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap {
        put("userId", ownerUid)
        put("title", title.trim().ifBlank { "Conversation" }.take(120))
        put("messageCount", messageCount.coerceIn(0L, 100000L))
        lastMessagePreview?.trim()?.takeIf { it.isNotEmpty() }?.take(160)?.let {
            put("lastMessagePreview", it)
        }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("title", title.trim().ifBlank { "Conversation" }.take(120))
        put("messageCount", messageCount.coerceIn(0L, 100000L))
        lastMessagePreview?.trim()?.takeIf { it.isNotEmpty() }?.take(160)?.let {
            put("lastMessagePreview", it)
        }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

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
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = buildMap {
        put("userId", ownerUid)
        put("role", FirestoreCloudSchema.sanitizeRole(role))
        put("content", content.take(32000))
        providerTag?.trim()?.takeIf { it.isNotEmpty() }?.take(120)?.let { put("providerTag", it) }
        attachmentName?.trim()?.takeIf { it.isNotEmpty() }?.take(200)?.let { put("attachmentName", it) }
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }

    fun toUpdateMap(): Map<String, Any> = buildMap {
        put("content", content.take(32000))
        providerTag?.trim()?.takeIf { it.isNotEmpty() }?.take(120)?.let { put("providerTag", it) }
        attachmentName?.trim()?.takeIf { it.isNotEmpty() }?.take(200)?.let { put("attachmentName", it) }
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

/**
 * Cursor-paginated page response using [DocumentSnapshot] cursors (`startAfter`)
 * and +1 lookahead sizing so UIs never read more documents than needed.
 */
data class FirestorePage<T>(
    val items: List<T> = emptyList(),
    val lastDocument: DocumentSnapshot? = null,
    val hasMore: Boolean = false
)

object FirestoreCloudSchema {
    const val DEFAULT_PAGE_SIZE = 25
    const val MAX_PAGE_SIZE = 50
    const val DEFAULT_MESSAGE_PAGE_SIZE = 30
    const val FIRESTORE_BATCH_LIMIT = 450
    const val DOCUMENT_ID_WHERE_IN_LIMIT = 30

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
            id = template.cloudDocumentId.ifBlank { toSafeDocId("tpl", template.id) },
            userId = ownerUid,
            title = template.title,
            category = sanitizeTemplateCategory(template.category),
            content = template.content,
            isPreset = template.isPreset
        )

    fun fromEntity(fact: MemoryFactEntity, ownerUid: String): CloudMemoryFact =
        CloudMemoryFact(
            id = fact.cloudDocumentId.ifBlank { toSafeDocId("mem", fact.id) },
            userId = ownerUid,
            category = fact.category,
            title = fact.title,
            content = fact.content,
            isPinned = fact.isPinned
        )

    fun fromEntity(message: ChatMessageEntity, ownerUid: String): CloudChatMessage =
        CloudChatMessage(
            id = toSafeDocId("msg", message.id),
            userId = ownerUid,
            role = sanitizeRole(message.role),
            content = message.content,
            providerTag = message.providerTag,
            attachmentName = message.attachmentName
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
        geminiFallbackEnabled = prefs.geminiFallbackEnabled,
        ttsSpeechRate = prefs.ttsSpeechRate.toDouble().coerceIn(0.6, 2.0),
        ttsPitch = prefs.ttsPitch.toDouble().coerceIn(0.7, 1.4),
        ttsVoiceName = prefs.ttsVoiceName.trim().take(128)
    )

    fun computeSyncDigest(
        uid: String,
        profile: CloudUserProfile,
        templates: List<PromptTemplateEntity>,
        memories: List<MemoryFactEntity>
    ): String {
        val tplPart = templates.joinToString("|") { template ->
            "${template.id}:${template.cloudDocumentId}:${template.title}:${template.category}:${template.updatedAt}"
        }
        val memPart = memories.joinToString("|") { memory ->
            "${memory.id}:${memory.cloudDocumentId}:${memory.title}:${memory.isPinned}:${memory.updatedAt}"
        }
        val raw = "$uid|${profile.displayName}|${profile.avatarId}|${profile.selectedModelId}|" +
            "${profile.themePresetId}|${profile.hackerThemeEnabled}|${profile.webSearchEnabled}|" +
            "${profile.voiceAutoSpeak}|${profile.geminiFallbackEnabled}|" +
            "${profile.ttsSpeechRate}|${profile.ttsPitch}|${profile.ttsVoiceName}|$tplPart|$memPart"
        return raw.hashCode().toString()
    }
}

data class CloudSyncSummary(
    val templatesSynced: Int = 0,
    val memoriesSynced: Int = 0,
    val profileSynced: Boolean = false,
    val skippedUnchanged: Boolean = false
)

data class CloudRestoreBundle(
    val profile: CloudUserProfile? = null,
    val templates: List<CloudPromptTemplate> = emptyList(),
    val memories: List<CloudMemoryFact> = emptyList(),
    val templatesTruncated: Boolean = false,
    val memoriesTruncated: Boolean = false
)

/**
 * Cloud Firestore repository strictly bound to the named database defined in
 * R.string.firestore_database_id. All operations are isolated under /users/{uid}/...
 * with bounded queries, cursor pagination, cache-first existence checks, and chunked WriteBatches.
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
    private val knownExistingPaths: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val lastSyncedDigestByUid = ConcurrentHashMap<String, String>()

    fun clearSessionCache() {
        knownExistingPaths.clear()
        lastSyncedDigestByUid.clear()
    }

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun handleFirestoreError(error: Throwable, op: FirestoreOpType, path: String?) {
        val causes = generateSequence(error) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: error
        val payload = runCatching {
            val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            val providerList = currentUser?.providerData?.map { provider ->
                JSONObject().apply {
                    put("providerId", provider.providerId)
                    put("email", provider.email)
                }
            } ?: emptyList()
            val authInfo = JSONObject().apply {
                put("userId", currentUser?.uid)
                put("email", currentUser?.email)
                put("emailVerified", currentUser?.isEmailVerified)
                put("tenantId", currentUser?.tenantId)
                put("providerInfo", JSONArray(providerList))
            }
            JSONObject().apply {
                put("error", rootError.message ?: rootError.toString())
                put("operationType", op.wireName)
                put("path", path)
                put("authInfo", authInfo)
            }.toString()
        }.getOrElse {
            "{\"error\":\"${rootError.message}\",\"operationType\":\"${op.wireName}\",\"path\":\"$path\"}"
        }
        Log.e(FIRESTORE_TAG, "Firestore Error: $payload", rootError)
    }

    private fun buildPromptTemplatesQuery(
        uid: String,
        category: String?
    ): Query {
        var query: Query = db.collection("users").document(uid).collection("prompt_templates")
        if (!category.isNullOrBlank() && !category.equals("All", ignoreCase = true)) {
            query = query.whereEqualTo("category", FirestoreCloudSchema.sanitizeTemplateCategory(category))
        }
        return query
            .orderBy("isPreset", Query.Direction.ASCENDING)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
    }

    private fun buildMemoriesQuery(
        uid: String,
        category: String?,
        pinnedOnly: Boolean?
    ): Query {
        var query: Query = db.collection("users").document(uid).collection("memories")
        if (!category.isNullOrBlank() && !category.equals("All", ignoreCase = true)) {
            query = query.whereEqualTo("category", category.trim().take(40))
        }
        if (pinnedOnly != null) {
            query = query.whereEqualTo("isPinned", pinnedOnly)
        }
        if (pinnedOnly == null) {
            query = query.orderBy("isPinned", Query.Direction.DESCENDING)
        }
        return query.orderBy("updatedAt", Query.Direction.DESCENDING)
    }

    private suspend fun docExistsCacheFirst(docRef: DocumentReference): Boolean {
        if (docRef.path in knownExistingPaths) return true
        val cachedSnap = runCatching { docRef.get(Source.CACHE).await() }.getOrNull()
        if (cachedSnap != null && cachedSnap.exists()) {
            knownExistingPaths += docRef.path
            return true
        }
        val serverSnap = docRef.get(Source.SERVER).await()
        return if (serverSnap.exists()) {
            knownExistingPaths += docRef.path
            true
        } else {
            knownExistingPaths.remove(docRef.path)
            false
        }
    }

    private suspend fun commitChunkedBatches(ops: List<(WriteBatch) -> Unit>) {
        if (ops.isEmpty()) return
        ops.chunked(FirestoreCloudSchema.FIRESTORE_BATCH_LIMIT).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { apply -> apply(batch) }
            batch.commit().await()
        }
    }

    fun observeProfile(): Flow<CloudUserProfile?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (!snap.exists()) {
                        knownExistingPaths.remove(path)
                        null
                    } else {
                        knownExistingPaths += path
                        snap.toObject(
                            CloudUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePromptTemplates(
        category: String? = null,
        limit: Int = FirestoreCloudSchema.DEFAULT_PAGE_SIZE
    ): Flow<List<CloudPromptTemplate>> = flow {
        val uid = requireUserId()
        val boundedLimit = limit.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE).toLong()
        val path = "users/$uid/prompt_templates"
        emitAll(
            buildPromptTemplatesQuery(uid, category)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.documents.forEach { knownExistingPaths += it.reference.path }
                    snap.toObjects(
                        CloudPromptTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(
        category: String? = null,
        pinnedOnly: Boolean? = null,
        limit: Int = FirestoreCloudSchema.DEFAULT_PAGE_SIZE
    ): Flow<List<CloudMemoryFact>> = flow {
        val uid = requireUserId()
        val boundedLimit = limit.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE).toLong()
        val path = "users/$uid/memories"
        emitAll(
            buildMemoriesQuery(uid, category, pinnedOnly)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.documents.forEach { knownExistingPaths += it.reference.path }
                    snap.toObjects(
                        CloudMemoryFact::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentThreads(
        limit: Int = FirestoreCloudSchema.DEFAULT_PAGE_SIZE
    ): Flow<List<CloudChatThread>> = flow {
        val uid = requireUserId()
        val boundedLimit = limit.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE).toLong()
        val path = "users/$uid/threads"
        emitAll(
            db.collection("users").document(uid).collection("threads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.documents.forEach { knownExistingPaths += it.reference.path }
                    snap.toObjects(
                        CloudChatThread::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLatestThreadMessages(
        threadId: String,
        limit: Int = FirestoreCloudSchema.DEFAULT_MESSAGE_PAGE_SIZE
    ): Flow<List<CloudChatMessage>> = flow {
        val uid = requireUserId()
        val cleanThreadId = threadId.trim()
        require(cleanThreadId.isNotEmpty()) { "Thread ID cannot be blank." }
        val boundedLimit = limit.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE).toLong()
        val path = "users/$uid/threads/$cleanThreadId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("threads").document(cleanThreadId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(boundedLimit)
                .snapshots()
                .map { snap ->
                    snap.documents.forEach { knownExistingPaths += it.reference.path }
                    snap.toObjects(
                        CloudChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).asReversed()
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val ex = fsErr ?: error
                    if (Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, FirestoreOpType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun fetchPromptTemplatesPage(
        category: String? = null,
        pageSize: Int = FirestoreCloudSchema.DEFAULT_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<CloudPromptTemplate>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val boundedSize = pageSize.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE)
        val path = "users/$uid/prompt_templates"
        return try {
            var query = buildPromptTemplatesQuery(uid, category).limit((boundedSize + 1).toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            val docs = snap.documents
            val hasMore = docs.size > boundedSize
            val pageDocs = if (hasMore) docs.take(boundedSize) else docs
            pageDocs.forEach { knownExistingPaths += it.reference.path }
            val items = pageDocs.mapNotNull {
                it.toObject(
                    CloudPromptTemplate::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(
                FirestorePage(
                    items = items,
                    lastDocument = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchMemoriesPage(
        category: String? = null,
        pinnedOnly: Boolean? = null,
        pageSize: Int = FirestoreCloudSchema.DEFAULT_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<CloudMemoryFact>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val boundedSize = pageSize.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE)
        val path = "users/$uid/memories"
        return try {
            var query = buildMemoriesQuery(uid, category, pinnedOnly).limit((boundedSize + 1).toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            val docs = snap.documents
            val hasMore = docs.size > boundedSize
            val pageDocs = if (hasMore) docs.take(boundedSize) else docs
            pageDocs.forEach { knownExistingPaths += it.reference.path }
            val items = pageDocs.mapNotNull {
                it.toObject(
                    CloudMemoryFact::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(
                FirestorePage(
                    items = items,
                    lastDocument = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchThreadsPage(
        pageSize: Int = FirestoreCloudSchema.DEFAULT_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<CloudChatThread>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val boundedSize = pageSize.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE)
        val path = "users/$uid/threads"
        return try {
            var query: Query = db.collection("users").document(uid).collection("threads")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit((boundedSize + 1).toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            val docs = snap.documents
            val hasMore = docs.size > boundedSize
            val pageDocs = if (hasMore) docs.take(boundedSize) else docs
            pageDocs.forEach { knownExistingPaths += it.reference.path }
            val items = pageDocs.mapNotNull {
                it.toObject(
                    CloudChatThread::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(
                FirestorePage(
                    items = items,
                    lastDocument = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchThreadMessagesPage(
        threadId: String,
        pageSize: Int = FirestoreCloudSchema.DEFAULT_MESSAGE_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<FirestorePage<CloudChatMessage>> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val cleanThreadId = threadId.trim()
        if (cleanThreadId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Thread ID cannot be blank."))
        }
        val boundedSize = pageSize.coerceIn(1, FirestoreCloudSchema.MAX_PAGE_SIZE)
        val path = "users/$uid/threads/$cleanThreadId/messages"
        return try {
            var query: Query = db.collection("users").document(uid)
                .collection("threads").document(cleanThreadId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit((boundedSize + 1).toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            val docs = snap.documents
            val hasMore = docs.size > boundedSize
            val pageDocs = if (hasMore) docs.take(boundedSize) else docs
            pageDocs.forEach { knownExistingPaths += it.reference.path }
            val items = pageDocs.mapNotNull {
                it.toObject(
                    CloudChatMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            Result.success(
                FirestorePage(
                    items = items,
                    lastDocument = pageDocs.lastOrNull(),
                    hasMore = hasMore
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchProfileOnce(): Result<CloudUserProfile?> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get(Source.SERVER).await()
            if (!snap.exists()) {
                knownExistingPaths.remove(docRef.path)
                Result.success(null)
            } else {
                knownExistingPaths += docRef.path
                Result.success(
                    snap.toObject(
                        CloudUserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun fetchAllPromptTemplatesBounded(
        maxPages: Int = 4,
        pageSize: Int = FirestoreCloudSchema.MAX_PAGE_SIZE
    ): Result<Pair<List<CloudPromptTemplate>, Boolean>> {
        val collected = mutableListOf<CloudPromptTemplate>()
        var cursor: DocumentSnapshot? = null
        var truncated = false
        for (pageIndex in 0 until maxPages.coerceIn(1, 10)) {
            val page = fetchPromptTemplatesPage(
                category = null,
                pageSize = pageSize,
                startAfterDoc = cursor
            ).getOrElse { return Result.failure(it) }
            collected += page.items
            cursor = page.lastDocument
            if (!page.hasMore || cursor == null) break
            if (pageIndex == maxPages - 1) truncated = true
        }
        return Result.success(collected to truncated)
    }

    suspend fun fetchAllMemoriesBounded(
        maxPages: Int = 4,
        pageSize: Int = FirestoreCloudSchema.MAX_PAGE_SIZE
    ): Result<Pair<List<CloudMemoryFact>, Boolean>> {
        val collected = mutableListOf<CloudMemoryFact>()
        var cursor: DocumentSnapshot? = null
        var truncated = false
        for (pageIndex in 0 until maxPages.coerceIn(1, 10)) {
            val page = fetchMemoriesPage(
                category = null,
                pinnedOnly = null,
                pageSize = pageSize,
                startAfterDoc = cursor
            ).getOrElse { return Result.failure(it) }
            collected += page.items
            cursor = page.lastDocument
            if (!page.hasMore || cursor == null) break
            if (pageIndex == maxPages - 1) truncated = true
        }
        return Result.success(collected to truncated)
    }

    suspend fun fetchRestoreBundle(): Result<CloudRestoreBundle> {
        val profile = fetchProfileOnce().getOrElse { return Result.failure(it) }
        val (templates, templatesTruncated) = fetchAllPromptTemplatesBounded()
            .getOrElse { return Result.failure(it) }
        val (memories, memoriesTruncated) = fetchAllMemoriesBounded()
            .getOrElse { return Result.failure(it) }
        return Result.success(
            CloudRestoreBundle(
                profile = profile,
                templates = templates,
                memories = memories,
                templatesTruncated = templatesTruncated,
                memoriesTruncated = memoriesTruncated
            )
        )
    }

    private suspend fun upsertKnownOrChecked(
        docRef: DocumentReference,
        createMapProvider: () -> Map<String, Any>,
        updateMapProvider: () -> Map<String, Any>
    ) {
        val existsHint = docRef.path in knownExistingPaths
        if (existsHint) {
            try {
                docRef.update(updateMapProvider()).await()
                return
            } catch (e: FirebaseFirestoreException) {
                if (e.code != FirebaseFirestoreException.Code.NOT_FOUND) throw e
                knownExistingPaths.remove(docRef.path)
            }
        }
        if (docExistsCacheFirst(docRef)) {
            docRef.update(updateMapProvider()).await()
        } else {
            docRef.set(createMapProvider()).await()
        }
        knownExistingPaths += docRef.path
    }

    suspend fun upsertProfile(profile: CloudUserProfile): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = db.collection("users").document(uid)
        return try {
            upsertKnownOrChecked(
                docRef = docRef,
                createMapProvider = { profile.toCreateMap(uid) },
                updateMapProvider = { profile.toUpdateMap() }
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertPromptTemplate(template: PromptTemplateEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("tpl", template.id)
        val docRef = db.collection("users").document(uid).collection("prompt_templates").document(docId)
        return try {
            val model = FirestoreCloudSchema.fromEntity(template, uid)
            val createMap = model.toCreateMap(uid)
            val updateMap = model.toUpdateMap()
            upsertKnownOrChecked(
                docRef = docRef,
                createMapProvider = { createMap },
                updateMapProvider = { updateMap }
            )
            lastSyncedDigestByUid.remove(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertPromptTemplatesBatch(templates: List<PromptTemplateEntity>): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val validTemplates = templates.filter {
            it.title.trim().isNotEmpty() && it.content.trim().isNotEmpty()
        }
        if (validTemplates.isEmpty()) return Result.success(0)
        val collectionRef = db.collection("users").document(uid).collection("prompt_templates")
        return try {
            val existingIds = resolveExistingDocIds(collectionRef, validTemplates.map {
                FirestoreCloudSchema.toSafeDocId("tpl", it.id)
            })
            val ops = mutableListOf<(WriteBatch) -> Unit>()
            val pendingPaths = mutableListOf<String>()
            validTemplates.forEach { tpl ->
                val docId = FirestoreCloudSchema.toSafeDocId("tpl", tpl.id)
                val docRef = collectionRef.document(docId)
                val model = FirestoreCloudSchema.fromEntity(tpl, uid)
                if (docId in existingIds) {
                    val map = model.toUpdateMap()
                    ops += { batch -> batch.update(docRef, map) }
                } else {
                    val map = model.toCreateMap(uid)
                    ops += { batch -> batch.set(docRef, map) }
                }
                pendingPaths += docRef.path
            }
            commitChunkedBatches(ops)
            knownExistingPaths.addAll(pendingPaths)
            lastSyncedDigestByUid.remove(uid)
            Result.success(validTemplates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, collectionRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePromptTemplate(localTemplateId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("tpl", localTemplateId)
        val docRef = db.collection("users").document(uid).collection("prompt_templates").document(docId)
        return try {
            docRef.delete().await()
            knownExistingPaths.remove(docRef.path)
            lastSyncedDigestByUid.remove(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePresetTemplatesBatch(): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val collectionRef = db.collection("users").document(uid).collection("prompt_templates")
        return try {
            var deleted = 0
            while (true) {
                val snap = collectionRef
                    .whereEqualTo("isPreset", true)
                    .limit(FirestoreCloudSchema.FIRESTORE_BATCH_LIMIT.toLong())
                    .get()
                    .await()
                if (snap.isEmpty) break
                val batch = db.batch()
                snap.documents.forEach { doc ->
                    batch.delete(doc.reference)
                    knownExistingPaths.remove(doc.reference.path)
                    deleted++
                }
                batch.commit().await()
                if (snap.size() < FirestoreCloudSchema.FIRESTORE_BATCH_LIMIT) break
            }
            lastSyncedDigestByUid.remove(uid)
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, collectionRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertMemoryFact(fact: MemoryFactEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("mem", fact.id)
        val docRef = db.collection("users").document(uid).collection("memories").document(docId)
        return try {
            val model = FirestoreCloudSchema.fromEntity(fact, uid)
            val createMap = model.toCreateMap(uid)
            val updateMap = model.toUpdateMap()
            upsertKnownOrChecked(
                docRef = docRef,
                createMapProvider = { createMap },
                updateMapProvider = { updateMap }
            )
            lastSyncedDigestByUid.remove(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemoryFact(localFactId: Long): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = FirestoreCloudSchema.toSafeDocId("mem", localFactId)
        val docRef = db.collection("users").document(uid).collection("memories").document(docId)
        return try {
            docRef.delete().await()
            knownExistingPaths.remove(docRef.path)
            lastSyncedDigestByUid.remove(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Atomically writes or updates a chat thread header (with denormalized messageCount & preview)
     * and its messages in chunked WriteBatches so `existsAfter` thread integrity is always satisfied.
     */
    suspend fun saveThreadWithMessagesBatch(
        localThreadId: Long,
        title: String,
        messages: List<ChatMessageEntity>,
        totalMessageCount: Long = messages.size.toLong()
    ): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val threadDocId = FirestoreCloudSchema.toSafeDocId("thread", localThreadId)
        val threadRef = db.collection("users").document(uid).collection("threads").document(threadDocId)
        val messagesCollection = threadRef.collection("messages")
        return try {
            val threadExists = docExistsCacheFirst(threadRef)
            val preview = messages.lastOrNull()?.content?.trim()?.take(160)
            val threadModel = CloudChatThread(
                id = threadDocId,
                userId = uid,
                title = title.trim().ifBlank { "Conversation" }.take(120),
                messageCount = totalMessageCount.coerceAtLeast(messages.size.toLong()),
                lastMessagePreview = preview
            )
            val existingMessageIds = resolveExistingDocIds(
                messagesCollection,
                messages.map { FirestoreCloudSchema.toSafeDocId("msg", it.id) }
            )
            val ops = mutableListOf<(WriteBatch) -> Unit>()
            val pendingPaths = mutableListOf<String>()

            // Thread write MUST be in the first batch so `existsAfter` succeeds on new message creates.
            if (threadExists) {
                val map = threadModel.toUpdateMap()
                ops += { batch -> batch.update(threadRef, map) }
            } else {
                val map = threadModel.toCreateMap(uid)
                ops += { batch -> batch.set(threadRef, map) }
            }
            pendingPaths += threadRef.path

            messages.forEach { msg ->
                val msgDocId = FirestoreCloudSchema.toSafeDocId("msg", msg.id)
                val msgRef = messagesCollection.document(msgDocId)
                val msgModel = FirestoreCloudSchema.fromEntity(msg, uid)
                if (msgDocId in existingMessageIds) {
                    val map = msgModel.toUpdateMap()
                    ops += { batch -> batch.update(msgRef, map) }
                } else {
                    val map = msgModel.toCreateMap(uid)
                    ops += { batch -> batch.set(msgRef, map) }
                }
                pendingPaths += msgRef.path
            }

            commitChunkedBatches(ops)
            knownExistingPaths.addAll(pendingPaths)
            Result.success(messages.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, threadRef.path)
            Result.failure(e)
        }
    }

    /**
     * Deletes a thread and all nested message documents in paginated batches so
     * deleting a conversation never leaves orphaned subcollection documents.
     */
    suspend fun deleteThreadWithMessagesBatch(localThreadId: Long): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val threadDocId = FirestoreCloudSchema.toSafeDocId("thread", localThreadId)
        val threadRef = db.collection("users").document(uid).collection("threads").document(threadDocId)
        val messagesRef = threadRef.collection("messages")
        return try {
            var deletedMessages = 0
            while (true) {
                val snap = messagesRef
                    .limit(FirestoreCloudSchema.FIRESTORE_BATCH_LIMIT.toLong())
                    .get()
                    .await()
                if (snap.isEmpty) break
                val batch = db.batch()
                snap.documents.forEach { doc ->
                    batch.delete(doc.reference)
                    knownExistingPaths.remove(doc.reference.path)
                    deletedMessages++
                }
                batch.commit().await()
                if (snap.size() < FirestoreCloudSchema.FIRESTORE_BATCH_LIMIT) break
            }
            val finalBatch = db.batch()
            finalBatch.delete(threadRef)
            finalBatch.commit().await()
            knownExistingPaths.remove(threadRef.path)
            Result.success(deletedMessages)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.DELETE, threadRef.path)
            Result.failure(e)
        }
    }

    /**
     * Resolves which target docIds already exist without firing N sequential reads or
     * scanning up to 200 unrelated docs: uses in-memory cache first, then local Firestore
     * cache, and chunked `whereIn(FieldPath.documentId(), ...)` server queries (<= 30 IDs)
     * strictly for the remaining unknown IDs.
     */
    private suspend fun resolveExistingDocIds(
        collectionRef: com.google.firebase.firestore.CollectionReference,
        targetDocIds: List<String>
    ): Set<String> {
        if (targetDocIds.isEmpty()) return emptySet()
        val uniqueTargetIds = targetDocIds.distinct()
        val targetSet = uniqueTargetIds.toHashSet()
        val found = mutableSetOf<String>()
        val remaining = mutableListOf<String>()

        uniqueTargetIds.forEach { docId ->
            val path = "${collectionRef.path}/$docId"
            if (path in knownExistingPaths) {
                found += docId
            } else {
                remaining += docId
            }
        }
        if (remaining.isEmpty()) return found

        val cachedSnap = runCatching { collectionRef.get(Source.CACHE).await() }.getOrNull()
        if (cachedSnap != null && !cachedSnap.isEmpty) {
            cachedSnap.documents.forEach { doc ->
                knownExistingPaths += doc.reference.path
                if (doc.id in targetSet) found += doc.id
            }
            remaining.removeAll(found)
            if (remaining.isEmpty()) return found
        }

        // Exact server lookup strictly for unknown IDs — accurate past 200 docs and zero wasted reads.
        remaining.chunked(FirestoreCloudSchema.DOCUMENT_ID_WHERE_IN_LIMIT).forEach { chunk ->
            val serverSnap = collectionRef
                .whereIn(FieldPath.documentId(), chunk)
                .get(Source.SERVER)
                .await()
            serverSnap.documents.forEach { doc ->
                knownExistingPaths += doc.reference.path
                if (doc.id in targetSet) found += doc.id
            }
        }
        return found
    }

    /**
     * Syncs local profile, user-authored custom templates, and vault facts using chunked WriteBatches.
     * Skips built-in starter preset templates by default (they are bundled locally in Room) and
     * avoids redundant writes when nothing changed since the last session sync unless `force = true`.
     */
    suspend fun syncAllFromLocal(
        profile: CloudUserProfile,
        templates: List<PromptTemplateEntity>,
        memories: List<MemoryFactEntity>,
        includePresets: Boolean = false,
        force: Boolean = true
    ): Result<CloudSyncSummary> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val syncTemplates = templates
            .filter { (includePresets || !it.isPreset) && it.title.trim().isNotEmpty() && it.content.trim().isNotEmpty() }
        val syncMemories = memories
            .filter { it.title.trim().isNotEmpty() && it.content.trim().isNotEmpty() }

        val digest = FirestoreCloudSchema.computeSyncDigest(uid, profile, syncTemplates, syncMemories)
        if (!force && lastSyncedDigestByUid[uid] == digest) {
            return Result.success(
                CloudSyncSummary(
                    templatesSynced = 0,
                    memoriesSynced = 0,
                    profileSynced = true,
                    skippedUnchanged = true
                )
            )
        }

        return try {
            val userDocRef = db.collection("users").document(uid)
            val tplCollection = userDocRef.collection("prompt_templates")
            val memCollection = userDocRef.collection("memories")

            val profileExists = docExistsCacheFirst(userDocRef)
            val existingTplIds = resolveExistingDocIds(
                tplCollection,
                syncTemplates.map { FirestoreCloudSchema.fromEntity(it, uid).id }
            )
            val existingMemIds = resolveExistingDocIds(
                memCollection,
                syncMemories.map { FirestoreCloudSchema.fromEntity(it, uid).id }
            )

            val ops = mutableListOf<(WriteBatch) -> Unit>()
            val pendingPaths = mutableListOf<String>()

            if (profileExists) {
                val map = profile.toUpdateMap()
                ops += { batch -> batch.update(userDocRef, map) }
            } else {
                val map = profile.toCreateMap(uid)
                ops += { batch -> batch.set(userDocRef, map) }
            }
            pendingPaths += userDocRef.path

            syncTemplates.forEach { tpl ->
                val model = FirestoreCloudSchema.fromEntity(tpl, uid)
                val docId = model.id
                val docRef = tplCollection.document(docId)
                if (docId in existingTplIds) {
                    val map = model.toUpdateMap()
                    ops += { batch -> batch.update(docRef, map) }
                } else {
                    val map = model.toCreateMap(uid)
                    ops += { batch -> batch.set(docRef, map) }
                }
                pendingPaths += docRef.path
            }

            syncMemories.forEach { fact ->
                val model = FirestoreCloudSchema.fromEntity(fact, uid)
                val docId = model.id
                val docRef = memCollection.document(docId)
                if (docId in existingMemIds) {
                    val map = model.toUpdateMap()
                    ops += { batch -> batch.update(docRef, map) }
                } else {
                    val map = model.toCreateMap(uid)
                    ops += { batch -> batch.set(docRef, map) }
                }
                pendingPaths += docRef.path
            }

            commitChunkedBatches(ops)
            knownExistingPaths.addAll(pendingPaths)
            lastSyncedDigestByUid[uid] = digest

            Result.success(
                CloudSyncSummary(
                    templatesSynced = syncTemplates.size,
                    memoriesSynced = syncMemories.size,
                    profileSynced = true,
                    skippedUnchanged = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOpType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }
}
