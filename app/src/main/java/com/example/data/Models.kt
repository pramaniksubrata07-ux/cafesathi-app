package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CafeTab(val label: String, val bengaliLabel: String, val shortLabel: String = label) {
    HOME("Home", "হোম", "Home"),
    ALERTS("Alerts", "বিজ্ঞপ্তি", "Alerts"),
    SERVICES("Services", "পরিষেবা", "Hub"),
    TOOLS("Tools", "টুলস", "Tools"),
    AUTO_FILL("Auto Fill", "অটো ফিল", "AutoFill"),
    KHATA("Khata", "খাতা", "Khata")
}

enum class ToolkitTool(val label: String, val shortLabel: String, val subtitle: String) {
    RESIZER("Photo & Sig Resizer", "Resizer", "SSC, WBPSC, PAN & Custom KB"),
    PASSPORT("Passport Sheet Maker", "Passport", "4×6 (6/8) & A4 (30) Print"),
    PDF("PDF Toolkit", "PDF", "Merge, Split, Compress & Rotate"),
    PVC("PVC / ID Card Layout", "PVC Card", "Front + Back A4 Alignment"),
    POSTER("Shop & Exam Poster", "Poster", "WhatsApp Status & Promo Art")
}

enum class ResizePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val minKb: Int,
    val maxKb: Int,
    val targetWidth: Int?,
    val targetHeight: Int?,
    val isSignature: Boolean = false
) {
    SSC_PHOTO("ssc_photo", "SSC Photo", "20KB–50KB • 3.5×4.5cm", 20, 50, 413, 531),
    SSC_SIGNATURE("ssc_sig", "SSC Signature", "10KB–20KB • 4.0×2.0cm", 10, 20, 472, 236, true),
    WBPSC_PHOTO("wbpsc_photo", "WBPSC Photo", "30KB–100KB • 3.5×4.5cm", 30, 100, 413, 531),
    PAN_PHOTO("pan_photo", "PAN Photo", "10KB–50KB • 213×213px", 10, 50, 213, 213),
    CUSTOM("custom", "Custom KB", "Any target KB size", 10, 50, null, null)
}

enum class PassportLayout(
    val id: String,
    val label: String,
    val detail: String,
    val sheetWidthPx: Int,
    val sheetHeightPx: Int,
    val cols: Int,
    val rows: Int
) {
    FOUR_BY_SIX_6("4x6_6", "4×6\" (6 Photos)", "3×2 Landscape • 300 DPI", 1800, 1200, 3, 2),
    FOUR_BY_SIX_8("4x6_8", "4×6\" (8 Photos)", "4×2 Landscape • 300 DPI", 1800, 1200, 4, 2),
    A4_30("a4_30", "A4 Sheet (30 Photos)", "5×6 Portrait • 300 DPI", 2480, 3508, 5, 6)
}

enum class CustomerStatus(val displayName: String) {
    PENDING("Pending"),
    COMPLETED("Completed")
}

enum class DocStatus(val displayName: String) {
    PENDING("Pending"),
    COLLECTED("Collected")
}

enum class DeliveryMode(val displayName: String) {
    PICKUP("Pickup"),
    WHATSAPP_PDF("WhatsApp PDF")
}

enum class ServiceCategory(val displayName: String) {
    EXAM("Exam"),
    IDENTITY("Identity"),
    SCHOLARSHIP("Scholarship"),
    BANKING_TAX("Banking/Tax"),
    TRAVEL("Travel"),
    PRINT_SCAN("Print/Scan"),
    OTHER("Other")
}

enum class WhatsAppTemplate(val label: String) {
    FORM_SUBMITTED("Form Submitted"),
    DOC_MISSING("Doc Missing"),
    PAYMENT_DUE("Payment Due"),
    READY("Admit / Print Ready")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shopName: String = "My Cyber Cafe",
    val ownerName: String = "",
    val phone: String = "",
    val address: String = "",
    val upiNote: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tokenNo: Int = 1,
    val name: String = "",
    val phone: String = "",
    val serviceName: String = "",
    val serviceCategory: String = ServiceCategory.EXAM.displayName,
    val totalCharge: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = CustomerStatus.PENDING.displayName,
    val docStatus: String = DocStatus.PENDING.displayName,
    val deliveryMode: String = DeliveryMode.PICKUP.displayName,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dueAmount: Double get() = (totalCharge - paidAmount).coerceAtLeast(0.0)
    val completedFlag: Boolean get() = status == CustomerStatus.COMPLETED.displayName
    val docsCollectedFlag: Boolean get() = docStatus == DocStatus.COLLECTED.displayName
}

@Keep
@IgnoreExtraProperties
data class ExpenseEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Paper & Ink",
    val amount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GlobalNotificationDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val titleBn: String = "",
    val authority: String = "",
    val category: String = "Central Govt",
    val startDate: String = "Active",
    val lastDate: String = "Check Portal",
    val lastDateEpochMs: Long = 0L,
    val vacancyFeeSummary: String = "",
    val photoRule: String = "20KB–50KB JPG",
    val sigRule: String = "10KB–20KB JPG",
    val requiredDocs: List<String> = emptyList(),
    val officialUrl: String = "https://ssc.gov.in",
    val pinned: Boolean = false,
    val verified: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AlertFilter(val label: String) {
    ALL("All"),
    CENTRAL("Central Govt"),
    WEST_BENGAL("West Bengal"),
    OTHER_STATES("Other States"),
    ADMIT_CARD("Admit Card"),
    RESULT("Result"),
    ANSWER_KEY("Answer Key"),
    SCHOLARSHIP("Scholarship"),
    SCHEMES("Schemes"),
    CLOSING_SOON("Closing Soon"),
    NEEDS_URL_CHECK("Needs URL Check")
}

enum class LinkVerificationStatus(val label: String) {
    PENDING_CHECK("Pending Check"),
    VERIFIED_DIRECT("Verified Direct"),
    HOMEPAGE_WARNING("Homepage Warning"),
    INVALID_URL("Invalid URL")
}

enum class DeadlineUrgency {
    EXPIRED,
    CLOSING_TODAY,
    CLOSING_SOON,
    ACTIVE,
    UNKNOWN
}

data class ExamDocumentSpec(
    val name: String,
    val rule: String,
    val suggestedFileName: String,
    val preset: ResizePreset = ResizePreset.SSC_PHOTO,
    val mandatory: String = "Required",
    val toolType: String = "image-resizer"
)

data class ExamAlert(
    val id: String,
    val title: String,
    val titleBn: String,
    val authority: String,
    val category: String,
    val tags: List<String>,
    val startDate: String,
    val lastDate: String,
    val daysRemaining: Int?,
    val vacancyFeeSummary: String,
    val photoRule: String,
    val sigRule: String,
    val requiredDocs: List<String>,
    val officialUrl: String,
    val recommendedPreset: ResizePreset = ResizePreset.SSC_PHOTO,
    val pinned: Boolean = false,
    val source: String = "Verified",
    val directNotificationUrl: String = officialUrl,
    val linkStatus: LinkVerificationStatus = LinkVerificationStatus.PENDING_CHECK,
    val isHomepageOnly: Boolean = false,
    val linkIssues: List<String> = emptyList(),
    val documents: List<ExamDocumentSpec> = emptyList(),
    val deadlineUrgency: DeadlineUrgency = DeadlineUrgency.UNKNOWN,
    val deadlineBadgeText: String = "",
    val posterBadgeText: String = "CHECK NOTICE",
    val mandatoryLastDateText: String = lastDate,
    val linkWarningNote: String = "",
    val posterHeadline: String = "",
    val whatsappCaption: String = "",
    val recordType: String = "exam",
    val region: String = "",
    val updatedAt: String = ""
) {
    val closingSoon: Boolean
        get() = deadlineUrgency == DeadlineUrgency.CLOSING_TODAY ||
            deadlineUrgency == DeadlineUrgency.CLOSING_SOON ||
            (daysRemaining != null && daysRemaining in 0..5)

    val needsUrlCheck: Boolean
        get() = linkStatus != LinkVerificationStatus.VERIFIED_DIRECT || isHomepageOnly

    val isExpired: Boolean
        get() = deadlineUrgency == DeadlineUrgency.EXPIRED || (daysRemaining != null && daysRemaining < 0)
}

enum class HubDomain(val label: String, val bengali: String) {
    ALL("All Services", "সব পরিষেবা"),
    EXAMS("Exams & Admissions", "পরীক্ষা ও ভর্তি"),
    IDENTITY("Identity & Citizen", "পরিচয় ও নাগরিক"),
    BANKING("Banking, Tax & Biz", "ব্যাংকিং ও ট্যাক্স"),
    TRAVEL("Travel & Utility", "ট্রাভেল ও বিল"),
    PRINT("Print, Scan & Studio", "প্রিন্ট ও স্টুডিও")
}

data class ServiceSopItem(
    val id: String,
    val title: String,
    val titleBn: String,
    val domain: HubDomain,
    val khataCategory: ServiceCategory,
    val feeNote: String,
    val turnaround: String,
    val requiredDocs: List<String>,
    val rejectionReasons: List<String>,
    val officialUrl: String,
    val photoPreset: ResizePreset? = null
)

@Keep
@IgnoreExtraProperties
data class ApplicantProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val fatherName: String = "",
    val motherName: String = "",
    val dob: String = "",
    val gender: String = "",
    val category: String = "General",
    val aadhaarLast4: String = "",
    val pan: String = "",
    val mobile: String = "",
    val email: String = "",
    val address: String = "",
    val pin: String = "",
    val state: String = "West Bengal",
    val qualification: String = "",
    val rollOrRegNo: String = "",
    val photoPreset: String = ResizePreset.SSC_PHOTO.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AutoFillTemplate(
    val id: String,
    val label: String,
    val shortLabel: String,
    val portalHint: String,
    val recommendedPreset: ResizePreset
) {
    SSC_CENTRAL("ssc_central", "SSC / Central Exam", "SSC/Central", "ssc.gov.in / rrbapply.gov.in", ResizePreset.SSC_PHOTO),
    WB_GOVT_POLICE("wb_govt_police", "WB Govt / Police", "WB Govt", "wbpolice.gov.in / psc.wb.gov.in", ResizePreset.WBPSC_PHOTO),
    SCHOLARSHIP("scholarship", "Scholarship (SVMCM/NSP)", "Scholarship", "svmcm.wbhed.gov.in / scholarships.gov.in", ResizePreset.WBPSC_PHOTO),
    PAN_CITIZEN("pan_citizen", "PAN / Citizen Form", "PAN/Citizen", "onlineservices.nsdl.com / utiitsl.com", ResizePreset.PAN_PHOTO),
    CUSTOM("custom", "Custom Form", "Custom", "Any Portal / Local Helper Extension", ResizePreset.CUSTOM)
}

data class AutoFillFieldRow(
    val key: String,
    val label: String,
    val value: String,
    val hint: String = ""
)

object AutoFillMapper {
    val allFieldKeys: List<Pair<String, String>> = listOf(
        "fullName" to "Candidate Full Name",
        "fatherName" to "Father's Name",
        "motherName" to "Mother's Name",
        "dob" to "Date of Birth",
        "gender" to "Gender",
        "category" to "Category",
        "aadhaarLast4" to "Aadhaar Last 4 / Ref",
        "pan" to "PAN Number",
        "mobile" to "Mobile Number",
        "email" to "Email Address",
        "address" to "Full Address",
        "pin" to "PIN Code",
        "state" to "State / UT",
        "qualification" to "Highest Qualification",
        "rollOrRegNo" to "Roll / Reg No.",
        "photoPreset" to "Photo/Sig Preset"
    )

    fun mapFields(
        applicant: ApplicantProfile,
        template: AutoFillTemplate,
        customKeys: Set<String> = allFieldKeys.map { it.first }.toSet()
    ): List<AutoFillFieldRow> {
        val presetLabel = ResizePreset.entries.firstOrNull { it.id == applicant.photoPreset }?.let {
            "${it.label} (${it.subtitle})"
        } ?: applicant.photoPreset

        val fullMap = linkedMapOf(
            "fullName" to AutoFillFieldRow("fullName", "Full Name (Block Letters)", applicant.fullName.uppercase(), "Exact spelling per 10th admit"),
            "fatherName" to AutoFillFieldRow("fatherName", "Father's Name", applicant.fatherName.uppercase(), "Match Aadhaar & marksheet"),
            "motherName" to AutoFillFieldRow("motherName", "Mother's Name", applicant.motherName.uppercase(), "Exact spelling"),
            "dob" to AutoFillFieldRow("dob", "Date of Birth", applicant.dob, "DD/MM/YYYY"),
            "gender" to AutoFillFieldRow("gender", "Gender", applicant.gender, "Male / Female / Other"),
            "category" to AutoFillFieldRow("category", "Caste / Category", applicant.category, "Keep certificate handy if reserved"),
            "aadhaarLast4" to AutoFillFieldRow("aadhaarLast4", "Aadhaar Last 4 / Ref Note", applicant.aadhaarLast4, "Full Aadhaar never stored"),
            "pan" to AutoFillFieldRow("pan", "PAN Number", applicant.pan.uppercase(), "10-character alphanumeric"),
            "mobile" to AutoFillFieldRow("mobile", "Mobile Number", applicant.mobile, "OTP-linked active SIM"),
            "email" to AutoFillFieldRow("email", "Email ID", applicant.email, "Active inbox for admit/alerts"),
            "address" to AutoFillFieldRow("address", "Postal Address", applicant.address, "Village / Road / PO / Dist"),
            "pin" to AutoFillFieldRow("pin", "PIN Code", applicant.pin, "6-digit Indian PIN"),
            "state" to AutoFillFieldRow("state", "State / UT", applicant.state, "Domicile state"),
            "qualification" to AutoFillFieldRow("qualification", "Highest Qualification", applicant.qualification, "Board / Year / %"),
            "rollOrRegNo" to AutoFillFieldRow("rollOrRegNo", "Roll / Registration No.", applicant.rollOrRegNo, "Previous exam or OTR ID"),
            "photoPreset" to AutoFillFieldRow("photoPreset", "Photo / Sig Rule", presetLabel, "Use Toolkit → Resizer")
        )

        val orderedKeys = when (template) {
            AutoFillTemplate.SSC_CENTRAL -> listOf(
                "fullName", "fatherName", "motherName", "dob", "gender", "category",
                "aadhaarLast4", "mobile", "email", "qualification", "rollOrRegNo",
                "address", "pin", "state", "photoPreset"
            )
            AutoFillTemplate.WB_GOVT_POLICE -> listOf(
                "fullName", "fatherName", "motherName", "dob", "gender", "category",
                "mobile", "email", "address", "pin", "state",
                "qualification", "rollOrRegNo", "aadhaarLast4", "photoPreset"
            )
            AutoFillTemplate.SCHOLARSHIP -> listOf(
                "fullName", "fatherName", "motherName", "dob", "gender", "category",
                "qualification", "rollOrRegNo", "mobile", "email",
                "address", "pin", "state", "aadhaarLast4", "photoPreset"
            )
            AutoFillTemplate.PAN_CITIZEN -> listOf(
                "fullName", "fatherName", "dob", "gender", "pan", "aadhaarLast4",
                "mobile", "email", "address", "pin", "state", "photoPreset"
            )
            AutoFillTemplate.CUSTOM -> allFieldKeys.map { it.first }.filter { it in customKeys }
        }
        return orderedKeys.mapNotNull { fullMap[it] }
    }

    fun toTsv(rows: List<AutoFillFieldRow>): String =
        rows.joinToString("\n") { "${it.label}\t${it.value.ifBlank { "-" }}" }

    fun toJson(rows: List<AutoFillFieldRow>): String {
        val obj = org.json.JSONObject()
        rows.forEach { obj.put(it.key, it.value) }
        return obj.toString(2)
    }

    fun toExtensionPayload(
        applicant: ApplicantProfile,
        template: AutoFillTemplate,
        rows: List<AutoFillFieldRow>
    ): String {
        val fieldsObj = org.json.JSONObject()
        rows.forEach { fieldsObj.put(it.key, it.value) }
        val root = org.json.JSONObject().apply {
            put("schema", "cafesathi.autofill.v1")
            put("generatedAtEpochMs", System.currentTimeMillis())
            put("templateId", template.id)
            put("templateLabel", template.label)
            put("portalHint", template.portalHint)
            put("photoPreset", applicant.photoPreset)
            put("privacyNote", "Aadhaar stored as last-4/ref note only. Cross-origin govt portals require a local helper/extension.")
            put("fields", fieldsObj)
        }
        return root.toString(2)
    }

    fun toPrintSlipText(
        shopName: String,
        applicant: ApplicantProfile,
        template: AutoFillTemplate,
        rows: List<AutoFillFieldRow>
    ): String = buildString {
        appendLine("================================")
        appendLine("  $shopName — FORM VERIFY SLIP")
        appendLine("================================")
        appendLine("Template: ${template.label}")
        appendLine("Applicant: ${applicant.fullName.ifBlank { "Draft" }}")
        appendLine("Portal: ${template.portalHint}")
        appendLine("--------------------------------")
        rows.forEach { row ->
            appendLine("${row.label}: ${row.value.ifBlank { "[BLANK]" }}")
        }
        appendLine("--------------------------------")
        appendLine("Please check spelling & DOB before final submit.")
        appendLine("Prepared via CafeSathi (100% Local)")
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
