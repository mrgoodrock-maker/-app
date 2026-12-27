package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class SpeciesPhoto(
    val imageUrl: String,
    val attribution: String,
    val sourceName: String,
    val pageUrl: String = "",
)

/**
 * Fetches real, licensed biological photographs from public zero-key APIs
 * (iNaturalist Taxa API with Wikimedia Commons / Wikipedia REST fallback)
 * and preserves exact source + photographer/license attribution for display on the photo.
 */
object SpeciesPhotoApi {
    private val cache = ConcurrentHashMap<String, SpeciesPhoto>()
    private val missCache = ConcurrentHashMap.newKeySet<String>()

    suspend fun fetchPhoto(scientificName: String, commonName: String = ""): SpeciesPhoto? {
        val sci = scientificName.trim()
        val com = commonName.trim()
        val key = (sci.ifBlank { com }).lowercase()
        if (key.isEmpty()) return null
        cache[key]?.let { return it }
        if (missCache.contains(key)) return null

        return withContext(Dispatchers.IO) {
            val fromInat = fetchFromINaturalist(sci.ifBlank { com })
            val result = fromInat ?: if (sci.isNotBlank()) fetchFromWikipedia(sci) else null
            if (result != null) {
                cache[key] = result
            } else {
                missCache.add(key)
            }
            result
        }
    }

    private fun fetchFromINaturalist(query: String): SpeciesPhoto? {
        var conn: HttpURLConnection? = null
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://api.inaturalist.org/v1/taxa?q=$encoded&per_page=3&order=desc&order_by=observations_count")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "EcoSurveyApp/1.3.0")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val results = JSONObject(body).optJSONArray("results") ?: return null
            for (i in 0 until results.length()) {
                val taxon = results.optJSONObject(i) ?: continue
                val photo = taxon.optJSONObject("default_photo") ?: continue
                val imgUrl = photo.optString("medium_url")
                    .ifBlank { photo.optString("url") }
                    .trim()
                if (!imgUrl.startsWith("https://")) continue
                val rawAttr = photo.optString("attribution").trim()
                    .replace(Regex("\\s+"), " ")
                    .ifBlank { "iNaturalist 使用者" }
                val id = taxon.optInt("id", 0)
                return SpeciesPhoto(
                    imageUrl = imgUrl,
                    attribution = rawAttr.take(64),
                    sourceName = "iNaturalist",
                    pageUrl = if (id > 0) "https://www.inaturalist.org/taxa/$id" else "https://www.inaturalist.org/",
                )
            }
            null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fetchFromWikipedia(scientificName: String): SpeciesPhoto? {
        var conn: HttpURLConnection? = null
        return try {
            val slug = URLEncoder.encode(scientificName.replace(" ", "_"), "UTF-8")
            val url = URL("https://en.wikipedia.org/api/rest_v1/page/summary/$slug")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "EcoSurveyApp/1.3.0")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val thumb = json.optJSONObject("thumbnail")?.optString("source").orEmpty().trim()
            if (!thumb.startsWith("https://")) return null
            val pageUrl = json.optJSONObject("content_urls")
                ?.optJSONObject("desktop")
                ?.optString("page")
                .orEmpty()
            SpeciesPhoto(
                imageUrl = thumb,
                attribution = "Wikimedia Commons / Wikipedia",
                sourceName = "Wikimedia",
                pageUrl = pageUrl.ifBlank { "https://commons.wikimedia.org/" },
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
