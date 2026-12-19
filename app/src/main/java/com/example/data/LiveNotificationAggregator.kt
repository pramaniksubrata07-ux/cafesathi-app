package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Xml
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FeedSourceConfig(
    val id: String,
    val name: String,
    val type: String, // "rss" or "json"
    val url: String,
    val defaultRegion: String = "Central Govt",
    val defaultRecordType: String = "exam",
    val enabled: Boolean = true
)

data class FeedSyncResult(
    val alerts: List<ExamAlert>,
    val syncedFromLive: Boolean,
    val statusNote: String
)

class LocalFeedSourceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSources(): List<FeedSourceConfig> {
        val raw = prefs.getString(KEY_SOURCES, null)
        if (raw.isNullOrBlank()) return DEFAULT_SOURCES
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isEmpty()) continue
                    add(
                        FeedSourceConfig(
                            id = obj.optString("id").ifBlank { "src_$i" },
                            name = obj.optString("name").ifBlank { "Custom Feed ${i + 1}" },
                            type = obj.optString("type").lowercase(Locale.ROOT).let { if (it == "json") "json" else "rss" },
                            url = url,
                            defaultRegion = obj.optString("defaultRegion").ifBlank { "Central Govt" },
                            defaultRecordType = obj.optString("defaultRecordType").ifBlank { "exam" },
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }.ifEmpty { DEFAULT_SOURCES }
        }.getOrDefault(DEFAULT_SOURCES)
    }

    fun saveSources(sources: List<FeedSourceConfig>) {
        val arr = JSONArray()
        sources.forEach { src ->
            arr.put(JSONObject().apply {
                put("id", src.id)
                put("name", src.name)
                put("type", src.type)
                put("url", src.url)
                put("defaultRegion", src.defaultRegion)
                put("defaultRecordType", src.defaultRecordType)
                put("enabled", src.enabled)
            })
        }
        prefs.edit().putString(KEY_SOURCES, arr.toString()).apply()
    }

    fun resetDefaults(): List<FeedSourceConfig> {
        saveSources(DEFAULT_SOURCES)
        return DEFAULT_SOURCES
    }

    companion object {
        private const val PREFS_NAME = "cafesathi_feed_sources_v1"
        private const val KEY_SOURCES = "sources_json"

        val DEFAULT_SOURCES = listOf(
            FeedSourceConfig(
                id = "central_exams_rss",
                name = "Central Exams RSS",
                type = "rss",
                url = "https://news.google.com/rss/search?q=SSC+UPSC+RRB+recruitment+notification+India&hl=en-IN&gl=IN&ceid=IN:en",
                defaultRegion = "Central Govt",
                defaultRecordType = "exam",
                enabled = true
            ),
            FeedSourceConfig(
                id = "wb_schemes_exams_rss",
                name = "WB Schemes & Jobs RSS",
                type = "rss",
                url = "https://news.google.com/rss/search?q=West+Bengal+WBPSC+WBPRB+SVMCM+Lakshmir+Bhandar+scheme+notice&hl=en-IN&gl=IN&ceid=IN:en",
                defaultRegion = "West Bengal",
                defaultRecordType = "scheme",
                enabled = true
            )
        )
    }
}

object LiveNotificationAggregator {

    private const val CHANNEL_ID = "cafesathi_exam_alerts"

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchMergedAlerts(
        firestoreDocs: List<GlobalNotificationDoc>,
        sources: List<FeedSourceConfig> = LocalFeedSourceStore.DEFAULT_SOURCES
    ): FeedSyncResult = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val fromFirestore = firestoreDocs.map { doc ->
            val daysLeft = if (doc.lastDateEpochMs > 0L) {
                ((doc.lastDateEpochMs - nowMs) / (1000L * 60L * 60L * 24L)).toInt()
            } else null
            val detectedType = FeedWorkerEngine.detectRecordType(doc.title, doc.vacancyFeeSummary, "exam")
            val detectedRegion = FeedWorkerEngine.detectRegion(doc.title, doc.authority, doc.category)
            val tags = buildList {
                add(doc.category)
                if (detectedRegion.isNotBlank() && none { it.equals(detectedRegion, ignoreCase = true) }) add(detectedRegion)
                if (detectedType == "scheme") add("Schemes")
                if (daysLeft != null && daysLeft in 0..10) add("Closing Soon")
            }
            CountdownEngine.enrichAlert(
                ExamAlert(
                    id = "fs_${doc.id.ifBlank { doc.title.hashCode().toString() }}",
                    title = doc.title,
                    titleBn = doc.titleBn,
                    authority = doc.authority.ifBlank { "Verified Desk" },
                    category = doc.category.ifBlank { if (detectedType == "scheme") "Welfare Scheme" else "Central Govt" },
                    tags = tags,
                    startDate = doc.startDate.ifBlank { "Active" },
                    lastDate = doc.lastDate.ifBlank { "See Portal" },
                    daysRemaining = daysLeft,
                    vacancyFeeSummary = doc.vacancyFeeSummary.ifBlank { "Official notice verified" },
                    photoRule = doc.photoRule.ifBlank { "20KB–50KB JPG" },
                    sigRule = doc.sigRule.ifBlank { "10KB–20KB JPG" },
                    requiredDocs = doc.requiredDocs.ifEmpty { listOf("Check official portal notification") },
                    officialUrl = doc.officialUrl.ifBlank { "https://ssc.gov.in" },
                    directNotificationUrl = doc.officialUrl.ifBlank { "https://ssc.gov.in" },
                    pinned = doc.pinned,
                    source = "Firestore Live",
                    recordType = detectedType,
                    region = detectedRegion
                )
            )
        }

        val activeSources = sources.filter { it.enabled && it.url.startsWith("http", ignoreCase = true) }
        val fetchedBatches = mutableListOf<ExamAlert>()
        var succeededSources = 0
        var failedSources = 0

        activeSources.forEach { src ->
            val batch = runCatching { fetchSource(src) }.getOrNull()
            if (batch != null) {
                if (batch.isNotEmpty()) succeededSources++
                fetchedBatches.addAll(batch.take(8))
            } else {
                failedSources++
            }
        }

        val seedAndFallback = buildList {
            addAll(fromFirestore.sortedByDescending { it.pinned })
            addAll(fetchedBatches)
            addAll(CatalogData.fallbackAlerts)
        }
        val combined = FeedWorkerEngine.dedupeAndUpsert(emptyList(), seedAndFallback).items

        val live = fromFirestore.isNotEmpty() || fetchedBatches.isNotEmpty()
        val note = buildString {
            when {
                fromFirestore.isNotEmpty() && fetchedBatches.isNotEmpty() ->
                    append("Synced ${fromFirestore.size} Firestore + ${fetchedBatches.size} feed items")
                fetchedBatches.isNotEmpty() ->
                    append("Synced ${fetchedBatches.size} items from $succeededSources/${activeSources.size} feeds")
                fromFirestore.isNotEmpty() ->
                    append("Synced ${fromFirestore.size} live Firestore notices")
                else ->
                    append("Offline-safe catalog active")
            }
            if (failedSources > 0) append(" ($failedSources failed)")
        }

        FeedSyncResult(alerts = combined, syncedFromLive = live, statusNote = note)
    }

    private fun fetchSource(source: FeedSourceConfig): List<ExamAlert> {
        val request = Request.Builder()
            .url(source.url.trim())
            .header("User-Agent", "CafeSathi-FeedWorker/1.0")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            val body = response.body?.string()?.trim().orEmpty()
            if (body.isEmpty()) return emptyList()
            return if (source.type.equals("json", ignoreCase = true) || body.startsWith("{") || body.startsWith("[")) {
                parseJsonFeed(body, source)
            } else {
                parseRssXml(body, source)
            }
        }
    }

    private fun parseJsonFeed(jsonText: String, source: FeedSourceConfig): List<ExamAlert> {
        val dryRun = ExamJsonImporter.dryRunParse(jsonText, emptySet())
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ENGLISH).format(Date())
        return dryRun.parsedAlerts.map { item ->
            val recType = item.recordType.ifBlank {
                FeedWorkerEngine.detectRecordType(item.title, item.vacancyFeeSummary, source.defaultRecordType)
            }
            val reg = item.region.ifBlank {
                FeedWorkerEngine.detectRegion(item.title, item.authority, source.defaultRegion)
            }
            CountdownEngine.enrichAlert(
                item.copy(
                    source = source.name,
                    recordType = recType,
                    region = reg,
                    updatedAt = item.updatedAt.ifBlank { nowIso }
                )
            )
        }
    }

    private fun parseRssXml(xml: String, source: FeedSourceConfig): List<ExamAlert> {
        val results = mutableListOf<ExamAlert>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var link = ""
        var pubDate = ""
        var description = ""
        var event = parser.eventType

        while (event != XmlPullParser.END_DOCUMENT && results.size < 10) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name.lowercase(Locale.ROOT)) {
                        "item" -> {
                            insideItem = true
                            title = ""
                            link = ""
                            pubDate = ""
                            description = ""
                        }
                        "title" -> if (insideItem) title = parser.nextText().trim()
                        "link" -> if (insideItem) link = parser.nextText().trim()
                        "pubdate" -> if (insideItem) pubDate = parser.nextText().trim()
                        "description" -> if (insideItem) {
                            description = parser.nextText().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                        insideItem = false
                        val cleanTitle = title.substringBefore(" - ").trim().take(120)
                        val cleanLink = link.trim()
                        if (cleanTitle.isNotBlank() && cleanLink.startsWith("http", ignoreCase = true)) {
                            val authority = title.substringAfterLast(" - ", source.name).trim().take(60).ifBlank { source.name }
                            val recordType = FeedWorkerEngine.detectRecordType(cleanTitle, description, source.defaultRecordType)
                            val region = FeedWorkerEngine.detectRegion(cleanTitle, authority, source.defaultRegion)
                            val lower = "$cleanTitle $description".lowercase(Locale.ROOT)
                            val category = when {
                                lower.contains("admit") || lower.contains("hall ticket") -> "Admit Card"
                                lower.contains("result") || lower.contains("merit") -> "Result"
                                lower.contains("answer key") -> "Answer Key"
                                lower.contains("scholarship") || lower.contains("svmcm") -> "Scholarship"
                                recordType == "scheme" -> "Welfare Scheme"
                                region == "West Bengal" -> "West Bengal"
                                else -> "Central Govt"
                            }
                            val urlVal = DirectUrlValidator.validate(cleanLink)
                            val slugId = "${FeedWorkerEngine.slugKey(region)}-${FeedWorkerEngine.slugKey(cleanTitle).take(44)}"
                            results.add(
                                CountdownEngine.enrichAlert(
                                    ExamAlert(
                                        id = slugId,
                                        title = cleanTitle,
                                        titleBn = "",
                                        authority = authority,
                                        category = category,
                                        tags = buildList {
                                            add(category)
                                            if (region.isNotBlank() && none { it.equals(region, true) }) add(region)
                                            if (recordType == "scheme") add("Schemes")
                                        },
                                        startDate = pubDate.take(16).ifBlank { "Recent" },
                                        lastDate = "Check Official Notice",
                                        daysRemaining = null,
                                        vacancyFeeSummary = if (description.isNotBlank()) description.take(110) else "Auto-ingested; verify dates on official portal",
                                        photoRule = "Check notification PDF for exact KB rules",
                                        sigRule = "Standard 10KB–20KB JPG typically required",
                                        requiredDocs = listOf("Verify full PDF notice from link below"),
                                        officialUrl = cleanLink,
                                        directNotificationUrl = cleanLink,
                                        linkStatus = if (urlVal.isHomepageOnly) LinkVerificationStatus.HOMEPAGE_WARNING else LinkVerificationStatus.PENDING_CHECK,
                                        linkWarningNote = if (urlVal.isHomepageOnly) {
                                            "Homepage-only URL detected; verify direct notice/PDF link."
                                        } else {
                                            "Auto-ingested; verify before marking Verified Direct."
                                        },
                                        source = source.name,
                                        recordType = recordType,
                                        region = region,
                                        updatedAt = pubDate
                                    )
                                )
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return results
    }

    fun showLocalAlertNotification(context: Context, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "CafeSathi Exam Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Instant exam form & recruitment notifications"
            }
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() % 10000).toInt(), notification)
        }
    }
}
