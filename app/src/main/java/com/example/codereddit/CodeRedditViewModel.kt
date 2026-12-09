package com.example.codereddit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class RedditPostItem(
    val id: String,
    val title: String,
    val author: String,
    val subreddit: String,
    val score: Int,
    val numComments: Int,
    val permalink: String,
    val selftext: String,
    val codeSnippet: String
)

data class RedditCommentItem(
    val author: String,
    val body: String,
    val score: Int,
    val depth: Int
)

data class CodeRedditUiState(
    val selectedSubreddit: String = "r/programming",
    val posts: List<RedditPostItem> = emptyList(),
    val selectedPost: RedditPostItem? = null,
    val comments: List<RedditCommentItem> = emptyList(),
    val isLoading: Boolean = false,
    val activeFileName: String = "feed.rs",
    val fileContent: String = "// Loading subreddit workspace...",
    val errorMessage: String? = null
)

class CodeRedditViewModel(application: Application) : AndroidViewModel(application) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val cacheDir = File(application.filesDir, "codereddit_cache").apply { mkdirs() }

    private val _uiState = MutableStateFlow(CodeRedditUiState())
    val uiState: StateFlow<CodeRedditUiState> = _uiState.asStateFlow()

    init {
        loadSubreddit("r/programming")
    }

    fun loadSubreddit(subreddit: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    selectedSubreddit = subreddit,
                    errorMessage = null
                )
            }
            val cleanSub = subreddit.removePrefix("/").removePrefix("r/")
            val urlString = "https://www.reddit.com/r/$cleanSub/hot.json?limit=20&raw_json=1"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val request = Request.Builder()
                        .url(urlString)
                        .header("User-Agent", "android:com.aistudio.icynigma:v2.1 (by /u/icynigma_dev)")
                        .header("Accept", "application/json")
                        .get()
                        .build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("Reddit API HTTP ${response.code}")
                        }
                        response.body?.string().orEmpty()
                    }
                }
            }

            result.onSuccess { jsonText ->
                withContext(Dispatchers.IO) {
                    runCatching { File(cacheDir, "$cleanSub.json").writeText(jsonText) }
                }
                val parsedPosts = parseListingJson(jsonText, cleanSub)
                val first = parsedPosts.firstOrNull()
                _uiState.update {
                    it.copy(
                        posts = parsedPosts,
                        isLoading = false,
                        selectedPost = first,
                        comments = emptyList(),
                        activeFileName = first?.let { p -> "thread_${p.id}.rs" } ?: "${cleanSub}_empty.rs",
                        fileContent = first?.codeSnippet ?: "// No posts returned for r/$cleanSub.",
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                val cachedJson = withContext(Dispatchers.IO) {
                    val file = File(cacheDir, "$cleanSub.json")
                    if (file.exists()) file.readText() else null
                }
                if (!cachedJson.isNullOrBlank()) {
                    val cachedPosts = parseListingJson(cachedJson, cleanSub)
                    val first = cachedPosts.firstOrNull()
                    _uiState.update {
                        it.copy(
                            posts = cachedPosts,
                            isLoading = false,
                            selectedPost = first,
                            activeFileName = first?.let { p -> "cached_${p.id}.rs" } ?: "${cleanSub}_cached.rs",
                            fileContent = first?.codeSnippet ?: "// Cached archive empty.",
                            errorMessage = "Network unavailable (${err.message}). Showing locally cached r/$cleanSub threads."
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            posts = emptyList(),
                            isLoading = false,
                            selectedPost = null,
                            comments = emptyList(),
                            activeFileName = "${cleanSub}_offline.rs",
                            fileContent = "// Unable to reach Reddit (${err.message ?: "Offline"}).\n// Tap Refresh when connectivity is restored.",
                            errorMessage = "Unable to load r/$cleanSub (${err.message ?: "Offline"})."
                        )
                    }
                }
            }
        }
    }

    fun selectPost(post: RedditPostItem) {
        _uiState.update {
            it.copy(
                selectedPost = post,
                activeFileName = "thread_${post.id}.rs",
                fileContent = post.codeSnippet,
                comments = emptyList(),
                isLoading = true
            )
        }
        viewModelScope.launch {
            val permalink = post.permalink
            if (permalink.isBlank()) {
                _uiState.update { it.copy(isLoading = false) }
                return@launch
            }
            val urlString = "https://www.reddit.com${permalink.trimEnd('/')}.json?limit=20&raw_json=1"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val request = Request.Builder()
                        .url(urlString)
                        .header("User-Agent", "android:com.aistudio.icynigma:v2.1 (by /u/icynigma_dev)")
                        .header("Accept", "application/json")
                        .get()
                        .build()
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IllegalStateException("Reddit thread HTTP ${response.code}")
                        }
                        response.body?.string().orEmpty()
                    }
                }
            }
            result.onSuccess { jsonText ->
                val parsedComments = parseCommentsJson(jsonText)
                val updatedSnippet = formatPostWithComments(post, parsedComments)
                _uiState.update {
                    it.copy(
                        comments = parsedComments,
                        fileContent = updatedSnippet,
                        isLoading = false
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Thread comments unavailable (${err.message ?: "Offline"})."
                    )
                }
            }
        }
    }

    companion object {
        fun parseListingJson(jsonText: String, defaultSub: String = "programming"): List<RedditPostItem> {
            val rootObj = JSONObject(jsonText)
            val dataObj = rootObj.getJSONObject("data")
            val children = dataObj.getJSONArray("children")
            val parsedPosts = mutableListOf<RedditPostItem>()
            for (i in 0 until children.length()) {
                val child = children.optJSONObject(i)?.optJSONObject("data") ?: continue
                val id = child.optString("id", "$i")
                val title = child.optString("title", "Untitled Post")
                val author = child.optString("author", "anonymous")
                val sub = child.optString("subreddit", defaultSub)
                val score = child.optInt("score", 0)
                val commentsCount = child.optInt("num_comments", 0)
                val permalink = child.optString("permalink", "")
                val selftext = child.optString("selftext", "")
                val snippet = buildString {
                    appendLine("// subreddit: r/$sub | author: u/$author | score: ▲$score | comments: $commentsCount")
                    appendLine("pub fn thread_$id() -> ThreadResult {")
                    appendLine("    let title = \"${title.replace("\"", "\\\"")}\";")
                    if (selftext.isNotBlank()) {
                        selftext.lines().take(12).forEach { line ->
                            appendLine("    // ${line.take(120)}")
                        }
                    }
                    appendLine("    render_thread(title, $commentsCount)")
                    appendLine("}")
                }
                parsedPosts.add(
                    RedditPostItem(
                        id = id,
                        title = title,
                        author = author,
                        subreddit = sub,
                        score = score,
                        numComments = commentsCount,
                        permalink = permalink,
                        selftext = selftext,
                        codeSnippet = snippet
                    )
                )
            }
            return parsedPosts
        }

        fun parseCommentsJson(jsonText: String): List<RedditCommentItem> {
            val arr = JSONArray(jsonText)
            if (arr.length() < 2) return emptyList()
            val commentListing = arr.getJSONObject(1).getJSONObject("data").getJSONArray("children")
            val parsedComments = mutableListOf<RedditCommentItem>()
            for (i in 0 until minOf(commentListing.length(), 15)) {
                val cData = commentListing.optJSONObject(i)?.optJSONObject("data") ?: continue
                val author = cData.optString("author", "commenter")
                val body = cData.optString("body", "")
                val score = cData.optInt("score", 0)
                if (body.isNotBlank()) {
                    parsedComments.add(RedditCommentItem(author = author, body = body, score = score, depth = 0))
                }
            }
            return parsedComments
        }

        fun formatPostWithComments(post: RedditPostItem, comments: List<RedditCommentItem>): String {
            return buildString {
                appendLine(post.codeSnippet)
                appendLine()
                appendLine("/* === COMMENT THREADS (${comments.size}) === */")
                comments.forEachIndexed { idx, c ->
                    appendLine("mod comment_${idx}_u_${c.author} {")
                    appendLine("    // ▲ ${c.score}")
                    appendLine("    const BODY: &str = \"${c.body.replace("\"", "\\\"").take(220)}\";")
                    appendLine("}")
                }
            }
        }
    }
}
