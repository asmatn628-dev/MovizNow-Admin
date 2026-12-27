package com.moviznow.admin.data.local

import android.content.Context
import android.content.SharedPreferences
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.BatchMediaPreferences
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.util.CatalogSyncPayloadBuilder
import com.moviznow.admin.data.util.PlayStoreVersionState
import com.moviznow.admin.data.util.SavedRemoteSyncRecord
import com.moviznow.admin.data.util.SyncTargetType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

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
    private const val FILE_PENDING_ASSIGNED_BASELINE = "pending_assigned_content_baseline.json"
    private const val FILE_PENDING_MEMBERSHIP_BASELINE = "pending_membership_baseline.json"
    private const val FILE_SETTINGS_RAW = "settings_app_raw.json"
    private const val FILE_DOMAINS = "settings_domains.json"
    private const val FILE_INCOME = "income_cache.json"
    private const val FILE_NOTIF_HISTORY = "notif_history_cache.json"
    private const val FILE_NOTIF_TEMPLATES = "notif_templates_cache.json"
    private const val FILE_WHITELIST = "whitelist_cache.json"
    private const val KEY_CONTACTS_ACCOUNT = "selected_contacts_google_account"
    private const val KEY_CONTACTS_BRIDGE_ENABLED = "contacts_bridge_enabled"
    private const val KEY_CONTACTS_BRIDGE_LAST_DELTA_AT = "contacts_bridge_last_delta_at"
    private const val KEY_CONTACTS_BRIDGE_DEVICE_ID = "contacts_bridge_device_id"
    private const val KEY_BACKEND_SERVER_URL = "custom_backend_server_url"
    private const val FILE_BATCH_PREFS = "batch_media_prefs.json"
    private const val FILE_MEDIA_MODAL_PREFS = "media_modal_prefs.json"
    private const val FILE_ADMIN_PROFILE = "admin_profile_cache.json"
    private const val FILE_SYNCED_DIGESTS_GITHUB = "synced_digests_github.json"
    private const val FILE_SYNCED_DIGESTS_R2 = "synced_digests_r2.json"
    private const val FILE_SYNCED_DIGESTS_FIRESTORE = "synced_digests_firestore.json"
    private const val FILE_SYNCED_FIRESTORE_CHUNK_HASHES = "synced_firestore_chunk_hashes.json"
    private const val FILE_PLAYSTORE_CACHE = "playstore_version_cache.json"
    private const val FILE_R2_USER_REVIEWS_CACHE = "r2_user_reviews_cache.json"
    private const val FILE_USERS_REVIEWS_STATE = "users_reviews_state.json"
    private const val FILE_READ_EMAIL_IDS = "read_received_email_ids.json"
    private const val FILE_CONTACTS_SNAPSHOT = "waflow_contacts_snapshot.json"
    private const val FILE_CONTACTS_VERSION = "waflow_contacts_version.json"
    private const val FILE_CONTACTS_UPDATED_AT_MAP = "waflow_contacts_updated_at_map.json"
    private const val KEY_INCLUDE_FIRESTORE_SETTINGS_SYNC = "include_firestore_settings_sync"
    private const val KEY_PENDING_SETTINGS_UPDATES = "admin_pending_settings_updates"

    @Volatile
    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null
    private val notifLock = Any()
    private val contactsSyncLock = Any()
    private val _notificationHistoryUpdates = MutableSharedFlow<List<AppNotification>>(extraBufferCapacity = 8)
    val notificationHistoryUpdates: SharedFlow<List<AppNotification>> = _notificationHistoryUpdates.asSharedFlow()
    private val _contactsBridgeUpdates = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val contactsBridgeUpdates: SharedFlow<String> = _contactsBridgeUpdates.asSharedFlow()

    fun notifyContactsBridgeUpdated(updatedAt: String) {
        _contactsBridgeUpdates.tryEmit(updatedAt)
    }

    fun init(context: Context) {
        if (appContext == null) {
            synchronized(this) {
                if (appContext == null) {
                    appContext = context.applicationContext
                    prefs = appContext?.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                }
            }
        }
    }

    fun appContextOrNull(): Context? = appContext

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

    var lastUsersSyncUtc: String
        get() = prefs?.getString("last_users_sync_utc", "") ?: ""
        set(value) { prefs?.edit()?.putString("last_users_sync_utc", value)?.apply() }

    var lastFullRefreshAt: Long
        get() = prefs?.getLong("last_full_refresh_at", 0L) ?: 0L
        set(value) { prefs?.edit()?.putLong("last_full_refresh_at", value)?.apply() }

    var isBiometricLockEnabled: Boolean
        get() = prefs?.getBoolean("biometric_lock_enabled", false) ?: false
        set(value) { prefs?.edit()?.putBoolean("biometric_lock_enabled", value)?.apply() }

    var biometricLockTimeoutSec: Int
        get() = prefs?.getInt("biometric_lock_timeout_sec", 0) ?: 0
        set(value) { prefs?.edit()?.putInt("biometric_lock_timeout_sec", value)?.apply() }

    var adminFcmSyncedSig: String?
        get() = prefs?.getString("admin_fcm_synced_sig_v3", null)
        set(value) { prefs?.edit()?.putString("admin_fcm_synced_sig_v3", value)?.apply() }

    var adminFcmSyncedAt: Long
        get() = prefs?.getLong("admin_fcm_synced_at_v3", 0L) ?: 0L
        set(value) { prefs?.edit()?.putLong("admin_fcm_synced_at_v3", value)?.apply() }

    var lastFcmRegistryFetchAt: Long
        get() = prefs?.getLong("last_fcm_registry_fetch_at", 0L) ?: 0L
        set(value) { prefs?.edit()?.putLong("last_fcm_registry_fetch_at", value)?.apply() }

    fun saveFcmRegisteredUids(uids: Set<String>) {
        prefs?.edit()?.putStringSet("cached_fcm_registered_uids", uids.toSet())?.apply()
        lastFcmRegistryFetchAt = System.currentTimeMillis()
    }

    fun loadFcmRegisteredUids(): Set<String> {
        return prefs?.getStringSet("cached_fcm_registered_uids", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFcmWebRegisteredUids(uids: Set<String>) {
        prefs?.edit()?.putStringSet("cached_fcm_web_registered_uids", uids.toSet())?.apply()
    }

    fun loadFcmWebRegisteredUids(): Set<String> {
        return prefs?.getStringSet("cached_fcm_web_registered_uids", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFcmAndroidRegisteredUids(uids: Set<String>) {
        prefs?.edit()?.putStringSet("cached_fcm_android_registered_uids", uids.toSet())?.apply()
    }

    fun loadFcmAndroidRegisteredUids(): Set<String> {
        return prefs?.getStringSet("cached_fcm_android_registered_uids", emptySet())?.toSet() ?: emptySet()
    }

    fun hasStoredAdminData(): Boolean {
        val usersFile = file(FILE_USERS_CACHE)
        val catalogFile = file(FILE_CATALOG_CHUNKS)
        return (usersFile?.exists() == true && usersFile.length() > 4L) ||
            (catalogFile?.exists() == true && catalogFile.length() > 4L)
    }

    fun saveAdminProfile(profile: UserProfile) {
        val obj = JSONObject().apply {
            put("uid", profile.uid)
            put("email", profile.email)
            put("displayName", profile.displayName)
            if (!profile.photoURL.isNullOrBlank()) put("photoURL", profile.photoURL)
            put("role", profile.role)
            put("status", profile.status)
            if (!profile.phone.isNullOrBlank()) put("phone", profile.phone)
            if (!profile.expiryDate.isNullOrBlank()) put("expiryDate", profile.expiryDate)
            put("isUserManager", profile.isUserManager)
            put("permissions", JSONArray(profile.permissions))
        }
        writeJsonText(FILE_ADMIN_PROFILE, obj.toString())
    }

    fun loadAdminProfile(): UserProfile? {
        val raw = readJsonText(FILE_ADMIN_PROFILE) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val uid = o.optString("uid")
            if (uid.isBlank()) return@runCatching null
            UserProfile(
                uid = uid,
                email = o.optString("email"),
                displayName = o.optString("displayName"),
                photoURL = o.optString("photoURL").takeIf { it.isNotBlank() && it != "null" },
                role = o.optString("role").ifBlank { "user" },
                status = o.optString("status").ifBlank { "active" },
                phone = o.optString("phone").takeIf { it.isNotBlank() && it != "null" },
                expiryDate = o.optString("expiryDate").takeIf { it.isNotBlank() && it != "null" },
                isUserManager = o.optBoolean("isUserManager", false),
                permissions = jsonArrToList(o.optJSONArray("permissions"))
            )
        }.getOrNull()
    }

    fun clearAdminProfile() {
        runCatching {
            file(FILE_ADMIN_PROFILE)?.takeIf { it.exists() }?.delete()
        }
    }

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

    var includeFirestoreSettingsSync: Boolean
        get() = prefs?.getBoolean(KEY_INCLUDE_FIRESTORE_SETTINGS_SYNC, true) ?: true
        set(value) { prefs?.edit()?.putBoolean(KEY_INCLUDE_FIRESTORE_SETTINGS_SYNC, value)?.apply() }

    var pendingSettingsUpdates: Boolean
        get() = prefs?.getBoolean(KEY_PENDING_SETTINGS_UPDATES, false) ?: false
        set(value) { prefs?.edit()?.putBoolean(KEY_PENDING_SETTINGS_UPDATES, value)?.apply() }

    private fun targetDigestFileName(target: SyncTargetType): String = when (target) {
        SyncTargetType.GITHUB -> FILE_SYNCED_DIGESTS_GITHUB
        SyncTargetType.R2 -> FILE_SYNCED_DIGESTS_R2
        SyncTargetType.FIRESTORE -> FILE_SYNCED_DIGESTS_FIRESTORE
    }

    fun loadTargetSyncedDigests(target: SyncTargetType): MutableMap<String, SavedRemoteSyncRecord> {
        val raw = readJsonText(targetDigestFileName(target)) ?: return mutableMapOf()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, SavedRemoteSyncRecord>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val entry = obj.optJSONObject(k) ?: continue
                val digest = entry.optString("digest").trim()
                if (digest.isNotBlank()) {
                    val ver = entry.optString("remoteVersion").trim()
                        .ifBlank { entry.optString("githubVersion").trim() }
                    val playVer = entry.optString("playVersion").trim()
                        .takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                    val playBuild = if (entry.has("playBuild") && !entry.isNull("playBuild")) {
                        entry.optInt("playBuild", 0).takeIf { it > 0 }
                    } else null
                    out[k] = SavedRemoteSyncRecord(
                        digest = digest,
                        remoteVersion = ver,
                        playVersion = playVer,
                        playBuild = playBuild
                    )
                }
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    fun saveTargetSyncedDigests(target: SyncTargetType, map: Map<String, SavedRemoteSyncRecord>) {
        val obj = JSONObject()
        map.forEach { (k, rec) ->
            if (rec.digest.isNotBlank()) {
                obj.put(
                    k,
                    JSONObject().apply {
                        put("digest", rec.digest)
                        if (rec.remoteVersion.isNotBlank()) {
                            put("remoteVersion", rec.remoteVersion)
                        }
                        if (rec.playVersion.isNotBlank()) {
                            put("playVersion", rec.playVersion)
                        }
                        if (rec.playBuild != null && rec.playBuild > 0) {
                            put("playBuild", rec.playBuild)
                        }
                    }
                )
            }
        }
        writeJsonText(targetDigestFileName(target), obj.toString())
    }

    fun loadLocalPlayStoreState(): PlayStoreVersionState? {
        val raw = readJsonText(FILE_PLAYSTORE_CACHE) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val playVersion = obj.optString("playVersion").trim().takeIf { it != "null" }.orEmpty()
            val playBuild = if (obj.has("playBuild") && !obj.isNull("playBuild")) {
                obj.optInt("playBuild", 0).takeIf { it > 0 }
            } else null
            val playWhatsNew = obj.optString("playWhatsNew").takeIf { it != "null" }.orEmpty()
            val whatsNewEdited = obj.optBoolean("whatsNewEdited", false)
            val updatedAt = obj.optString("updatedAt").trim().takeIf { it != "null" }.orEmpty()
            if (playVersion.isBlank() && playBuild == null && playWhatsNew.isBlank() && !whatsNewEdited) {
                return@runCatching null
            }
            PlayStoreVersionState(
                playVersion = playVersion,
                playBuild = playBuild,
                playWhatsNew = playWhatsNew,
                whatsNewEdited = whatsNewEdited,
                updatedAt = updatedAt
            )
        }.getOrNull()
    }

    fun saveLocalPlayStoreState(state: PlayStoreVersionState?) {
        if (state == null) {
            runCatching { file(FILE_PLAYSTORE_CACHE)?.takeIf { it.exists() }?.delete() }
            return
        }
        val obj = JSONObject().apply {
            put("playVersion", state.playVersion)
            if (state.playBuild != null && state.playBuild > 0) {
                put("playBuild", state.playBuild)
            }
            if (state.playWhatsNew.isNotEmpty() || state.whatsNewEdited) {
                put("playWhatsNew", state.playWhatsNew)
            }
            if (state.whatsNewEdited) {
                put("whatsNewEdited", true)
            }
            if (state.updatedAt.isNotBlank()) {
                put("updatedAt", state.updatedAt)
            }
        }
        writeJsonText(FILE_PLAYSTORE_CACHE, obj.toString())
    }

    fun saveR2UserReviewsCache(reviewsJson: String) {
        writeJsonText(FILE_R2_USER_REVIEWS_CACHE, reviewsJson)
    }

    fun loadR2UserReviewsCache(): String? = readJsonText(FILE_R2_USER_REVIEWS_CACHE)

    data class UsersReviewsTrackState(
        val digest: String = "",
        val version: String = "",
        val count: Int = 0
    )

    fun loadUsersReviewsTrackState(): UsersReviewsTrackState? {
        val raw = readJsonText(FILE_USERS_REVIEWS_STATE) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            UsersReviewsTrackState(
                digest = obj.optString("digest").trim(),
                version = obj.optString("version").trim(),
                count = obj.optInt("count", 0)
            )
        }.getOrNull()
    }

    fun saveUsersReviewsTrackState(state: UsersReviewsTrackState) {
        val obj = JSONObject().apply {
            put("digest", state.digest)
            put("version", state.version)
            put("count", state.count)
        }
        writeJsonText(FILE_USERS_REVIEWS_STATE, obj.toString())
    }

    fun loadSyncedFirestoreChunkSignatures(): MutableMap<String, String> {
        val raw = readJsonText(FILE_SYNCED_FIRESTORE_CHUNK_HASHES) ?: return mutableMapOf()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val sig = obj.optString(k).trim()
                if (sig.isNotBlank()) out[k] = sig
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    fun saveSyncedFirestoreChunkSignatures(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            if (v.isNotBlank()) obj.put(k, v)
        }
        writeJsonText(FILE_SYNCED_FIRESTORE_CHUNK_HASHES, obj.toString())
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

    // ==================== SETTINGS, INCOME, NOTIFICATIONS & SYNC META CACHE ====================

    fun loadAppSettingsRaw(): Map<String, Any?>? {
        val raw = readJsonText(FILE_SETTINGS_RAW) ?: return null
        return runCatching { ChunkCodec.jsonToMap(JSONObject(raw)) }.getOrNull()
    }

    fun saveAppSettingsRaw(map: Map<String, Any?>) {
        writeJsonText(FILE_SETTINGS_RAW, ChunkCodec.mapToJson(map).toString())
    }

    fun loadDomainSettings(): DomainSettings? {
        val raw = readJsonText(FILE_DOMAINS) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            DomainSettings(
                hubcloud = o.optString("hubcloud").ifBlank { ChunkCodec.DEFAULT_HUBCLOUD_DOMAIN },
                moviesdrive = o.optString("moviesdrive").ifBlank { ChunkCodec.DEFAULT_MOVIESDRIVE_DOMAIN },
                skymovies = o.optString("skymovies").ifBlank { ChunkCodec.DEFAULT_SKYMOVIES_DOMAIN },
                filmygo = o.optString("filmygo").ifBlank { ChunkCodec.DEFAULT_FILMYGO_DOMAIN },
                hdhub4u = o.optString("hdhub4u").ifBlank { ChunkCodec.DEFAULT_HDHUB4U_DOMAIN },
                filmyfly = o.optString("filmyfly").ifBlank { ChunkCodec.DEFAULT_FILMYFLY_DOMAIN }
            )
        }.getOrNull()
    }

    fun saveDomainSettings(d: DomainSettings) {
        val o = JSONObject().apply {
            put("hubcloud", d.hubcloud)
            put("moviesdrive", d.moviesdrive)
            put("skymovies", d.skymovies)
            put("filmygo", d.filmygo)
            put("hdhub4u", d.hdhub4u)
            put("filmyfly", d.filmyfly)
        }
        writeJsonText(FILE_DOMAINS, o.toString())
    }

    fun loadBatchMediaPrefs(): BatchMediaPreferences? {
        val raw = readJsonText(FILE_BATCH_PREFS) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            BatchMediaPreferences(
                fetchTitle = o.optBoolean("fetchTitle", false),
                fetchSecondTitle = o.optBoolean("fetchSecondTitle", true),
                fetchPoster = o.optBoolean("fetchPoster", true),
                fetchBackdrop = o.optBoolean("fetchBackdrop", true),
                fetchDescription = o.optBoolean("fetchDescription", true),
                fetchTrailer = o.optBoolean("fetchTrailer", true),
                fetchGenres = o.optBoolean("fetchGenres", true),
                fetchLanguages = o.optBoolean("fetchLanguages", true),
                fetchQuality = o.optBoolean("fetchQuality", true),
                fetchCast = o.optBoolean("fetchCast", true),
                fetchImdbLink = o.optBoolean("fetchImdbLink", true),
                fetchImdbRating = o.optBoolean("fetchImdbRating", true),
                fetchYear = o.optBoolean("fetchYear", true),
                fetchReleaseDate = o.optBoolean("fetchReleaseDate", true),
                fetchRuntime = o.optBoolean("fetchRuntime", true),
                fetchCountry = o.optBoolean("fetchCountry", true),
                fetchOttPlatform = o.optBoolean("fetchOttPlatform", true),
                fetchSubtitles = o.optBoolean("fetchSubtitles", true),
                fetchSeasons = o.optBoolean("fetchSeasons", false),
                addUpcomingEpisodes = o.optBoolean("addUpcomingEpisodes", false),
                airDates = o.optBoolean("airDates", true)
            )
        }.getOrNull()
    }

    fun saveBatchMediaPrefs(p: BatchMediaPreferences) {
        val o = JSONObject().apply {
            put("fetchTitle", p.fetchTitle)
            put("fetchSecondTitle", p.fetchSecondTitle)
            put("fetchPoster", p.fetchPoster)
            put("fetchBackdrop", p.fetchBackdrop)
            put("fetchDescription", p.fetchDescription)
            put("fetchTrailer", p.fetchTrailer)
            put("fetchGenres", p.fetchGenres)
            put("fetchLanguages", p.fetchLanguages)
            put("fetchQuality", p.fetchQuality)
            put("fetchCast", p.fetchCast)
            put("fetchImdbLink", p.fetchImdbLink)
            put("fetchImdbRating", p.fetchImdbRating)
            put("fetchYear", p.fetchYear)
            put("fetchReleaseDate", p.fetchReleaseDate)
            put("fetchRuntime", p.fetchRuntime)
            put("fetchCountry", p.fetchCountry)
            put("fetchOttPlatform", p.fetchOttPlatform)
            put("fetchSubtitles", p.fetchSubtitles)
            put("fetchSeasons", p.fetchSeasons)
            put("addUpcomingEpisodes", p.addUpcomingEpisodes)
            put("airDates", p.airDates)
        }
        writeJsonText(FILE_BATCH_PREFS, o.toString())
    }

    data class MediaModalPrefs(
        val selectedFields: Set<String> = emptySet(),
        val includeEpisodeReleaseDates: Boolean = false,
        val includeEpisodeDescriptions: Boolean = false,
        val addUpcomingEpisodes: Boolean = false
    )

    fun loadMediaModalPrefs(): MediaModalPrefs? {
        val raw = readJsonText(FILE_MEDIA_MODAL_PREFS) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            MediaModalPrefs(
                selectedFields = jsonArrToSet(o.optJSONArray("selectedFields")),
                includeEpisodeReleaseDates = o.optBoolean("includeEpisodeReleaseDates", false),
                includeEpisodeDescriptions = o.optBoolean("includeEpisodeDescriptions", false),
                addUpcomingEpisodes = o.optBoolean("addUpcomingEpisodes", false)
            )
        }.getOrNull()
    }

    fun saveMediaModalPrefs(p: MediaModalPrefs) {
        val o = JSONObject().apply {
            put("selectedFields", JSONArray(p.selectedFields.toList()))
            put("includeEpisodeReleaseDates", p.includeEpisodeReleaseDates)
            put("includeEpisodeDescriptions", p.includeEpisodeDescriptions)
            put("addUpcomingEpisodes", p.addUpcomingEpisodes)
        }
        writeJsonText(FILE_MEDIA_MODAL_PREFS, o.toString())
    }

    fun hasIncomeCache(): Boolean = file(FILE_INCOME)?.exists() == true

    fun loadIncomeRecords(): List<IncomeRecord> {
        val raw = readJsonText(FILE_INCOME) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                IncomeRecord(
                    id = o.optString("id"),
                    userId = o.optString("userId").takeIf { it.isNotBlank() && it != "null" },
                    userName = o.optString("userName").ifBlank { "Anonymous" },
                    amount = o.optDouble("amount", 0.0),
                    description = o.optString("description"),
                    date = o.optString("date")
                )
            }.sortedByDescending { it.date }
        }.getOrDefault(emptyList())
    }

    fun saveIncomeRecords(list: List<IncomeRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                if (!r.userId.isNullOrBlank()) put("userId", r.userId)
                put("userName", r.userName)
                put("amount", r.amount)
                put("description", r.description)
                put("date", r.date)
            })
        }
        writeJsonText(FILE_INCOME, arr.toString())
    }

    fun hasNotificationHistoryCache(): Boolean = file(FILE_NOTIF_HISTORY)?.exists() == true

    private fun parseIsoMillis(raw: String): Long {
        val clean = raw.trim()
        if (clean.isBlank()) return 0L
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(clean)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    fun loadNotificationHistory(): List<AppNotification> {
        synchronized(notifLock) {
            val raw = readJsonText(FILE_NOTIF_HISTORY) ?: return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    AppNotification(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        body = o.optString("body"),
                        contentId = o.optString("contentId").takeIf { it.isNotBlank() && it != "null" },
                        posterUrl = o.optString("posterUrl").takeIf { it.isNotBlank() && it != "null" },
                        type = o.optString("type").ifBlank { "custom" },
                        targetAudience = o.optString("targetAudience").ifBlank { "all" },
                        targetUserIds = jsonArrToList(o.optJSONArray("targetUserIds")),
                        targetUserNames = jsonArrToList(o.optJSONArray("targetUserNames")),
                        buttonLabel = o.optString("buttonLabel").takeIf { it.isNotBlank() && it != "null" },
                        buttonUrl = o.optString("buttonUrl").takeIf { it.isNotBlank() && it != "null" },
                        sendFcm = o.optBoolean("sendFcm", !o.optBoolean("isFcmDisabled", false)),
                        sendEmail = o.optBoolean("sendEmail", false),
                        isFcmDisabled = o.optBoolean("isFcmDisabled", false),
                        createdAt = o.optString("createdAt"),
                        createdBy = o.optString("createdBy")
                    )
                }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
            }.getOrDefault(emptyList())
        }
    }

    fun saveNotificationHistory(list: List<AppNotification>) {
        synchronized(notifLock) {
            val sorted = list
                .sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                .take(100)
            val arr = JSONArray()
            sorted.forEach { n ->
                arr.put(JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("body", n.body)
                    if (!n.contentId.isNullOrBlank()) put("contentId", n.contentId)
                    if (!n.posterUrl.isNullOrBlank()) put("posterUrl", n.posterUrl)
                    put("type", n.type)
                    put("targetAudience", n.targetAudience)
                    put("targetUserIds", JSONArray(n.targetUserIds))
                    put("targetUserNames", JSONArray(n.targetUserNames))
                    if (!n.buttonLabel.isNullOrBlank()) put("buttonLabel", n.buttonLabel)
                    if (!n.buttonUrl.isNullOrBlank()) put("buttonUrl", n.buttonUrl)
                    put("sendFcm", n.sendFcm)
                    put("sendEmail", n.sendEmail)
                    put("isFcmDisabled", n.isFcmDisabled)
                    put("createdAt", n.createdAt)
                    put("createdBy", n.createdBy)
                })
            }
            writeJsonText(FILE_NOTIF_HISTORY, arr.toString())
            _notificationHistoryUpdates.tryEmit(sorted)
        }
    }

    fun appendNotificationHistory(notification: AppNotification, maxItems: Int = 100): List<AppNotification> {
        synchronized(notifLock) {
            val cleanId = notification.id.trim().ifBlank {
                "fcm_${System.currentTimeMillis()}_${(1000..9999).random()}"
            }
            val cleanTitle = notification.title.trim()
            val cleanBody = notification.body.trim()
            val cleanCreatedAt = notification.createdAt.trim().ifBlank { ChunkCodec.getNowUtcIso() }
            val incoming = notification.copy(
                id = cleanId,
                title = cleanTitle,
                body = cleanBody,
                createdAt = cleanCreatedAt
            )
            val incomingMs = parseIsoMillis(cleanCreatedAt)
            val current = loadNotificationHistory().toMutableList()
            val existingIdx = current.indexOfFirst { existing ->
                if (existing.id == cleanId) return@indexOfFirst true
                if (!existing.title.trim().equals(cleanTitle, ignoreCase = true) ||
                    !existing.body.trim().equals(cleanBody, ignoreCase = true)
                ) {
                    return@indexOfFirst false
                }
                val existingMs = parseIsoMillis(existing.createdAt)
                incomingMs == 0L || existingMs == 0L || kotlin.math.abs(incomingMs - existingMs) <= 90_000L
            }
            if (existingIdx >= 0) {
                val existing = current[existingIdx]
                current[existingIdx] = existing.copy(
                    contentId = existing.contentId ?: incoming.contentId,
                    posterUrl = existing.posterUrl ?: incoming.posterUrl,
                    buttonLabel = existing.buttonLabel ?: incoming.buttonLabel,
                    buttonUrl = existing.buttonUrl ?: incoming.buttonUrl,
                    targetUserIds = existing.targetUserIds.ifEmpty { incoming.targetUserIds },
                    targetUserNames = existing.targetUserNames.ifEmpty { incoming.targetUserNames },
                    createdBy = existing.createdBy.ifBlank { incoming.createdBy }
                )
            } else {
                current.add(0, incoming)
            }
            val sorted = current
                .sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                .take(maxItems)
            saveNotificationHistory(sorted)
            return sorted
        }
    }

    fun deleteNotificationHistoryItem(id: String): List<AppNotification> {
        synchronized(notifLock) {
            val next = loadNotificationHistory().filterNot { it.id == id }
            saveNotificationHistory(next)
            return next
        }
    }

    fun hasNotificationTemplatesCache(): Boolean = file(FILE_NOTIF_TEMPLATES)?.exists() == true

    fun loadNotificationTemplates(): List<NotificationTemplate> {
        val raw = readJsonText(FILE_NOTIF_TEMPLATES) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                NotificationTemplate(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    buttonLabel = o.optString("buttonLabel").takeIf { it.isNotBlank() && it != "null" },
                    buttonUrl = o.optString("buttonUrl").takeIf { it.isNotBlank() && it != "null" },
                    createdAt = o.optString("createdAt")
                )
            }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
        }.getOrDefault(emptyList())
    }

    fun saveNotificationTemplates(list: List<NotificationTemplate>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("title", t.title)
                put("body", t.body)
                if (!t.buttonLabel.isNullOrBlank()) put("buttonLabel", t.buttonLabel)
                if (!t.buttonUrl.isNullOrBlank()) put("buttonUrl", t.buttonUrl)
                put("createdAt", t.createdAt)
            })
        }
        writeJsonText(FILE_NOTIF_TEMPLATES, arr.toString())
    }

    fun hasWhitelistCache(): Boolean = file(FILE_WHITELIST)?.exists() == true

    fun loadWhitelistPhones(): List<String> {
        val raw = readJsonText(FILE_WHITELIST) ?: return emptyList()
        return runCatching { jsonArrToList(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveWhitelistPhones(list: List<String>) {
        writeJsonText(FILE_WHITELIST, JSONArray(list).toString())
    }

    fun loadSelectedContactsAccount(): String {
        return prefs?.getString(KEY_CONTACTS_ACCOUNT, null)?.trim()?.takeIf { it.isNotBlank() }
            ?: "wmoviznow@gmail.com"
    }

    fun saveSelectedContactsAccount(email: String) {
        prefs?.edit()?.putString(KEY_CONTACTS_ACCOUNT, email.trim().ifBlank { "wmoviznow@gmail.com" })?.apply()
    }

    fun isContactsBridgeEnabled(): Boolean {
        return prefs?.getBoolean(KEY_CONTACTS_BRIDGE_ENABLED, false) == true
    }

    fun saveContactsBridgeEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_CONTACTS_BRIDGE_ENABLED, enabled)?.apply()
    }

    fun loadLastContactsBridgeDeltaAt(): String {
        return prefs?.getString(KEY_CONTACTS_BRIDGE_LAST_DELTA_AT, "").orEmpty().trim()
    }

    fun saveLastContactsBridgeDeltaAt(iso: String) {
        prefs?.edit()?.putString(KEY_CONTACTS_BRIDGE_LAST_DELTA_AT, iso.trim())?.apply()
    }

    fun getOrCreateContactsBridgeDeviceId(): String {
        val existing = prefs?.getString(KEY_CONTACTS_BRIDGE_DEVICE_ID, null)?.trim()
        if (!existing.isNullOrBlank()) return existing
        val generated = "bridge_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
        prefs?.edit()?.putString(KEY_CONTACTS_BRIDGE_DEVICE_ID, generated)?.apply()
        return generated
    }

    data class ContactsVersionState(
        val versionHash: String = "",
        val count: Int = 0,
        val bytes: Int = 0,
        val generatedAt: String = "",
        val r2FileKey: String = "",
        val r2VersionHash: String = "",
        val r2UpdatedAt: String = "",
        val savedAccountVersions: Map<String, String> = emptyMap()
    )

    fun loadContactsSnapshotJson(): String? = readJsonText(FILE_CONTACTS_SNAPSHOT)

    fun saveContactsSnapshotJson(json: String) {
        writeJsonText(FILE_CONTACTS_SNAPSHOT, json)
    }

    fun loadContactsVersionState(): ContactsVersionState {
        return synchronized(contactsSyncLock) {
            val raw = readJsonText(FILE_CONTACTS_VERSION) ?: return@synchronized ContactsVersionState()
            runCatching {
                val o = JSONObject(raw)
                val savedMap = mutableMapOf<String, String>()
                o.optJSONObject("savedAccountVersions")?.let { obj ->
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val rawKey = keys.next()
                        val k = rawKey.trim().lowercase(Locale.US)
                        val v = obj.optString(rawKey, "").trim()
                        if (k.isNotBlank() && v.isNotBlank()) savedMap[k] = v
                    }
                }
                ContactsVersionState(
                    versionHash = o.optString("versionHash", "").trim(),
                    count = o.optInt("count", 0),
                    bytes = o.optInt("bytes", 0),
                    generatedAt = o.optString("generatedAt", "").trim(),
                    r2FileKey = o.optString("r2FileKey", "").trim(),
                    r2VersionHash = o.optString("r2VersionHash", "").trim(),
                    r2UpdatedAt = o.optString("r2UpdatedAt", "").trim(),
                    savedAccountVersions = savedMap
                )
            }.getOrDefault(ContactsVersionState())
        }
    }

    fun saveContactsVersionState(state: ContactsVersionState) {
        synchronized(contactsSyncLock) {
            val obj = JSONObject().apply {
                put("versionHash", state.versionHash)
                put("count", state.count)
                put("bytes", state.bytes)
                put("generatedAt", state.generatedAt)
                if (state.r2FileKey.isNotBlank()) put("r2FileKey", state.r2FileKey)
                if (state.r2VersionHash.isNotBlank()) put("r2VersionHash", state.r2VersionHash)
                if (state.r2UpdatedAt.isNotBlank()) put("r2UpdatedAt", state.r2UpdatedAt)
                val accObj = JSONObject()
                state.savedAccountVersions.forEach { (acc, hash) ->
                    val cleanKey = acc.trim().lowercase(Locale.US)
                    if (cleanKey.isNotBlank() && hash.isNotBlank()) accObj.put(cleanKey, hash)
                }
                put("savedAccountVersions", accObj)
            }
            writeJsonText(FILE_CONTACTS_VERSION, obj.toString())
        }
    }

    fun markContactsAccountSaved(accountKey: String, versionHash: String): ContactsVersionState {
        return synchronized(contactsSyncLock) {
            val current = loadContactsVersionState()
            val cleanKey = accountKey.trim().lowercase(Locale.US)
            if (cleanKey.isBlank() || versionHash.isBlank()) return@synchronized current
            val nextMap = current.savedAccountVersions.toMutableMap()
            nextMap[cleanKey] = versionHash
            val updated = current.copy(savedAccountVersions = nextMap)
            saveContactsVersionState(updated)
            updated
        }
    }

    fun loadContactsUpdatedAtMap(accountEmail: String): Map<String, String> {
        return synchronized(contactsSyncLock) {
            val accountKey = accountEmail.trim().lowercase(Locale.US).ifBlank { "default" }
            val raw = readJsonText(FILE_CONTACTS_UPDATED_AT_MAP) ?: return@synchronized emptyMap()
            runCatching {
                val root = JSONObject(raw)
                val accountsObj = root.optJSONObject("accounts") ?: return@runCatching emptyMap()
                val obj = accountsObj.optJSONObject(accountKey) ?: return@runCatching emptyMap()
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val rawKey = keys.next()
                    val k = rawKey.trim()
                    val v = obj.optString(rawKey, "").trim()
                    if (k.isNotBlank() && v.isNotBlank()) map[k] = v
                }
                map
            }.getOrDefault(emptyMap())
        }
    }

    fun saveContactsUpdatedAtMap(accountEmail: String, map: Map<String, String>) {
        synchronized(contactsSyncLock) {
            val accountKey = accountEmail.trim().lowercase(Locale.US).ifBlank { "default" }
            val root = runCatching {
                readJsonText(FILE_CONTACTS_UPDATED_AT_MAP)?.let { JSONObject(it) } ?: JSONObject()
            }.getOrDefault(JSONObject())
            val accountsObj = root.optJSONObject("accounts") ?: JSONObject()
            val accObj = JSONObject()
            map.forEach { (k, v) ->
                val ck = k.trim()
                val cv = v.trim()
                if (ck.isNotBlank() && cv.isNotBlank()) accObj.put(ck, cv)
            }
            accountsObj.put(accountKey, accObj)
            root.put("accounts", accountsObj)
            writeJsonText(FILE_CONTACTS_UPDATED_AT_MAP, root.toString())
        }
    }

    fun upsertContactUpdatedAt(accountEmail: String, uid: String?, phone: String?, updatedAtIso: String) {
        synchronized(contactsSyncLock) {
            val cleanIso = updatedAtIso.trim()
            if (cleanIso.isBlank()) return@synchronized
            val incomingMs = com.moviznow.admin.data.firebase.ChunkCodec.parseIsoTimestampMillis(cleanIso)
            val map = loadContactsUpdatedAtMap(accountEmail).toMutableMap()
            var changed = false
            val cleanUid = uid?.trim().orEmpty()
            if (cleanUid.isNotBlank()) {
                val existingMs = com.moviznow.admin.data.firebase.ChunkCodec.parseIsoTimestampMillis(map[cleanUid])
                if (incomingMs >= existingMs) {
                    map[cleanUid] = cleanIso
                    changed = true
                }
            }
            val digits = phone?.filter { it.isDigit() }.orEmpty()
            if (digits.length >= 7) {
                val key = "p:$digits"
                val existingMs = com.moviznow.admin.data.firebase.ChunkCodec.parseIsoTimestampMillis(map[key])
                if (incomingMs >= existingMs) {
                    map[key] = cleanIso
                    changed = true
                }
            }
            if (changed) saveContactsUpdatedAtMap(accountEmail, map)
        }
    }

    fun loadBackendServerUrl(): String? {
        return prefs?.getString(KEY_BACKEND_SERVER_URL, null)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun saveBackendServerUrl(url: String) {
        prefs?.edit()?.putString(KEY_BACKEND_SERVER_URL, url.trim().trimEnd('/'))?.apply()
    }

    fun clearBackendServerUrl() {
        prefs?.edit()?.remove(KEY_BACKEND_SERVER_URL)?.apply()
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
                val map = CatalogSyncPayloadBuilder.minifyPreservingUpdatedAt(item).toMutableMap()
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

    fun loadPendingAssignedBaseline(): Map<String, List<String>> {
        val raw = readJsonText(FILE_PENDING_ASSIGNED_BASELINE) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, List<String>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val uid = keys.next()
                out[uid] = jsonArrToList(obj.optJSONArray(uid))
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun savePendingAssignedBaseline(baseline: Map<String, List<String>>) {
        val obj = JSONObject()
        baseline.forEach { (uid, ids) ->
            obj.put(uid, JSONArray(ids))
        }
        writeJsonText(FILE_PENDING_ASSIGNED_BASELINE, obj.toString())
    }

    data class PendingMembershipBaseline(
        val snapshot: ChunkCodec.MembershipSnapshot,
        val rawExpiryDate: String?,
        val skipNotif: Boolean = false
    )

    fun loadPendingMembershipBaseline(): Map<String, PendingMembershipBaseline> {
        val raw = readJsonText(FILE_PENDING_MEMBERSHIP_BASELINE) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val out = mutableMapOf<String, PendingMembershipBaseline>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val uid = keys.next()
                val entry = obj.optJSONObject(uid) ?: continue
                val expiryInput = entry.optString("expiryInput", "")
                val status = entry.optString("status", "pending").ifBlank { "pending" }
                val role = entry.optString("role", "user").ifBlank { "user" }
                val rawExp = entry.optString("rawExpiryDate", "").takeIf { it.isNotBlank() && it != "null" }
                val skip = entry.optBoolean("skipNotif", false)
                out[uid] = PendingMembershipBaseline(
                    snapshot = ChunkCodec.MembershipSnapshot(
                        expiryInput = expiryInput,
                        status = status,
                        role = role
                    ),
                    rawExpiryDate = rawExp,
                    skipNotif = skip
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun savePendingMembershipBaseline(baseline: Map<String, PendingMembershipBaseline>) {
        val obj = JSONObject()
        baseline.forEach { (uid, entry) ->
            obj.put(
                uid,
                JSONObject().apply {
                    put("expiryInput", entry.snapshot.expiryInput)
                    put("status", entry.snapshot.status)
                    put("role", entry.snapshot.role)
                    if (!entry.rawExpiryDate.isNullOrBlank()) {
                        put("rawExpiryDate", entry.rawExpiryDate)
                    }
                    if (entry.skipNotif) {
                        put("skipNotif", true)
                    }
                }
            )
        }
        writeJsonText(FILE_PENDING_MEMBERSHIP_BASELINE, obj.toString())
    }

    fun loadReadEmailIds(): Set<String> {
        val raw = readJsonText(FILE_READ_EMAIL_IDS) ?: return emptySet()
        return runCatching { jsonArrToSet(JSONArray(raw)) }.getOrDefault(emptySet())
    }

    fun saveReadEmailIds(ids: Set<String>) {
        val trimmed = ids.toList().takeLast(500)
        writeJsonText(FILE_READ_EMAIL_IDS, JSONArray(trimmed).toString())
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
