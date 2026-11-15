package com.moviznow.admin.data.local

import android.content.Context
import android.content.SharedPreferences
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persistent disk cache for MovizNow Admin matching the Web Admin localStorage/IndexedDB architecture:
 * - Chunk version snapshots (chunk_meta/versions)
 * - Content chunks (movie_chunk_*, series_chunk_*)
 * - Users cache & sync_user_mtimes
 * - Taxonomy metadata (genres, languages, qualities) & collections
 * - Persistent uncommitted pending changes queues for BOTH Content/Taxonomy AND Users
 */
object LocalAdminCache {
    private const val PREF_NAME = "moviznow_admin_cache_prefs"
    private const val FILE_CHUNK_META = "chunk_meta_versions.json"
    private const val FILE_CATALOG_CHUNKS = "catalog_chunks.json"
    private const val FILE_USERS_CACHE = "users_cache.json"
    private const val FILE_USER_MTIMES = "sync_user_mtimes.json"
    private const val FILE_GENRES = "genres_cache.json"
    private const val FILE_LANGUAGES = "languages_cache.json"
    private const val FILE_QUALITIES = "qualities_cache.json"
    private const val FILE_COLLECTIONS = "collections_cache.json"
    private const val FILE_PENDING_CONTENT = "pending_content_state.json"
    private const val FILE_PENDING_USERS = "pending_user_updates.json"

    @Volatile
    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
            prefs = appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    private fun file(name: String): File? {
        val dir = appContext?.filesDir ?: return null
        return File(dir, name)
    }

    private fun readJsonText(fileName: String): String? = runCatching {
        val f = file(fileName) ?: return null
        if (!f.exists()) return null
        f.readText(Charsets.UTF_8)
    }.getOrNull()

    private fun writeJsonText(fileName: String, content: String) {
        runCatching {
            val f = file(fileName) ?: return
            f.writeText(content, Charsets.UTF_8)
        }
    }

    var lastCatalogRefreshAt: Long
        get() = prefs?.getLong("last_catalog_refresh_at", 0L) ?: 0L
        set(value) { prefs?.edit()?.putLong("last_catalog_refresh_at", value)?.apply() }

    var lastUsersRefreshAt: Long
        get() = prefs?.getLong("last_users_refresh_at", 0L) ?: 0L
        set(value) { prefs?.edit()?.putLong("last_users_refresh_at", value)?.apply() }

    // ==================== CHUNK META & USER MTIMES ====================

    fun loadChunkMetaVersions(): MutableMap<String, Any?> {
        val raw = readJsonText(FILE_CHUNK_META) ?: return mutableMapOf()
        return runCatching { ChunkCodec.jsonToMap(JSONObject(raw)).toMutableMap() }.getOrDefault(mutableMapOf())
    }

    fun saveChunkMetaVersions(map: Map<String, Any?>) {
        writeJsonText(FILE_CHUNK_META, ChunkCodec.mapToJson(map).toString())
    }

    fun loadUserMtimes(): MutableMap<String, String> {
        val raw = readJsonText(FILE_USER_MTIMES) ?: return mutableMapOf()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optString(k)
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    fun saveUserMtimes(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        writeJsonText(FILE_USER_MTIMES, obj.toString())
    }

    // ==================== CATALOG CHUNKS CACHE ====================

    @Suppress("UNCHECKED_CAST")
    fun loadCatalogChunks(): MutableMap<String, MutableMap<String, Map<String, Any?>>> {
        val raw = readJsonText(FILE_CATALOG_CHUNKS) ?: return mutableMapOf()
        return runCatching {
            val root = JSONObject(raw)
            val out = mutableMapOf<String, MutableMap<String, Map<String, Any?>>>()
            val cKeys = root.keys()
            while (cKeys.hasNext()) {
                val chunkId = cKeys.next()
                val itemsObj = root.optJSONObject(chunkId) ?: continue
                val chunkItems = mutableMapOf<String, Map<String, Any?>>()
                val iKeys = itemsObj.keys()
                while (iKeys.hasNext()) {
                    val itemId = iKeys.next()
                    val itemObj = itemsObj.optJSONObject(itemId) ?: continue
                    chunkItems[itemId] = ChunkCodec.jsonToMap(itemObj)
                }
                out[chunkId] = chunkItems
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    fun saveCatalogChunks(chunks: Map<String, Map<String, Map<String, Any?>>>) {
        val root = JSONObject()
        chunks.forEach { (chunkId, itemsMap) ->
            val itemsObj = JSONObject()
            itemsMap.forEach { (itemId, itemData) ->
                itemsObj.put(itemId, ChunkCodec.mapToJson(itemData))
            }
            root.put(chunkId, itemsObj)
        }
        writeJsonText(FILE_CATALOG_CHUNKS, root.toString())
    }

    // ==================== USERS RAW DOCS CACHE ====================

    fun loadUsersRawCache(): MutableMap<String, Map<String, Any?>> {
        val raw = readJsonText(FILE_USERS_CACHE) ?: return mutableMapOf()
        return runCatching {
            val root = JSONObject(raw)
            val out = mutableMapOf<String, Map<String, Any?>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val uid = keys.next()
                val obj = root.optJSONObject(uid) ?: continue
                out[uid] = ChunkCodec.jsonToMap(obj)
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    fun saveUsersRawCache(usersRaw: Map<String, Map<String, Any?>>) {
        val root = JSONObject()
        usersRaw.forEach { (uid, data) ->
            root.put(uid, ChunkCodec.mapToJson(data))
        }
        writeJsonText(FILE_USERS_CACHE, root.toString())
    }

    // ==================== TAXONOMY & COLLECTIONS CACHE ====================

    fun loadGenres(): List<Genre> {
        val raw = readJsonText(FILE_GENRES) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Genre(o.optString("id"), o.optString("name"), o.optInt("order", i + 1))
            }.sortedBy { it.order }
        }.getOrDefault(emptyList())
    }

    fun saveGenres(list: List<Genre>) {
        val arr = JSONArray()
        list.forEach { g ->
            arr.put(JSONObject().put("id", g.id).put("name", g.name).put("order", g.order))
        }
        writeJsonText(FILE_GENRES, arr.toString())
    }

    fun loadLanguages(): List<Language> {
        val raw = readJsonText(FILE_LANGUAGES) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Language(o.optString("id"), o.optString("name"), o.optInt("order", i + 1))
            }.sortedBy { it.order }
        }.getOrDefault(emptyList())
    }

    fun saveLanguages(list: List<Language>) {
        val arr = JSONArray()
        list.forEach { l ->
            arr.put(JSONObject().put("id", l.id).put("name", l.name).put("order", l.order))
        }
        writeJsonText(FILE_LANGUAGES, arr.toString())
    }

    fun loadQualities(): List<Quality> {
        val raw = readJsonText(FILE_QUALITIES) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                Quality(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    color = o.optString("color").takeIf { it.isNotBlank() && it != "null" },
                    order = o.optInt("order", i + 1)
                )
            }.sortedBy { it.order }
        }.getOrDefault(emptyList())
    }

    fun saveQualities(list: List<Quality>) {
        val arr = JSONArray()
        list.forEach { q ->
            arr.put(JSONObject().apply {
                put("id", q.id)
                put("name", q.name)
                if (!q.color.isNullOrBlank()) put("color", q.color)
                put("order", q.order)
            })
        }
        writeJsonText(FILE_QUALITIES, arr.toString())
    }

    fun loadCollections(): List<AppCollection> {
        val raw = readJsonText(FILE_COLLECTIONS) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val cids = o.optJSONArray("contentIds")
                val idList = (0 until (cids?.length() ?: 0)).mapNotNull { idx -> cids?.optString(idx)?.takeIf { s -> s.isNotBlank() } }
                AppCollection(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    description = o.optString("description").takeIf { it.isNotBlank() && it != "null" },
                    contentIds = idList,
                    order = o.optInt("order", i + 1),
                    createdAt = o.optString("createdAt"),
                    updatedAt = o.optString("updatedAt")
                )
            }.sortedBy { it.order }
        }.getOrDefault(emptyList())
    }

    fun saveCollections(list: List<AppCollection>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("title", c.title)
                if (!c.description.isNullOrBlank()) put("description", c.description)
                put("contentIds", JSONArray(c.contentIds))
                put("order", c.order)
                put("createdAt", c.createdAt)
                put("updatedAt", c.updatedAt)
            })
        }
        writeJsonText(FILE_COLLECTIONS, arr.toString())
    }

    // ==================== PERSISTENT PENDING QUEUES ====================

    data class PendingContentBundle(
        val contentUpdates: Map<String, ContentItem> = emptyMap(),
        val deletedContentIds: Set<String> = emptySet(),
        val contentReordered: Boolean = false,
        val collectionUpdates: Map<String, AppCollection> = emptyMap(),
        val deletedCollectionIds: Set<String> = emptySet(),
        val collectionsReordered: Boolean = false,
        val genreUpdates: Map<String, Genre> = emptyMap(),
        val deletedGenreIds: Set<String> = emptySet(),
        val genresReordered: Boolean = false,
        val languageUpdates: Map<String, Language> = emptyMap(),
        val deletedLanguageIds: Set<String> = emptySet(),
        val languagesReordered: Boolean = false,
        val qualityUpdates: Map<String, Quality> = emptyMap(),
        val deletedQualityIds: Set<String> = emptySet(),
        val qualitiesReordered: Boolean = false
    ) {
        val hasAny: Boolean
            get() = contentUpdates.isNotEmpty() || deletedContentIds.isNotEmpty() || contentReordered ||
                collectionUpdates.isNotEmpty() || deletedCollectionIds.isNotEmpty() || collectionsReordered ||
                genreUpdates.isNotEmpty() || deletedGenreIds.isNotEmpty() || genresReordered ||
                languageUpdates.isNotEmpty() || deletedLanguageIds.isNotEmpty() || languagesReordered ||
                qualityUpdates.isNotEmpty() || deletedQualityIds.isNotEmpty() || qualitiesReordered

        val contentCount: Int
            get() = contentUpdates.size + deletedContentIds.size + (if (contentReordered) 1 else 0)

        val taxonomyCount: Int
            get() = collectionUpdates.size + deletedCollectionIds.size + (if (collectionsReordered) 1 else 0) +
                genreUpdates.size + deletedGenreIds.size + (if (genresReordered) 1 else 0) +
                languageUpdates.size + deletedLanguageIds.size + (if (languagesReordered) 1 else 0) +
                qualityUpdates.size + deletedQualityIds.size + (if (qualitiesReordered) 1 else 0)
    }

    fun loadPendingContentBundle(): PendingContentBundle {
        val raw = readJsonText(FILE_PENDING_CONTENT) ?: return PendingContentBundle()
        return runCatching {
            val o = JSONObject(raw)
            val cUpd = mutableMapOf<String, ContentItem>()
            o.optJSONObject("contentUpdates")?.let { cu ->
                val keys = cu.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = cu.optJSONObject(k) ?: continue
                    cUpd[k] = ChunkCodec.expandContent(k, ChunkCodec.jsonToMap(m), m.optString("chunkId").ifBlank { null })
                }
            }
            val delC = jsonArrToSet(o.optJSONArray("deletedContentIds"))

            val colUpd = mutableMapOf<String, AppCollection>()
            o.optJSONObject("collectionUpdates")?.let { co ->
                val keys = co.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = co.optJSONObject(k) ?: continue
                    val ids = jsonArrToList(m.optJSONArray("contentIds"))
                    colUpd[k] = AppCollection(
                        id = m.optString("id").ifBlank { k },
                        title = m.optString("title"),
                        description = m.optString("description").takeIf { it.isNotBlank() && it != "null" },
                        contentIds = ids,
                        order = m.optInt("order", 0),
                        createdAt = m.optString("createdAt"),
                        updatedAt = m.optString("updatedAt")
                    )
                }
            }
            val delCol = jsonArrToSet(o.optJSONArray("deletedCollectionIds"))

            val genUpd = mutableMapOf<String, Genre>()
            o.optJSONObject("genreUpdates")?.let { go ->
                val keys = go.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = go.optJSONObject(k) ?: continue
                    genUpd[k] = Genre(m.optString("id").ifBlank { k }, m.optString("name"), m.optInt("order", 0))
                }
            }
            val delGen = jsonArrToSet(o.optJSONArray("deletedGenreIds"))

            val lanUpd = mutableMapOf<String, Language>()
            o.optJSONObject("languageUpdates")?.let { lo ->
                val keys = lo.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = lo.optJSONObject(k) ?: continue
                    lanUpd[k] = Language(m.optString("id").ifBlank { k }, m.optString("name"), m.optInt("order", 0))
                }
            }
            val delLan = jsonArrToSet(o.optJSONArray("deletedLanguageIds"))

            val quaUpd = mutableMapOf<String, Quality>()
            o.optJSONObject("qualityUpdates")?.let { qo ->
                val keys = qo.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val m = qo.optJSONObject(k) ?: continue
                    quaUpd[k] = Quality(
                        id = m.optString("id").ifBlank { k },
                        name = m.optString("name"),
                        color = m.optString("color").takeIf { it.isNotBlank() && it != "null" },
                        order = m.optInt("order", 0)
                    )
                }
            }
            val delQua = jsonArrToSet(o.optJSONArray("deletedQualityIds"))

            PendingContentBundle(
                contentUpdates = cUpd,
                deletedContentIds = delC,
                contentReordered = o.optBoolean("contentReordered", false),
                collectionUpdates = colUpd,
                deletedCollectionIds = delCol,
                collectionsReordered = o.optBoolean("collectionsReordered", false),
                genreUpdates = genUpd,
                deletedGenreIds = delGen,
                genresReordered = o.optBoolean("genresReordered", false),
                languageUpdates = lanUpd,
                deletedLanguageIds = delLan,
                languagesReordered = o.optBoolean("languagesReordered", false),
                qualityUpdates = quaUpd,
                deletedQualityIds = delQua,
                qualitiesReordered = o.optBoolean("qualitiesReordered", false)
            )
        }.getOrDefault(PendingContentBundle())
    }

    fun savePendingContentBundle(bundle: PendingContentBundle) {
        val root = JSONObject().apply {
            val cu = JSONObject()
            bundle.contentUpdates.forEach { (id, item) ->
                val map = ChunkCodec.minifyContent(item).toMutableMap()
                item.chunkId?.let { map["chunkId"] = it }
                map["type"] = item.type
                cu.put(id, ChunkCodec.mapToJson(map))
            }
            put("contentUpdates", cu)
            put("deletedContentIds", JSONArray(bundle.deletedContentIds.toList()))
            put("contentReordered", bundle.contentReordered)

            val colU = JSONObject()
            bundle.collectionUpdates.forEach { (id, col) ->
                colU.put(id, JSONObject().apply {
                    put("id", col.id)
                    put("title", col.title)
                    if (!col.description.isNullOrBlank()) put("description", col.description)
                    put("contentIds", JSONArray(col.contentIds))
                    put("order", col.order)
                    put("createdAt", col.createdAt)
                    put("updatedAt", col.updatedAt)
                })
            }
            put("collectionUpdates", colU)
            put("deletedCollectionIds", JSONArray(bundle.deletedCollectionIds.toList()))
            put("collectionsReordered", bundle.collectionsReordered)

            val gU = JSONObject()
            bundle.genreUpdates.forEach { (id, g) ->
                gU.put(id, JSONObject().put("id", g.id).put("name", g.name).put("order", g.order))
            }
            put("genreUpdates", gU)
            put("deletedGenreIds", JSONArray(bundle.deletedGenreIds.toList()))
            put("genresReordered", bundle.genresReordered)

            val lU = JSONObject()
            bundle.languageUpdates.forEach { (id, l) ->
                lU.put(id, JSONObject().put("id", l.id).put("name", l.name).put("order", l.order))
            }
            put("languageUpdates", lU)
            put("deletedLanguageIds", JSONArray(bundle.deletedLanguageIds.toList()))
            put("languagesReordered", bundle.languagesReordered)

            val qU = JSONObject()
            bundle.qualityUpdates.forEach { (id, q) ->
                qU.put(id, JSONObject().apply {
                    put("id", q.id)
                    put("name", q.name)
                    if (!q.color.isNullOrBlank()) put("color", q.color)
                    put("order", q.order)
                })
            }
            put("qualityUpdates", qU)
            put("deletedQualityIds", JSONArray(bundle.deletedQualityIds.toList()))
            put("qualitiesReordered", bundle.qualitiesReordered)
        }
        writeJsonText(FILE_PENDING_CONTENT, root.toString())
    }

    fun loadPendingUserUpdates(): Map<String, Map<String, Any?>> {
        val raw = readJsonText(FILE_PENDING_USERS) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, Map<String, Any?>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val uid = keys.next()
                val fields = obj.optJSONObject(uid) ?: continue
                out[uid] = ChunkCodec.jsonToMap(fields)
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun savePendingUserUpdates(pending: Map<String, Map<String, Any?>>) {
        val obj = JSONObject()
        pending.forEach { (uid, fields) ->
            obj.put(uid, ChunkCodec.mapToJson(fields))
        }
        writeJsonText(FILE_PENDING_USERS, obj.toString())
    }

    private fun jsonArrToSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
    }

    private fun jsonArrToList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }
}
