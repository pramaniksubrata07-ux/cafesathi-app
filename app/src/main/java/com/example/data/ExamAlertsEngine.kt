package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DirectUrlValidationResult(
    val isValidSyntax: Boolean,
    val isHttps: Boolean,
    val isHomepageOnly: Boolean,
    val recommendedStatus: LinkVerificationStatus,
    val issues: List<String>
) {
    val canMarkVerifiedDirect: Boolean
        get() = isValidSyntax && isHttps && !isHomepageOnly
}

object DirectUrlValidator {
    private val GENERIC_PATHS = setOf(
        "", "/", "/index.html", "/index.htm", "/index.php",
        "/home", "/home.html", "/home.aspx", "/default.aspx",
        "/en", "/en/", "/welcome", "/welcome.aspx"
    )
    private val NOTICE_PATH_HINT = Regex(
        "(notice|notification|pdf|recruit|circular|advt|advertisement|career|vacanc|exam|apply|upload|download|corrigendum|result|admit|answer|scholarship|form|registration|job|view|detail|bulletin|news|announcement|opening)",
        RegexOption.IGNORE_CASE
    )
    private val QUERY_NOTICE_HINT = Regex("(id=|no=|adv|notice|pdf|file=|post=|exam=)", RegexOption.IGNORE_CASE)

    fun validate(rawUrl: String): DirectUrlValidationResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            return DirectUrlValidationResult(
                isValidSyntax = false,
                isHttps = false,
                isHomepageOnly = false,
                recommendedStatus = LinkVerificationStatus.INVALID_URL,
                issues = listOf("URL is empty")
            )
        }
        val uri = runCatching { URI(trimmed) }.getOrNull()
        val host = uri?.host?.trim().orEmpty()
        val scheme = uri?.scheme?.lowercase(Locale.ROOT).orEmpty()

        if (uri == null || host.isBlank() || !host.contains('.')) {
            return DirectUrlValidationResult(
                isValidSyntax = false,
                isHttps = scheme == "https",
                isHomepageOnly = false,
                recommendedStatus = LinkVerificationStatus.INVALID_URL,
                issues = listOf("Malformed URL — include full https:// domain")
            )
        }

        val issues = mutableListOf<String>()
        val isHttps = scheme == "https"
        if (!isHttps) {
            issues.add("Must use HTTPS protocol (found: ${scheme.ifBlank { "none" }})")
            return DirectUrlValidationResult(
                isValidSyntax = true,
                isHttps = false,
                isHomepageOnly = false,
                recommendedStatus = LinkVerificationStatus.INVALID_URL,
                issues = issues
            )
        }

        val path = (uri.path ?: "").lowercase(Locale.ROOT).trimEnd().ifEmpty { "/" }
        val query = uri.query.orEmpty()
        val isGenericPath = path in GENERIC_PATHS || path.trimEnd('/') == ""
        val hasNoticeSegment = NOTICE_PATH_HINT.containsMatchIn(path) ||
            path.endsWith(".pdf") ||
            (query.isNotBlank() && QUERY_NOTICE_HINT.containsMatchIn(query))

        val isHomepageOnly = isGenericPath || !hasNoticeSegment
        if (isGenericPath) {
            issues.add("Homepage-only URL detected — link directly to the notice/PDF page")
        } else if (!hasNoticeSegment) {
            issues.add("Missing notice/PDF/recruitment/circular segment in path")
        }

        val status = if (isHomepageOnly) {
            LinkVerificationStatus.HOMEPAGE_WARNING
        } else {
            LinkVerificationStatus.VERIFIED_DIRECT
        }

        return DirectUrlValidationResult(
            isValidSyntax = true,
            isHttps = true,
            isHomepageOnly = isHomepageOnly,
            recommendedStatus = status,
            issues = issues
        )
    }
}

data class CountdownEvaluation(
    val daysRemaining: Int?,
    val urgency: DeadlineUrgency,
    val badgeText: String,
    val posterBadgeText: String,
    val mandatoryLastDateText: String
)

object CountdownEngine {
    private val parsePatterns = listOf(
        "yyyy-MM-dd",
        "dd-MM-yyyy",
        "dd/MM/yyyy",
        "dd MMM yyyy",
        "d MMM yyyy",
        "dd MMMM yyyy",
        "MMM dd, yyyy"
    )

    private fun startOfTodayCal(): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    fun parseDate(raw: String): Date? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        for (pattern in parsePatterns) {
            val fmt = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
            val parsed = runCatching { fmt.parse(clean) }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun formatDisplay(date: Date): String =
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(date)

    fun isoOffsetDays(daysFromToday: Int): String {
        val cal = startOfTodayCal()
        cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
        return SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(cal.time)
    }

    fun millisUntilNextMidnight(): Long {
        val now = Calendar.getInstance()
        val next = startOfTodayCal().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            add(Calendar.SECOND, 2)
        }
        return (next.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }

    fun evaluate(applyLastDate: String): CountdownEvaluation {
        val parsed = parseDate(applyLastDate)
            ?: return CountdownEvaluation(
                daysRemaining = null,
                urgency = DeadlineUrgency.UNKNOWN,
                badgeText = "Check Portal",
                posterBadgeText = "CHECK OFFICIAL NOTICE",
                mandatoryLastDateText = applyLastDate.ifBlank { "Check Official Notice" }
            )

        val targetCal = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMs = startOfTodayCal().timeInMillis
        val diffDays = ((targetCal.timeInMillis - todayMs) / (1000L * 60L * 60L * 24L)).toInt()
        val display = formatDisplay(parsed)

        return when {
            diffDays < 0 -> CountdownEvaluation(
                daysRemaining = diffDays,
                urgency = DeadlineUrgency.EXPIRED,
                badgeText = "Expired",
                posterBadgeText = "EXPIRED / CLOSED",
                mandatoryLastDateText = "Closed on $display"
            )
            diffDays == 0 -> CountdownEvaluation(
                daysRemaining = 0,
                urgency = DeadlineUrgency.CLOSING_TODAY,
                badgeText = "Closing Today",
                posterBadgeText = "CLOSING TODAY!",
                mandatoryLastDateText = "LAST DATE: TODAY ($display)"
            )
            diffDays <= 5 -> CountdownEvaluation(
                daysRemaining = diffDays,
                urgency = DeadlineUrgency.CLOSING_SOON,
                badgeText = "Closing in $diffDays ${if (diffDays == 1) "Day" else "Days"}",
                posterBadgeText = "CLOSING IN ${diffDays}D!",
                mandatoryLastDateText = "LAST DATE: $display (${diffDays}d left)"
            )
            else -> CountdownEvaluation(
                daysRemaining = diffDays,
                urgency = DeadlineUrgency.ACTIVE,
                badgeText = "$diffDays Days Left",
                posterBadgeText = "APPLY NOW • ${diffDays}D LEFT",
                mandatoryLastDateText = "LAST DATE: $display"
            )
        }
    }

    /** Re-evaluates live countdown + URL verification on an ExamAlert without trusting stale JSON numbers. */
    fun enrichAlert(alert: ExamAlert): ExamAlert {
        val cd = evaluate(alert.lastDate)
        val urlToCheck = alert.directNotificationUrl.ifBlank { alert.officialUrl }
        val urlVal = DirectUrlValidator.validate(urlToCheck)

        // Never keep a VERIFIED_DIRECT badge if validation fails!
        val effectiveStatus = when {
            !urlVal.canMarkVerifiedDirect && alert.linkStatus == LinkVerificationStatus.VERIFIED_DIRECT ->
                urlVal.recommendedStatus
            alert.linkStatus == LinkVerificationStatus.VERIFIED_DIRECT && urlVal.canMarkVerifiedDirect ->
                LinkVerificationStatus.VERIFIED_DIRECT
            alert.linkStatus == LinkVerificationStatus.PENDING_CHECK ->
                urlVal.recommendedStatus.takeIf { it != LinkVerificationStatus.VERIFIED_DIRECT }
                    ?: LinkVerificationStatus.PENDING_CHECK
            else -> alert.linkStatus
        }

        val detectedRecordType = alert.recordType.ifBlank {
            FeedWorkerEngine.detectRecordType(alert.title, alert.vacancyFeeSummary, "exam")
        }
        val detectedRegion = alert.region.ifBlank {
            FeedWorkerEngine.detectRegion(alert.title, alert.authority, if (alert.category.contains("West Bengal", true)) "West Bengal" else "Central Govt")
        }

        val dynamicTags = buildList {
            alert.tags.filterNot { it == "Closing Soon" || it == "Expired" }.forEach { add(it) }
            if (!contains(alert.category)) add(alert.category)
            if (detectedRegion.isNotBlank() && none { it.equals(detectedRegion, ignoreCase = true) }) add(detectedRegion)
            if (detectedRecordType.equals("scheme", true) && none { it.equals("Schemes", ignoreCase = true) }) add("Schemes")
            when (cd.urgency) {
                DeadlineUrgency.CLOSING_TODAY, DeadlineUrgency.CLOSING_SOON -> add("Closing Soon")
                DeadlineUrgency.EXPIRED -> add("Expired")
                else -> Unit
            }
        }

        val docs = if (alert.documents.isNotEmpty()) {
            alert.documents
        } else {
            defaultDocumentsFor(alert)
        }

        val mergedIssues = buildList {
            if (alert.linkWarningNote.isNotBlank()) add(alert.linkWarningNote)
            urlVal.issues.forEach { if (it !in this) add(it) }
        }

        return alert.copy(
            daysRemaining = cd.daysRemaining,
            tags = dynamicTags,
            directNotificationUrl = urlToCheck,
            officialUrl = urlToCheck,
            linkStatus = effectiveStatus,
            isHomepageOnly = urlVal.isHomepageOnly,
            linkIssues = mergedIssues,
            documents = docs,
            deadlineUrgency = cd.urgency,
            deadlineBadgeText = cd.badgeText,
            posterBadgeText = cd.posterBadgeText,
            mandatoryLastDateText = cd.mandatoryLastDateText,
            recordType = detectedRecordType,
            region = detectedRegion
        )
    }

    private fun defaultDocumentsFor(alert: ExamAlert): List<ExamDocumentSpec> {
        val slugPrefix = alert.id.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(16)
            .ifBlank { "exam" }
        return listOf(
            ExamDocumentSpec(
                name = "Passport Photo",
                rule = alert.photoRule,
                suggestedFileName = "{applicant_slug}_${slugPrefix}_photo_20_50kb.jpg",
                preset = alert.recommendedPreset
            ),
            ExamDocumentSpec(
                name = "Scanned Signature",
                rule = alert.sigRule,
                suggestedFileName = "{applicant_slug}_${slugPrefix}_sig_10_20kb.jpg",
                preset = ResizePreset.SSC_SIGNATURE
            )
        ) + alert.requiredDocs.mapIndexed { idx, doc ->
            val docKey = doc.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(18).ifBlank { "doc${idx + 1}" }
            ExamDocumentSpec(
                name = doc,
                rule = "Clear PDF / JPG scan",
                suggestedFileName = "{applicant_slug}_${slugPrefix}_${docKey}.pdf",
                preset = ResizePreset.CUSTOM
            )
        }
    }
}

object SlugResolver {
    fun toSlug(applicantName: String): String {
        val slug = applicantName.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return slug.ifBlank { "applicant" }
    }

    fun resolveFileName(template: String, applicantName: String): String {
        val slug = toSlug(applicantName)
        return template.replace("{applicant_slug}", slug)
            .replace(Regex("_+"), "_")
    }
}

/**
 * Native Kotlin port of the CafeSathi Feed Worker utilities:
 * URL canonicalization (strips tracking params), recordType/region detection,
 * and Verified-Direct-preserving deduplication & upsert.
 */
object FeedWorkerEngine {
    private val TRACKING_PARAMS = setOf(
        "utm_source",
        "utm_medium",
        "utm_campaign",
        "utm_term",
        "utm_content",
        "fbclid",
        "gclid"
    )
    private val SCHEME_REGEX = Regex("(scheme|yojana|prakalpa|scholarship|pension|subsidy|grant)", RegexOption.IGNORE_CASE)
    private val EXAM_REGEX = Regex("(exam|recruitment|vacancy|admit|result|syllabus|answer key)", RegexOption.IGNORE_CASE)
    private val WB_REGEX = Regex("(west bengal|wbpsc|wbprb|wbp|kanyashree|lakshmir bhandar|svmcm|banglar)", RegexOption.IGNORE_CASE)
    private val CENTRAL_REGEX = Regex("(ssc|upsc|railway|rrb|ibps|central|india|pm-|pib)", RegexOption.IGNORE_CASE)

    fun canonicalizeUrl(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return ""
            val portPart = if (uri.port > 0 && uri.port != 80 && uri.port != 443) ":${uri.port}" else ""
            val rawPath = (uri.rawPath ?: "").trimEnd('/').ifEmpty { "/" }
            val filteredQuery = uri.rawQuery
                ?.split('&')
                ?.mapNotNull { pair ->
                    if (pair.isBlank()) null
                    else {
                        val key = pair.substringBefore('=').lowercase(Locale.ROOT)
                        if (key in TRACKING_PARAMS) null else pair
                    }
                }
                ?.takeIf { it.isNotEmpty() }
                ?.joinToString("&")
            val queryPart = if (filteredQuery != null) "?$filteredQuery" else ""
            "https://$host$portPart$rawPath$queryPart".lowercase(Locale.ROOT)
        }.getOrDefault("")
    }

    fun extractDomain(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return runCatching { URI(trimmed).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
    }

    fun slugKey(text: String?): String {
        return text.orEmpty()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
    }

    fun dedupeKey(alert: ExamAlert): String = "${slugKey(alert.authority)}::${slugKey(alert.title)}"

    fun detectRecordType(title: String, summary: String, fallback: String = "exam"): String {
        val hay = "$title $summary"
        return when {
            SCHEME_REGEX.containsMatchIn(hay) -> "scheme"
            EXAM_REGEX.containsMatchIn(hay) -> "exam"
            else -> fallback.ifBlank { "exam" }
        }
    }

    fun detectRegion(title: String, authority: String, fallback: String = "Central Govt"): String {
        val hay = "$title $authority"
        return when {
            WB_REGEX.containsMatchIn(hay) -> "West Bengal"
            CENTRAL_REGEX.containsMatchIn(hay) -> "Central Govt"
            else -> fallback.ifBlank { "Central Govt" }
        }
    }

    data class UpsertResult(
        val items: List<ExamAlert>,
        val addedCount: Int,
        val updatedCount: Int,
        val preservedVerifiedCount: Int
    )

    /**
     * Merges [incoming] into [existing] deduplicating by canonicalized URL OR `authority::title`.
     * Preserves manual `Verified Direct` link verification and non-empty `documents` from existing records.
     */
    fun dedupeAndUpsert(existing: List<ExamAlert>, incoming: List<ExamAlert>): UpsertResult {
        val seenUrl = mutableMapOf<String, Int>()
        val seenKey = mutableMapOf<String, Int>()
        val seenId = mutableMapOf<String, Int>()
        val merged = mutableListOf<ExamAlert>()
        var added = 0
        var updated = 0
        var preservedVerified = 0

        fun indexItem(item: ExamAlert, idx: Int) {
            seenId[item.id] = idx
            val uKey = canonicalizeUrl(item.directNotificationUrl.ifBlank { item.officialUrl })
            if (uKey.isNotEmpty()) seenUrl[uKey] = idx
            val tKey = dedupeKey(item)
            if (tKey != "::") seenKey[tKey] = idx
        }

        existing.forEach { prevRaw ->
            val prev = CountdownEngine.enrichAlert(prevRaw)
            val uKey = canonicalizeUrl(prev.directNotificationUrl.ifBlank { prev.officialUrl })
            val tKey = dedupeKey(prev)
            val dupIdx = seenId[prev.id]
                ?: (if (uKey.isNotEmpty()) seenUrl[uKey] else null)
                ?: (if (tKey != "::") seenKey[tKey] else null)
            if (dupIdx == null) {
                val idx = merged.size
                merged.add(prev)
                indexItem(prev, idx)
            }
        }

        incoming.forEach { incRaw ->
            val inc = CountdownEngine.enrichAlert(incRaw)
            val uKey = canonicalizeUrl(inc.directNotificationUrl.ifBlank { inc.officialUrl })
            val tKey = dedupeKey(inc)
            val existingIdx = seenId[inc.id]
                ?: (if (uKey.isNotEmpty()) seenUrl[uKey] else null)
                ?: (if (tKey != "::") seenKey[tKey] else null)

            if (existingIdx != null) {
                val prev = merged[existingIdx]
                val keepVerified = prev.linkStatus == LinkVerificationStatus.VERIFIED_DIRECT
                if (keepVerified) preservedVerified++
                val combined = inc.copy(
                    id = prev.id,
                    titleBn = inc.titleBn.ifBlank { prev.titleBn },
                    pinned = prev.pinned || inc.pinned,
                    directNotificationUrl = if (keepVerified) prev.directNotificationUrl else inc.directNotificationUrl.ifBlank { prev.directNotificationUrl },
                    officialUrl = if (keepVerified) prev.officialUrl else inc.officialUrl.ifBlank { prev.officialUrl },
                    linkStatus = if (keepVerified) prev.linkStatus else inc.linkStatus,
                    linkWarningNote = if (keepVerified) prev.linkWarningNote else inc.linkWarningNote.ifBlank { prev.linkWarningNote },
                    documents = if (prev.documents.isNotEmpty()) prev.documents else inc.documents,
                    posterHeadline = inc.posterHeadline.ifBlank { prev.posterHeadline },
                    whatsappCaption = inc.whatsappCaption.ifBlank { prev.whatsappCaption },
                    lastDate = if (inc.lastDate.equals("Check Official Notice", true) || inc.lastDate.equals("Check Portal", true)) prev.lastDate else inc.lastDate,
                    updatedAt = inc.updatedAt.ifBlank { prev.updatedAt }
                )
                merged[existingIdx] = CountdownEngine.enrichAlert(combined)
                indexItem(merged[existingIdx], existingIdx)
                updated++
            } else {
                val idx = merged.size
                merged.add(inc)
                indexItem(inc, idx)
                added++
            }
        }

        return UpsertResult(
            items = merged,
            addedCount = added,
            updatedCount = updated,
            preservedVerifiedCount = preservedVerified
        )
    }
}

data class JsonImportDryRun(
    val totalItems: Int,
    val validItems: Int,
    val warningCount: Int,
    val duplicateIds: List<String>,
    val errors: List<String>,
    val parsedAlerts: List<ExamAlert>,
    val generatedAt: String
)

object ExamJsonImporter {
    fun sampleJsonPayload(): String = USER_EXACT_DEMO_JSON

    const val USER_EXACT_DEMO_JSON = """{
  "generatedAt": "2026-12-19",
  "currency": "INR",
  "exams": [
    {
      "id": "wb-police-si-2026-demo",
      "title": "West Bengal Police Sub-Inspector (SI) Recruitment Notice",
      "authority": "West Bengal Police Recruitment Board (WBPRB)",
      "region": "West Bengal",
      "category": "State Govt",
      "status": "Active",
      "applyStartDate": "2026-12-05",
      "applyLastDate": "2026-12-28",
      "daysRemaining": 9,
      "vacancySummary": "Check exact vacancy table in notice",
      "feeSummary": "UR/OBC: As per notice | SC/ST (WB): Exempted/Reduced",
      "directNotificationUrl": "https://prb.wb.gov.in/recruitments/si-notice-demo",
      "sourceDomain": "prb.wb.gov.in",
      "linkVerification": {
        "status": "Pending Check",
        "isHomepageOnly": false,
        "warningNote": "Replace demo URL with exact live PDF/notice URL before publishing."
      },
      "posterConfig": {
        "headline": "WB POLICE SI FORM FILL-UP OPEN",
        "mandatoryLastDateText": "LAST DATE: 28 DEC 2026",
        "badgeText": "9 DAYS LEFT",
        "whatsappCaption": "WB Police SI ফর্ম ফিলাপ চলছে। শেষ তারিখ: 28 Dec 2026। সরাসরি নোটিস লিংক: https://prb.wb.gov.in/recruitments/si-notice-demo"
      },
      "documentsRequired": [
        {
          "docId": "photo",
          "docName": "Passport Size Photograph",
          "mandatory": "Required",
          "toolType": "image-resizer",
          "resizeRule": "JPG, 3.5x4.5 cm (approx 350x450 px), 20KB-50KB",
          "suggestedFileName": "{applicant_slug}_wbpsi_photo_20_50kb.jpg"
        },
        {
          "docId": "signature",
          "docName": "Signature on White Paper",
          "mandatory": "Required",
          "toolType": "image-resizer",
          "resizeRule": "JPG, black/blue ink, 10KB-20KB",
          "suggestedFileName": "{applicant_slug}_wbpsi_sign_10_20kb.jpg"
        },
        {
          "docId": "graduation",
          "docName": "Graduation Marksheet / Certificate",
          "mandatory": "Required",
          "toolType": "pdf-compressor",
          "resizeRule": "PDF, clear scan, under 300KB",
          "suggestedFileName": "{applicant_slug}_wbpsi_grad_300kb.pdf"
        },
        {
          "docId": "caste",
          "docName": "Caste / EWS Certificate",
          "mandatory": "If Applicable",
          "toolType": "pdf-compressor",
          "resizeRule": "PDF, under 200KB",
          "suggestedFileName": "{applicant_slug}_wbpsi_caste_200kb.pdf"
        }
      ]
    },
    {
      "id": "ssc-chsl-demo",
      "title": "SSC Combined Higher Secondary Level (CHSL) Notice",
      "authority": "Staff Selection Commission (SSC)",
      "region": "Central Govt",
      "category": "Central Govt",
      "status": "Closing Soon",
      "applyStartDate": "2026-11-25",
      "applyLastDate": "2026-12-23",
      "daysRemaining": 4,
      "vacancySummary": "As per SSC official notification",
      "feeSummary": "Gen/OBC: Rs 100 | Women/SC/ST/ESM: Exempted",
      "directNotificationUrl": "https://ssc.gov.in/notifications/chsl-demo",
      "sourceDomain": "ssc.gov.in",
      "linkVerification": {
        "status": "Pending Check",
        "isHomepageOnly": false,
        "warningNote": "Verify exact notice PDF link from official SSC portal."
      },
      "posterConfig": {
        "headline": "SSC CHSL APPLY NOW",
        "mandatoryLastDateText": "LAST DATE: 23 DEC 2026",
        "badgeText": "CLOSING IN 4 DAYS",
        "whatsappCaption": "SSC CHSL আবেদন চলছে। শেষ তারিখ: 23 Dec 2026। নোটিস লিংক: https://ssc.gov.in/notifications/chsl-demo"
      },
      "documentsRequired": [
        {
          "docId": "photo",
          "docName": "Live / Passport Photograph",
          "mandatory": "Required",
          "toolType": "image-resizer",
          "resizeRule": "JPG, 20KB-50KB",
          "suggestedFileName": "{applicant_slug}_ssc_photo_20_50kb.jpg"
        },
        {
          "docId": "signature",
          "docName": "Signature",
          "mandatory": "Required",
          "toolType": "image-resizer",
          "resizeRule": "JPG, 10KB-20KB",
          "suggestedFileName": "{applicant_slug}_ssc_sign_10_20kb.jpg"
        },
        {
          "docId": "twelfth",
          "docName": "12th Pass Marksheet / Certificate",
          "mandatory": "Required",
          "toolType": "pdf-compressor",
          "resizeRule": "PDF, under 500KB",
          "suggestedFileName": "{applicant_slug}_ssc_12th_500kb.pdf"
        }
      ]
    },
    {
      "id": "svmcm-scholarship-demo",
      "title": "Swami Vivekananda Merit-cum-Means Scholarship (SVMCM)",
      "authority": "Govt. of West Bengal",
      "region": "West Bengal",
      "category": "Scholarship",
      "status": "Active",
      "applyStartDate": "2026-10-01",
      "applyLastDate": "2026-12-31",
      "daysRemaining": 12,
      "vacancySummary": "Merit & income based scholarship",
      "feeSummary": "No application fee",
      "directNotificationUrl": "https://svmcm.wb.gov.in/notice-demo",
      "sourceDomain": "svmcm.wb.gov.in",
      "linkVerification": {
        "status": "Pending Check",
        "isHomepageOnly": false,
        "warningNote": "Confirm current academic year circular URL."
      },
      "posterConfig": {
        "headline": "SVMCM SCHOLARSHIP OPEN",
        "mandatoryLastDateText": "LAST DATE: 31 DEC 2026",
        "badgeText": "12 DAYS LEFT",
        "whatsappCaption": "SVMCM স্কলারশিপ আবেদন চলছে। শেষ তারিখ: 31 Dec 2026। নোটিস লিংক: https://svmcm.wb.gov.in/notice-demo"
      },
      "documentsRequired": [
        {
          "docId": "photo",
          "docName": "Passport Photograph",
          "mandatory": "Required",
          "toolType": "image-resizer",
          "resizeRule": "JPG/PNG, 20KB-50KB",
          "suggestedFileName": "{applicant_slug}_svmcm_photo_20_50kb.jpg"
        },
        {
          "docId": "income",
          "docName": "Income Certificate",
          "mandatory": "Required",
          "toolType": "pdf-compressor",
          "resizeRule": "PDF, under 400KB",
          "suggestedFileName": "{applicant_slug}_svmcm_income_400kb.pdf"
        },
        {
          "docId": "bank",
          "docName": "Bank Passbook Front Page",
          "mandatory": "Required",
          "toolType": "pdf-compressor",
          "resizeRule": "PDF, under 400KB",
          "suggestedFileName": "{applicant_slug}_svmcm_bank_400kb.pdf"
        }
      ]
    }
  ]
}"""

    fun dryRunParse(rawJson: String, existingIds: Set<String>): JsonImportDryRun {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return JsonImportDryRun(0, 0, 0, emptyList(), listOf("Paste JSON or upload a .json file first."), emptyList(), "")
        }

        val errors = mutableListOf<String>()
        var generatedAt = ""
        val examsArray: JSONArray = try {
            if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val root = JSONObject(trimmed)
                generatedAt = root.optString("generatedAt", "")
                root.optJSONArray("exams")
                    ?: root.optJSONArray("items")
                    ?: return JsonImportDryRun(0, 0, 0, emptyList(), listOf("Missing \"exams\" or \"items\" array in JSON root."), emptyList(), generatedAt)
            }
        } catch (e: Exception) {
            return JsonImportDryRun(0, 0, 0, emptyList(), listOf("Invalid JSON syntax: ${e.localizedMessage ?: "Parse error"}"), emptyList(), "")
        }

        val seenInBatch = mutableSetOf<String>()
        val seenUrlsInBatch = mutableSetOf<String>()
        val duplicateIds = mutableListOf<String>()
        val parsed = mutableListOf<ExamAlert>()
        var warningCount = 0

        for (i in 0 until examsArray.length()) {
            val obj = examsArray.optJSONObject(i)
            if (obj == null) {
                errors.add("Item #${i + 1} is not a valid JSON object")
                continue
            }
            val id = obj.optString("id").trim().ifBlank { "import_${System.currentTimeMillis()}_$i" }
            val title = obj.optString("title").trim()
            if (title.isEmpty()) {
                errors.add("Item #${i + 1} ($id): missing \"title\"")
                continue
            }

            if (!seenInBatch.add(id) || id in existingIds) {
                if (id !in duplicateIds) duplicateIds.add(id)
            }

            val rawUrl = obj.optString("directNotificationUrl")
                .ifBlank { obj.optString("link") }
                .ifBlank { obj.optString("url") }
                .ifBlank { obj.optString("officialUrl") }
                .trim()
            val canonicalUrl = FeedWorkerEngine.canonicalizeUrl(rawUrl)
            if (canonicalUrl.isNotEmpty() && !seenUrlsInBatch.add(canonicalUrl)) {
                if (id !in duplicateIds) duplicateIds.add("$id (dup URL)")
            }
            val urlValidation = DirectUrlValidator.validate(rawUrl)

            val linkObj = obj.optJSONObject("linkVerification")
            val rawLinkStatus = linkObj?.optString("status").orEmpty()
                .ifBlank { obj.optString("linkStatus") }
            val warningNote = linkObj?.optString("warningNote").orEmpty()
            val requestedStatus = when (rawLinkStatus.lowercase(Locale.ROOT)) {
                "verified direct", "verified_direct" -> LinkVerificationStatus.VERIFIED_DIRECT
                "homepage warning", "homepage_warning" -> LinkVerificationStatus.HOMEPAGE_WARNING
                "invalid url", "invalid_url" -> LinkVerificationStatus.INVALID_URL
                else -> LinkVerificationStatus.PENDING_CHECK
            }

            val posterObj = obj.optJSONObject("posterConfig")
            val posterHeadline = posterObj?.optString("headline").orEmpty()
            val whatsappCaption = posterObj?.optString("whatsappCaption").orEmpty()

            val startDate = obj.optString("applyStartDate").ifBlank { obj.optString("startDate", "Active") }
            val lastDate = obj.optString("applyLastDate")
                .ifBlank { obj.optString("deadline") }
                .ifBlank { obj.optString("lastDate", "Check Portal") }

            val docsArr = obj.optJSONArray("documentsRequired") ?: obj.optJSONArray("documents")
            val docSpecs = mutableListOf<ExamDocumentSpec>()
            var parsedPhotoRule = ""
            var parsedSigRule = ""
            if (docsArr != null) {
                for (d in 0 until docsArr.length()) {
                    val dObj = docsArr.optJSONObject(d) ?: continue
                    val dName = dObj.optString("docName").ifBlank { dObj.optString("name") }.trim()
                    if (dName.isEmpty()) continue
                    val dRule = dObj.optString("resizeRule").ifBlank { dObj.optString("rule", "Clear JPG / PDF") }.trim()
                    val toolType = dObj.optString("toolType", if (dRule.contains("pdf", true)) "pdf-compressor" else "image-resizer")
                    val mandatory = dObj.optString("mandatory", "Required")
                    val docId = dObj.optString("docId").lowercase(Locale.ROOT)
                    val presetId = dObj.optString("preset")
                    val preset = when {
                        presetId.isNotBlank() -> ResizePreset.entries.firstOrNull { it.id == presetId } ?: ResizePreset.SSC_PHOTO
                        docId.contains("sign") || dName.contains("sign", true) -> ResizePreset.SSC_SIGNATURE
                        toolType.equals("pdf-compressor", true) -> ResizePreset.CUSTOM
                        dRule.contains("30kb", true) || dRule.contains("100kb", true) -> ResizePreset.WBPSC_PHOTO
                        else -> ResizePreset.SSC_PHOTO
                    }
                    if (parsedPhotoRule.isEmpty() && (docId.contains("photo") || dName.contains("photo", true))) {
                        parsedPhotoRule = dRule
                    }
                    if (parsedSigRule.isEmpty() && (docId.contains("sign") || dName.contains("sign", true))) {
                        parsedSigRule = dRule
                    }
                    docSpecs.add(
                        ExamDocumentSpec(
                            name = dName,
                            rule = dRule,
                            suggestedFileName = dObj.optString(
                                "suggestedFileName",
                                "{applicant_slug}_${dName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")}.${if (toolType == "pdf-compressor") "pdf" else "jpg"}"
                            ),
                            preset = preset,
                            mandatory = mandatory,
                            toolType = toolType
                        )
                    )
                }
            }

            val reqDocsArr = obj.optJSONArray("requiredDocs")
            val reqDocs = mutableListOf<String>()
            if (reqDocsArr != null) {
                for (r in 0 until reqDocsArr.length()) {
                    val s = reqDocsArr.optString(r).trim()
                    if (s.isNotEmpty()) reqDocs.add(s)
                }
            }
            if (reqDocs.isEmpty() && docSpecs.isNotEmpty()) {
                reqDocs.addAll(docSpecs.map { it.name })
            }

            val authority = obj.optString("authority", "Official Portal").ifBlank { "Official Portal" }
            val combinedSummary = obj.optString("vacancyFeeSummary").ifBlank {
                listOfNotNull(
                    obj.optString("vacancySummary").takeIf { it.isNotBlank() },
                    obj.optString("feeSummary").takeIf { it.isNotBlank() },
                    obj.optString("summary").takeIf { it.isNotBlank() }
                ).joinToString(" • ").ifBlank { "Check official notification" }
            }
            val rawRegion = obj.optString("region").trim()
            val detectedRegion = rawRegion.ifBlank { FeedWorkerEngine.detectRegion(title, authority, "Central Govt") }
            val rawCategory = obj.optString("category").trim()
            val detectedRecordType = obj.optString("recordType").trim().ifBlank {
                FeedWorkerEngine.detectRecordType(title, "$combinedSummary $rawCategory", "exam")
            }
            val category = rawCategory.ifBlank {
                if (detectedRecordType.equals("scheme", true)) "Welfare Scheme" else "Central Govt"
            }

            val tagsArr = obj.optJSONArray("tags")
            val tags = mutableListOf<String>()
            if (tagsArr != null) {
                for (t in 0 until tagsArr.length()) {
                    val s = tagsArr.optString(t).trim()
                    if (s.isNotEmpty()) tags.add(s)
                }
            }
            if (detectedRegion.isNotBlank() && tags.none { it.equals(detectedRegion, ignoreCase = true) }) {
                tags.add(detectedRegion)
            }
            if (tags.none { it.equals(category, ignoreCase = true) }) {
                tags.add(category)
            }
            if (detectedRecordType.equals("scheme", true) && tags.none { it.equals("Schemes", ignoreCase = true) }) {
                tags.add("Schemes")
            }

            val presetHint = ResizePreset.entries.firstOrNull { it.id == obj.optString("recommendedPreset") }
                ?: if (detectedRegion.contains("West Bengal", true) || category.contains("West Bengal", true)) ResizePreset.WBPSC_PHOTO
                else ResizePreset.SSC_PHOTO

            val enriched = CountdownEngine.enrichAlert(
                ExamAlert(
                    id = id,
                    title = title,
                    titleBn = obj.optString("titleBn"),
                    authority = authority,
                    category = category,
                    tags = tags,
                    startDate = startDate,
                    lastDate = lastDate,
                    daysRemaining = null, // Never trust hardcoded JSON countdown
                    vacancyFeeSummary = combinedSummary,
                    photoRule = obj.optString("photoRule").ifBlank { parsedPhotoRule.ifBlank { "20KB–50KB JPG" } },
                    sigRule = obj.optString("sigRule").ifBlank { parsedSigRule.ifBlank { "10KB–20KB JPG" } },
                    requiredDocs = reqDocs.ifEmpty { listOf("Check official notice PDF") },
                    officialUrl = rawUrl,
                    recommendedPreset = presetHint,
                    pinned = obj.optBoolean("pinned", false),
                    source = obj.optString("source").ifBlank { "JSON Import" },
                    directNotificationUrl = rawUrl,
                    linkStatus = requestedStatus,
                    documents = docSpecs,
                    linkWarningNote = warningNote,
                    posterHeadline = posterHeadline,
                    whatsappCaption = whatsappCaption,
                    recordType = detectedRecordType,
                    region = detectedRegion,
                    updatedAt = obj.optString("updatedAt").ifBlank { obj.optString("pubDate") }
                )
            )
            if (!urlValidation.canMarkVerifiedDirect || warningNote.isNotBlank() || enriched.isExpired) {
                warningCount++
            }
            parsed.add(enriched)
        }

        return JsonImportDryRun(
            totalItems = examsArray.length(),
            validItems = parsed.size,
            warningCount = warningCount,
            duplicateIds = duplicateIds,
            errors = errors,
            parsedAlerts = parsed,
            generatedAt = generatedAt
        )
    }

    fun exportToJson(alerts: List<ExamAlert>): String {
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ENGLISH).format(Date())
        val arr = JSONArray()
        alerts.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("recordType", a.recordType)
                put("title", a.title)
                put("titleBn", a.titleBn)
                put("authority", a.authority)
                put("region", a.region)
                put("category", a.category)
                put("tags", JSONArray(a.tags))
                put("applyStartDate", a.startDate)
                put("applyLastDate", a.lastDate)
                put("vacancyFeeSummary", a.vacancyFeeSummary)
                put("photoRule", a.photoRule)
                put("sigRule", a.sigRule)
                put("requiredDocs", JSONArray(a.requiredDocs))
                put("directNotificationUrl", a.directNotificationUrl)
                put("sourceDomain", FeedWorkerEngine.extractDomain(a.directNotificationUrl.ifBlank { a.officialUrl }))
                put("officialUrl", a.officialUrl)
                put("recommendedPreset", a.recommendedPreset.id)
                put("pinned", a.pinned)
                put("source", a.source)
                if (a.updatedAt.isNotBlank()) put("updatedAt", a.updatedAt)
                put("linkVerification", JSONObject().apply {
                    put("status", a.linkStatus.label)
                    put("isHomepageOnly", a.isHomepageOnly)
                    if (a.linkWarningNote.isNotBlank()) put("warningNote", a.linkWarningNote)
                })
                put("posterConfig", JSONObject().apply {
                    put("headline", a.posterHeadline.ifBlank { a.title })
                    put("mandatoryLastDateText", a.mandatoryLastDateText)
                    put("badgeText", a.posterBadgeText)
                    put("whatsappCaption", a.whatsappCaption)
                })
                put("documentsRequired", JSONArray().apply {
                    a.documents.forEach { d ->
                        put(JSONObject().apply {
                            put("docName", d.name)
                            put("resizeRule", d.rule)
                            put("suggestedFileName", d.suggestedFileName)
                            put("preset", d.preset.id)
                            put("mandatory", d.mandatory)
                            put("toolType", d.toolType)
                        })
                    }
                })
            })
        }
        return JSONObject().apply {
            put("generatedAt", nowIso)
            put("totalItems", alerts.size)
            put("exams", arr)
            put("items", arr)
        }.toString()
    }
}

/**
 * Local storage persistence for Exam Alerts (Android equivalent of localStorage `cafesathi_exams_v1`).
 */
class LocalExamStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(STORAGE_KEY, Context.MODE_PRIVATE)

    fun loadAlerts(): List<ExamAlert> {
        val raw = prefs.getString(KEY_JSON, null)
        val base = if (raw.isNullOrBlank()) {
            CatalogData.fallbackAlerts
        } else {
            val dryRun = ExamJsonImporter.dryRunParse(raw, emptySet())
            if (dryRun.parsedAlerts.isNotEmpty()) dryRun.parsedAlerts else CatalogData.fallbackAlerts
        }
        val result = if (!prefs.getBoolean(KEY_SEED_V2, false)) {
            val exactDemo = ExamJsonImporter.dryRunParse(ExamJsonImporter.USER_EXACT_DEMO_JSON, emptySet()).parsedAlerts
            val byId = linkedMapOf<String, ExamAlert>()
            exactDemo.forEach { byId[it.id] = CountdownEngine.enrichAlert(it) }
            base.forEach { existing ->
                if (!byId.containsKey(existing.id)) {
                    byId[existing.id] = CountdownEngine.enrichAlert(existing)
                }
            }
            val merged = byId.values.toList()
            saveAlerts(merged)
            prefs.edit().putBoolean(KEY_SEED_V2, true).apply()
            merged
        } else {
            base.map { CountdownEngine.enrichAlert(it) }
        }
        return result
    }

    fun saveAlerts(alerts: List<ExamAlert>) {
        prefs.edit().putString(KEY_JSON, ExamJsonImporter.exportToJson(alerts)).apply()
    }

    fun mergeById(current: List<ExamAlert>, incoming: List<ExamAlert>): List<ExamAlert> {
        val merged = FeedWorkerEngine.dedupeAndUpsert(current, incoming).items
        saveAlerts(merged)
        return merged
    }

    fun replaceAll(incoming: List<ExamAlert>): List<ExamAlert> {
        val replaced = incoming.map { CountdownEngine.enrichAlert(it) }
        saveAlerts(replaced)
        return replaced
    }

    fun resetToDefault(): List<ExamAlert> {
        val exactDemo = ExamJsonImporter.dryRunParse(ExamJsonImporter.USER_EXACT_DEMO_JSON, emptySet()).parsedAlerts
        val byId = linkedMapOf<String, ExamAlert>()
        exactDemo.forEach { byId[it.id] = CountdownEngine.enrichAlert(it) }
        CatalogData.fallbackAlerts.forEach { existing ->
            if (!byId.containsKey(existing.id)) {
                byId[existing.id] = CountdownEngine.enrichAlert(existing)
            }
        }
        val defaults = byId.values.toList()
        saveAlerts(defaults)
        prefs.edit().putBoolean(KEY_SEED_V2, true).apply()
        return defaults
    }

    companion object {
        const val STORAGE_KEY = "cafesathi_exams_v1"
        private const val KEY_JSON = "exams_payload"
        private const val KEY_SEED_V2 = "seeded_user_demo_v2"
    }
}
