package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

/**
 * Offline-safe local persistence store for Guest / Demo Mode.
 * Uses SharedPreferences + built-in org.json so preview and testing work immediately
 * with zero login gate, zero network dependency, and zero external library risk.
 */
class LocalDemoStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _customers = MutableStateFlow<List<CustomerEntry>>(emptyList())
    val customers: StateFlow<List<CustomerEntry>> = _customers.asStateFlow()

    private val _expenses = MutableStateFlow<List<ExpenseEntry>>(emptyList())
    val expenses: StateFlow<List<ExpenseEntry>> = _expenses.asStateFlow()

    private val _applicants = MutableStateFlow<List<ApplicantProfile>>(emptyList())
    val applicants: StateFlow<List<ApplicantProfile>> = _applicants.asStateFlow()

    init {
        val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
        if (!initialized) {
            loadSampleCafeData()
        } else {
            reloadFromPrefs()
        }
    }

    private fun reloadFromPrefs() {
        _profile.value = runCatching {
            prefs.getString(KEY_PROFILE, null)?.let { jsonToProfile(JSONObject(it)) }
        }.getOrNull() ?: defaultGuestProfile()

        _customers.value = runCatching {
            val raw = prefs.getString(KEY_CUSTOMERS, "[]") ?: "[]"
            val arr = JSONArray(raw)
            (0 until arr.length()).map { jsonToCustomer(arr.getJSONObject(it)) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }.getOrDefault(emptyList())

        _expenses.value = runCatching {
            val raw = prefs.getString(KEY_EXPENSES, "[]") ?: "[]"
            val arr = JSONArray(raw)
            (0 until arr.length()).map { jsonToExpense(arr.getJSONObject(it)) }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }.getOrDefault(emptyList())

        _applicants.value = runCatching {
            val raw = prefs.getString(KEY_APPLICANTS, "[]") ?: "[]"
            val arr = JSONArray(raw)
            (0 until arr.length()).map { jsonToApplicant(arr.getJSONObject(it)) }
                .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }.getOrDefault(emptyList())
    }

    fun loadSampleCafeData() {
        val nowMs = System.currentTimeMillis()
        val profile = defaultGuestProfile()

        val sampleCustomers = listOf(
            CustomerEntry(
                id = "demo_cust_1",
                userId = GUEST_UID,
                tokenNo = 104,
                name = "Rahul Mondal",
                phone = "9876543210",
                serviceName = "SSC GD Constable Form",
                serviceCategory = ServiceCategory.EXAM.displayName,
                totalCharge = 180.0,
                paidAmount = 100.0,
                status = CustomerStatus.PENDING.displayName,
                docStatus = DocStatus.COLLECTED.displayName,
                deliveryMode = DeliveryMode.WHATSAPP_PDF.displayName,
                notes = "Photo resized 38KB. Waiting for final payment.",
                createdAt = Timestamp(Date(nowMs - 25 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 25 * 60_000L))
            ),
            CustomerEntry(
                id = "demo_cust_2",
                userId = GUEST_UID,
                tokenNo = 103,
                name = "Puja Banerjee",
                phone = "9830112233",
                serviceName = "SVMCM Scholarship Renewal",
                serviceCategory = ServiceCategory.SCHOLARSHIP.displayName,
                totalCharge = 150.0,
                paidAmount = 150.0,
                status = CustomerStatus.COMPLETED.displayName,
                docStatus = DocStatus.COLLECTED.displayName,
                deliveryMode = DeliveryMode.PICKUP.displayName,
                notes = "Income certificate & marksheet uploaded.",
                createdAt = Timestamp(Date(nowMs - 90 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 80 * 60_000L))
            ),
            CustomerEntry(
                id = "demo_cust_3",
                userId = GUEST_UID,
                tokenNo = 102,
                name = "Arjun Das",
                phone = "9007445566",
                serviceName = "WB Police Constable Application",
                serviceCategory = ServiceCategory.EXAM.displayName,
                totalCharge = 220.0,
                paidAmount = 120.0,
                status = CustomerStatus.PENDING.displayName,
                docStatus = DocStatus.PENDING.displayName,
                deliveryMode = DeliveryMode.WHATSAPP_PDF.displayName,
                notes = "Bring signature slip & OBC-B certificate.",
                createdAt = Timestamp(Date(nowMs - 140 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 140 * 60_000L))
            ),
            CustomerEntry(
                id = "demo_cust_4",
                userId = GUEST_UID,
                tokenNo = 101,
                name = "Sujata Roy",
                phone = "9123456789",
                serviceName = "PAN Correction (NSDL) + Print",
                serviceCategory = ServiceCategory.IDENTITY.displayName,
                totalCharge = 160.0,
                paidAmount = 160.0,
                status = CustomerStatus.COMPLETED.displayName,
                docStatus = DocStatus.COLLECTED.displayName,
                deliveryMode = DeliveryMode.PICKUP.displayName,
                notes = "Ack slip printed & handed over.",
                createdAt = Timestamp(Date(nowMs - 200 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 190 * 60_000L))
            ),
            CustomerEntry(
                id = "demo_cust_5",
                userId = GUEST_UID,
                tokenNo = 100,
                name = "Bikash Ghosh",
                phone = "9748009911",
                serviceName = "Aadhaar PVC Card Print (2 Copies)",
                serviceCategory = ServiceCategory.PRINT_SCAN.displayName,
                totalCharge = 80.0,
                paidAmount = 50.0,
                status = CustomerStatus.PENDING.displayName,
                docStatus = DocStatus.COLLECTED.displayName,
                deliveryMode = DeliveryMode.PICKUP.displayName,
                notes = "A4 CR80 layout ready on counter.",
                createdAt = Timestamp(Date(nowMs - 240 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 240 * 60_000L))
            )
        )

        val sampleExpenses = listOf(
            ExpenseEntry(
                id = "demo_exp_1",
                userId = GUEST_UID,
                title = "A4 Glossy Photo Paper (Pack)",
                category = "Paper & Ink",
                amount = 180.0,
                createdAt = Timestamp(Date(nowMs - 180 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 180 * 60_000L))
            ),
            ExpenseEntry(
                id = "demo_exp_2",
                userId = GUEST_UID,
                title = "Broadband Monthly Share",
                category = "Internet",
                amount = 60.0,
                createdAt = Timestamp(Date(nowMs - 300 * 60_000L)),
                updatedAt = Timestamp(Date(nowMs - 300 * 60_000L))
            )
        )

        val sampleApplicants = listOf(
            ApplicantProfile(
                id = "demo_app_1",
                userId = GUEST_UID,
                fullName = "Rahul Mondal",
                fatherName = "Suresh Mondal",
                motherName = "Mina Mondal",
                dob = "14/08/2003",
                gender = "Male",
                category = "SC",
                aadhaarLast4 = "4821",
                pan = "ABCDE1234F",
                mobile = "9876543210",
                email = "rahul.mondal.demo@example.com",
                address = "18 Station Road, Barasat, North 24 Parganas",
                pin = "700124",
                state = "West Bengal",
                qualification = "HS (10+2) — WBCHSE 2021 (78%)",
                rollOrRegNo = "SSC-WB-2026-4401",
                photoPreset = ResizePreset.SSC_PHOTO.id,
                createdAt = Timestamp(Date(nowMs - 100_000L)),
                updatedAt = Timestamp(Date(nowMs - 50_000L))
            ),
            ApplicantProfile(
                id = "demo_app_2",
                userId = GUEST_UID,
                fullName = "Puja Banerjee",
                fatherName = "Arup Banerjee",
                motherName = "Rupa Banerjee",
                dob = "22/03/2005",
                gender = "Female",
                category = "General",
                aadhaarLast4 = "9104",
                pan = "BCDEF5678G",
                mobile = "9830112233",
                email = "puja.banerjee.demo@example.com",
                address = "42 College Para, Serampore, Hooghly",
                pin = "712201",
                state = "West Bengal",
                qualification = "B.Sc 2nd Year (Calcutta Univ.)",
                rollOrRegNo = "SVMCM-2026-8812",
                photoPreset = ResizePreset.WBPSC_PHOTO.id,
                createdAt = Timestamp(Date(nowMs - 200_000L)),
                updatedAt = Timestamp(Date(nowMs - 150_000L))
            ),
            ApplicantProfile(
                id = "demo_app_3",
                userId = GUEST_UID,
                fullName = "Arjun Das",
                fatherName = "Nemai Das",
                motherName = "Saraswati Das",
                dob = "05/11/2002",
                gender = "Male",
                category = "OBC-B",
                aadhaarLast4 = "3379",
                pan = "",
                mobile = "9007445566",
                email = "arjun.das.demo@example.com",
                address = "Village Gopalpur, PO Ranaghat, Nadia",
                pin = "741201",
                state = "West Bengal",
                qualification = "Madhyamik (10th) — WBBSE 2019",
                rollOrRegNo = "WBPRB-2026-1920",
                photoPreset = ResizePreset.SSC_PHOTO.id,
                createdAt = Timestamp(Date(nowMs - 300_000L)),
                updatedAt = Timestamp(Date(nowMs - 250_000L))
            )
        )

        persistAll(profile, sampleCustomers, sampleExpenses, sampleApplicants)
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    fun resetDemoData() {
        persistAll(
            profile = defaultGuestProfile(),
            customers = emptyList(),
            expenses = emptyList(),
            applicants = emptyList()
        )
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    fun saveProfile(shopName: String, ownerName: String, phone: String, address: String, upiNote: String) {
        val current = _profile.value ?: defaultGuestProfile()
        val updated = current.copy(
            shopName = shopName.trim().take(100).ifBlank { "My Cyber Cafe" },
            ownerName = ownerName.trim().take(100),
            phone = phone.filter { it.isDigit() || it == '+' }.take(20),
            address = address.trim().take(240),
            upiNote = upiNote.trim().take(120),
            updatedAt = Timestamp.now()
        )
        _profile.value = updated
        prefs.edit().putString(KEY_PROFILE, profileToJson(updated).toString()).apply()
    }

    fun addCustomer(entry: CustomerEntry): CustomerEntry {
        val now = Timestamp.now()
        val created = entry.copy(
            id = "local_${UUID.randomUUID().toString().take(8)}",
            userId = GUEST_UID,
            createdAt = now,
            updatedAt = now
        )
        val next = listOf(created) + _customers.value
        _customers.value = next
        saveCustomers(next)
        return created
    }

    fun updateCustomer(customerId: String, entry: CustomerEntry) {
        val now = Timestamp.now()
        val next = _customers.value.map { existing ->
            if (existing.id == customerId) {
                entry.copy(
                    id = customerId,
                    userId = GUEST_UID,
                    createdAt = existing.createdAt ?: now,
                    updatedAt = now
                )
            } else existing
        }
        _customers.value = next
        saveCustomers(next)
    }

    fun deleteCustomer(customerId: String) {
        val next = _customers.value.filterNot { it.id == customerId }
        _customers.value = next
        saveCustomers(next)
    }

    fun addExpense(title: String, category: String, amount: Double) {
        val now = Timestamp.now()
        val created = ExpenseEntry(
            id = "exp_${UUID.randomUUID().toString().take(8)}",
            userId = GUEST_UID,
            title = title.trim().take(120),
            category = category.trim().take(40).ifBlank { "Other" },
            amount = amount.coerceIn(0.01, 1_000_000.0),
            createdAt = now,
            updatedAt = now
        )
        val next = listOf(created) + _expenses.value
        _expenses.value = next
        saveExpenses(next)
    }

    fun deleteExpense(expenseId: String) {
        val next = _expenses.value.filterNot { it.id == expenseId }
        _expenses.value = next
        saveExpenses(next)
    }

    fun saveApplicant(existingId: String?, profile: ApplicantProfile): ApplicantProfile {
        val now = Timestamp.now()
        val saved = if (existingId.isNullOrBlank()) {
            val created = profile.copy(
                id = "app_${UUID.randomUUID().toString().take(8)}",
                userId = GUEST_UID,
                createdAt = now,
                updatedAt = now
            )
            val next = listOf(created) + _applicants.value
            _applicants.value = next
            saveApplicants(next)
            created
        } else {
            var out = profile.copy(id = existingId, userId = GUEST_UID, updatedAt = now)
            val next = _applicants.value.map { existing ->
                if (existing.id == existingId) {
                    out = out.copy(createdAt = existing.createdAt ?: now)
                    out
                } else existing
            }
            val finalList = if (next.any { it.id == existingId }) next else listOf(out) + next
            _applicants.value = finalList
            saveApplicants(finalList)
            out
        }
        return saved
    }

    fun deleteApplicant(applicantId: String) {
        val next = _applicants.value.filterNot { it.id == applicantId }
        _applicants.value = next
        saveApplicants(next)
    }

    private fun persistAll(
        profile: UserProfile,
        customers: List<CustomerEntry>,
        expenses: List<ExpenseEntry>,
        applicants: List<ApplicantProfile>
    ) {
        _profile.value = profile
        _customers.value = customers
        _expenses.value = expenses
        _applicants.value = applicants
        prefs.edit()
            .putString(KEY_PROFILE, profileToJson(profile).toString())
            .putString(KEY_CUSTOMERS, JSONArray(customers.map(::customerToJson)).toString())
            .putString(KEY_EXPENSES, JSONArray(expenses.map(::expenseToJson)).toString())
            .putString(KEY_APPLICANTS, JSONArray(applicants.map(::applicantToJson)).toString())
            .apply()
    }

    private fun saveCustomers(list: List<CustomerEntry>) {
        prefs.edit().putString(KEY_CUSTOMERS, JSONArray(list.map(::customerToJson)).toString()).apply()
    }

    private fun saveExpenses(list: List<ExpenseEntry>) {
        prefs.edit().putString(KEY_EXPENSES, JSONArray(list.map(::expenseToJson)).toString()).apply()
    }

    private fun saveApplicants(list: List<ApplicantProfile>) {
        prefs.edit().putString(KEY_APPLICANTS, JSONArray(list.map(::applicantToJson)).toString()).apply()
    }

    private fun defaultGuestProfile() = UserProfile(
        id = GUEST_UID,
        userId = GUEST_UID,
        shopName = "Ma Tara Digital Seva",
        ownerName = "Demo Operator",
        phone = "9830011223",
        address = "Barasat Station Road, WB",
        upiNote = "cafesathi.demo@upi",
        email = "Guest / Demo Mode (Local)",
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now()
    )

    private fun profileToJson(p: UserProfile) = JSONObject().apply {
        put("id", p.id)
        put("userId", p.userId)
        put("shopName", p.shopName)
        put("ownerName", p.ownerName)
        put("phone", p.phone)
        put("address", p.address)
        put("upiNote", p.upiNote)
        put("email", p.email)
        put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun jsonToProfile(o: JSONObject) = UserProfile(
        id = o.optString("id", GUEST_UID),
        userId = o.optString("userId", GUEST_UID),
        shopName = o.optString("shopName", "Ma Tara Digital Seva"),
        ownerName = o.optString("ownerName", ""),
        phone = o.optString("phone", ""),
        address = o.optString("address", ""),
        upiNote = o.optString("upiNote", ""),
        email = o.optString("email", "Guest / Demo Mode (Local)"),
        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
        updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
    )

    private fun customerToJson(c: CustomerEntry) = JSONObject().apply {
        put("id", c.id)
        put("userId", c.userId)
        put("tokenNo", c.tokenNo)
        put("name", c.name)
        put("phone", c.phone)
        put("serviceName", c.serviceName)
        put("serviceCategory", c.serviceCategory)
        put("totalCharge", c.totalCharge)
        put("paidAmount", c.paidAmount)
        put("status", c.status)
        put("docStatus", c.docStatus)
        put("deliveryMode", c.deliveryMode)
        put("notes", c.notes)
        put("createdAtMs", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMs", c.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun jsonToCustomer(o: JSONObject) = CustomerEntry(
        id = o.optString("id", ""),
        userId = o.optString("userId", GUEST_UID),
        tokenNo = o.optInt("tokenNo", 1),
        name = o.optString("name", ""),
        phone = o.optString("phone", ""),
        serviceName = o.optString("serviceName", ""),
        serviceCategory = o.optString("serviceCategory", ServiceCategory.EXAM.displayName),
        totalCharge = o.optDouble("totalCharge", 0.0),
        paidAmount = o.optDouble("paidAmount", 0.0),
        status = o.optString("status", CustomerStatus.PENDING.displayName),
        docStatus = o.optString("docStatus", DocStatus.PENDING.displayName),
        deliveryMode = o.optString("deliveryMode", DeliveryMode.PICKUP.displayName),
        notes = o.optString("notes", ""),
        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
        updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
    )

    private fun expenseToJson(e: ExpenseEntry) = JSONObject().apply {
        put("id", e.id)
        put("userId", e.userId)
        put("title", e.title)
        put("category", e.category)
        put("amount", e.amount)
        put("createdAtMs", e.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMs", e.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun jsonToExpense(o: JSONObject) = ExpenseEntry(
        id = o.optString("id", ""),
        userId = o.optString("userId", GUEST_UID),
        title = o.optString("title", ""),
        category = o.optString("category", "Other"),
        amount = o.optDouble("amount", 0.0),
        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
        updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
    )

    private fun applicantToJson(a: ApplicantProfile) = JSONObject().apply {
        put("id", a.id)
        put("userId", a.userId)
        put("fullName", a.fullName)
        put("fatherName", a.fatherName)
        put("motherName", a.motherName)
        put("dob", a.dob)
        put("gender", a.gender)
        put("category", a.category)
        put("aadhaarLast4", a.aadhaarLast4)
        put("pan", a.pan)
        put("mobile", a.mobile)
        put("email", a.email)
        put("address", a.address)
        put("pin", a.pin)
        put("state", a.state)
        put("qualification", a.qualification)
        put("rollOrRegNo", a.rollOrRegNo)
        put("photoPreset", a.photoPreset)
        put("createdAtMs", a.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMs", a.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun jsonToApplicant(o: JSONObject) = ApplicantProfile(
        id = o.optString("id", ""),
        userId = o.optString("userId", GUEST_UID),
        fullName = o.optString("fullName", ""),
        fatherName = o.optString("fatherName", ""),
        motherName = o.optString("motherName", ""),
        dob = o.optString("dob", ""),
        gender = o.optString("gender", ""),
        category = o.optString("category", "General"),
        aadhaarLast4 = o.optString("aadhaarLast4", ""),
        pan = o.optString("pan", ""),
        mobile = o.optString("mobile", ""),
        email = o.optString("email", ""),
        address = o.optString("address", ""),
        pin = o.optString("pin", ""),
        state = o.optString("state", "West Bengal"),
        qualification = o.optString("qualification", ""),
        rollOrRegNo = o.optString("rollOrRegNo", ""),
        photoPreset = o.optString("photoPreset", ResizePreset.SSC_PHOTO.id),
        createdAt = Timestamp(Date(o.optLong("createdAtMs", System.currentTimeMillis()))),
        updatedAt = Timestamp(Date(o.optLong("updatedAtMs", System.currentTimeMillis())))
    )

    companion object {
        const val GUEST_UID = "local_guest_demo"
        private const val PREFS_NAME = "cafesathi_local_demo_v1"
        private const val KEY_INITIALIZED = "demo_initialized"
        private const val KEY_PROFILE = "guest_profile"
        private const val KEY_CUSTOMERS = "guest_customers"
        private const val KEY_EXPENSES = "guest_expenses"
        private const val KEY_APPLICANTS = "guest_applicants"
    }
}
