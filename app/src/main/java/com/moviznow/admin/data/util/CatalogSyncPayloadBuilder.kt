package com.moviznow.admin.data.util

import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.Quality
import org.json.JSONArray
import org.json.JSONObject

data class CatalogSyncPayload(
    val files: JSONArray,
    val deletePaths: JSONArray,
    val versionUpdates: JSONObject,
    val fileCount: Int,
    val deleteCount: Int,
    val movieChunkCount: Int,
    val seriesChunkCount: Int,
    val rebalancedContent: List<ContentItem>,
    val rebalancedChunks: Map<String, Map<String, Map<String, Any?>>>,
    val didBuildContent: Boolean,
    val didBuildTaxonomy: Boolean,
    val didBuildCollections: Boolean,
    val skippedReasons: List<String> = emptyList()
)

object CatalogSyncPayloadBuilder {
    private val CONTENT_CHUNK_FILE_REGEX = Regex("^(?:movie_chunk_|series_chunk_)[A-Za-z0-9._-]+\\.json$")

    fun isSeriesItem(item: ContentItem): Boolean {
        val cleanType = item.type.trim().lowercase()
        return when {
            cleanType == "series" || cleanType == "tv" || cleanType == "show" -> true
            cleanType == "movie" || cleanType == "film" -> false
            else -> item.seasons.isNotEmpty()
        }
    }

    fun minifyPreservingUpdatedAt(item: ContentItem): Map<String, Any> {
        val base = ChunkCodec.minifyContent(item).toMutableMap()
        val preservedUpd = item.updatedAt.trim().takeIf { it.isNotBlank() && it != "null" }
            ?: item.createdAt.trim().takeIf { it.isNotBlank() && it != "null" }
        if (preservedUpd != null) {
            base["upd"] = preservedUpd
        }
        return base
    }

    private fun extractTimestampPart(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val ts = raw.substringBefore(",").trim()
        return ts.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun getRemoteChunkTimestamp(versionJson: JSONObject, chunkId: String): String? {
        val (mapKey, prefix) = when {
            chunkId.startsWith("movie_chunk_") -> "movie_chunks" to "movie_chunk_"
            chunkId.startsWith("series_chunk_") -> "series_chunks" to "series_chunk_"
            else -> return null
        }
        val suffix = chunkId.removePrefix(prefix)
        val mapObj = versionJson.optJSONObject(mapKey) ?: return null
        return extractTimestampPart(mapObj.optString(suffix))
    }

    fun build(
        allContent: List<ContentItem>,
        genres: List<Genre>,
        languages: List<Language>,
        qualities: List<Quality>,
        collections: List<AppCollection>,
        remoteVersionJson: JSONObject = JSONObject(),
        remoteExistingFiles: List<String> = emptyList(),
        includeContent: Boolean = true,
        includeTaxonomy: Boolean = true,
        includeCollections: Boolean = true
    ): CatalogSyncPayload {
        val files = JSONArray()
        val deletePaths = JSONArray()
        val removeChunkIds = JSONArray()
        val chunksVersionMap = JSONObject()
        val versionUpdates = JSONObject()
        val skippedReasons = mutableListOf<String>()

        val sortedContent = allContent
            .sortedWith(
                compareByDescending<ContentItem> { it.order }
                    .thenByDescending { it.createdAt }
            )
            .distinctBy { it.id }
        val rebalancedContent = mutableListOf<ContentItem>()
        val rebalancedChunks = linkedMapOf<String, Map<String, Map<String, Any?>>>()
        var movieChunkCount = 0
        var seriesChunkCount = 0
        var didBuildContent = false
        var didBuildTaxonomy = false
        var didBuildCollections = false

        if (includeContent) {
            if (sortedContent.isEmpty()) {
                // Never wipe remote content chunks when local content list is empty
                skippedReasons.add("content skipped (local empty)")
            } else {
                didBuildContent = true
                val activeChunkIds = linkedSetOf<String>()
                val (series, movies) = sortedContent.partition { isSeriesItem(it) }

                fun emitChunkSlice(chunkId: String, normalizedType: String, slice: List<ContentItem>) {
                    val itemsJson = JSONObject()
                    val itemsMap = linkedMapOf<String, Map<String, Any?>>()
                    slice.forEach { item ->
                        val withChunk = item.copy(type = normalizedType, chunkId = chunkId)
                        rebalancedContent.add(withChunk)
                        val minified = minifyPreservingUpdatedAt(withChunk)
                        itemsMap[withChunk.id] = minified
                        itemsJson.put(withChunk.id, ChunkCodec.mapToJson(minified))
                    }
                    val actualCount = itemsJson.length()
                    val filePath = "data/$chunkId.json"
                    val remoteTs = getRemoteChunkTimestamp(remoteVersionJson, chunkId)
                    val updatedAt = ChunkCodec.getNewerUtcIso(remoteTs)

                    val chunkPayload = JSONObject().apply {
                        put("chunkId", chunkId)
                        put("updatedAt", updatedAt)
                        put("count", actualCount)
                        put("items", itemsJson)
                    }
                    files.put(
                        JSONObject().apply {
                            put("path", filePath)
                            put("content", chunkPayload.toString())
                        }
                    )
                    chunksVersionMap.put(
                        chunkId,
                        JSONObject().apply {
                            put("updatedAt", updatedAt)
                            put("count", actualCount)
                            put("path", filePath)
                        }
                    )
                    activeChunkIds.add(chunkId)
                    rebalancedChunks[chunkId] = itemsMap
                }

                movies.chunked(ChunkCodec.CONTENT_CHUNK_MOVIE_SIZE).forEachIndexed { idx, slice ->
                    emitChunkSlice("movie_chunk_$idx", "movie", slice)
                    movieChunkCount++
                }
                series.chunked(ChunkCodec.CONTENT_CHUNK_SERIES_SIZE).forEachIndexed { idx, slice ->
                    emitChunkSlice("series_chunk_$idx", "series", slice)
                    seriesChunkCount++
                }

                // Mark obsolete remote movie_chunk_* / series_chunk_* files for removal
                remoteExistingFiles.forEach { rawName ->
                    val cleanName = rawName.trim().removePrefix("/").removePrefix("data/")
                    if (CONTENT_CHUNK_FILE_REGEX.matches(cleanName)) {
                        val chunkId = cleanName.removeSuffix(".json")
                        if (!activeChunkIds.contains(chunkId)) {
                            deletePaths.put("data/$cleanName")
                            removeChunkIds.put(chunkId)
                        }
                    }
                }

                versionUpdates.put("chunks", chunksVersionMap)
                if (removeChunkIds.length() > 0) {
                    versionUpdates.put("removeChunkIds", removeChunkIds)
                }
            }
        } else {
            rebalancedContent.addAll(sortedContent)
        }

        if (includeTaxonomy) {
            if (genres.isEmpty() && languages.isEmpty() && qualities.isEmpty()) {
                skippedReasons.add("metadata skipped (local empty)")
            } else {
                didBuildTaxonomy = true
                val remoteMetaTs = extractTimestampPart(remoteVersionJson.optString("metadata"))
                val metaUpdatedAt = ChunkCodec.getNewerUtcIso(remoteMetaTs)

                val sortedGenres = genres.sortedBy { it.order }
                val sortedLangs = languages.sortedBy { it.order }
                val sortedQuals = qualities.sortedBy { it.order }

                val genresArr = JSONArray().apply {
                    sortedGenres.forEachIndexed { idx, g ->
                        put(
                            JSONObject().apply {
                                put("id", g.id)
                                put("name", g.name)
                                put("order", idx + 1)
                            }
                        )
                    }
                }
                val langsArr = JSONArray().apply {
                    sortedLangs.forEachIndexed { idx, l ->
                        put(
                            JSONObject().apply {
                                put("id", l.id)
                                put("name", l.name)
                                put("order", idx + 1)
                            }
                        )
                    }
                }
                val qualsArr = JSONArray().apply {
                    sortedQuals.forEachIndexed { idx, q ->
                        put(
                            JSONObject().apply {
                                put("id", q.id)
                                put("name", q.name)
                                put("order", idx + 1)
                                if (!q.color.isNullOrBlank()) put("color", q.color)
                            }
                        )
                    }
                }

                val metadataPayload = JSONObject().apply {
                    put("updatedAt", metaUpdatedAt)
                    put("genres", genresArr)
                    put("languages", langsArr)
                    put("qualities", qualsArr)
                }
                files.put(
                    JSONObject().apply {
                        put("path", "data/metadata.json")
                        put("content", metadataPayload.toString())
                    }
                )
                versionUpdates.put(
                    "metadata",
                    JSONObject().apply {
                        put("updatedAt", metaUpdatedAt)
                        put("path", "data/metadata.json")
                    }
                )
            }
        }

        if (includeCollections) {
            if (collections.isEmpty()) {
                skippedReasons.add("collections skipped (local empty)")
            } else {
                didBuildCollections = true
                val remoteColTs = extractTimestampPart(remoteVersionJson.optString("Collections"))
                    ?: extractTimestampPart(remoteVersionJson.optString("collections"))
                val colUpdatedAt = ChunkCodec.getNewerUtcIso(remoteColTs)
                val sortedCollections = collections.sortedBy { it.order }

                val itemsObj = JSONObject()
                sortedCollections.forEachIndexed { idx, col ->
                    itemsObj.put(
                        col.id,
                        JSONObject().apply {
                            put("id", col.id)
                            put("title", col.title)
                            put("description", col.description ?: "")
                            put("contentIds", JSONArray(col.contentIds))
                            put("order", idx + 1)
                            put("createdAt", col.createdAt.ifBlank { colUpdatedAt })
                            put("updatedAt", col.updatedAt.ifBlank { colUpdatedAt })
                        }
                    )
                }

                val collectionsPayload = JSONObject().apply {
                    put("updatedAt", colUpdatedAt)
                    put("latestChunkId", "collection_chunk_0")
                    put("count", sortedCollections.size)
                    put("items", itemsObj)
                }
                files.put(
                    JSONObject().apply {
                        put("path", "data/collections.json")
                        put("content", collectionsPayload.toString())
                    }
                )
                versionUpdates.put(
                    "collections",
                    JSONObject().apply {
                        put("updatedAt", colUpdatedAt)
                        put("latestChunkId", "collection_chunk_0")
                        put("count", sortedCollections.size)
                        put("path", "data/collections.json")
                    }
                )
            }
        }

        return CatalogSyncPayload(
            files = files,
            deletePaths = deletePaths,
            versionUpdates = versionUpdates,
            fileCount = files.length(),
            deleteCount = deletePaths.length(),
            movieChunkCount = movieChunkCount,
            seriesChunkCount = seriesChunkCount,
            rebalancedContent = rebalancedContent,
            rebalancedChunks = rebalancedChunks,
            didBuildContent = didBuildContent,
            didBuildTaxonomy = didBuildTaxonomy,
            didBuildCollections = didBuildCollections,
            skippedReasons = skippedReasons
        )
    }
}
