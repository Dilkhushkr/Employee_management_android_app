package com.example.employee.data

import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

private fun JSONObject.str(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONObject.dbl(key: String): Double? = if (isNull(key) || !has(key)) null else optDouble(key)

data class User(val id: String, val name: String, val phone: String, val role: String) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("phone", phone).put("role", role)

    companion object {
        fun from(o: JSONObject) = User(
            id = o.str("id") ?: o.str("_id").orEmpty(),
            name = o.str("name").orEmpty(),
            phone = o.str("phone").orEmpty(),
            role = o.str("role").orEmpty(),
        )
    }
}

data class AttendanceRecord(
    val id: String,
    val date: String,
    val status: String,
    val checkInTime: Instant?,
    val checkOutTime: Instant?,
    val totalHours: Double?,
) {
    companion object {
        fun from(o: JSONObject) = AttendanceRecord(
            id = o.str("_id").orEmpty(),
            date = o.str("date").orEmpty(),
            status = o.str("status").orEmpty(),
            checkInTime = o.str("checkInTime")?.let(Instant::parse),
            checkOutTime = o.str("checkOutTime")?.let(Instant::parse),
            totalHours = o.dbl("totalHours"),
        )
    }
}

data class LeaveType(
    val id: String,
    val name: String,
    val isPaid: Boolean,
    val allowHalfDay: Boolean,
    val requiresDocument: Boolean,
    val minimumNoticeDays: Int,
    /** 0 means no limit. */
    val maximumConsecutiveDays: Int,
) {
    companion object {
        fun from(o: JSONObject) = LeaveType(
            id = o.str("_id").orEmpty(),
            name = o.str("name") ?: "Leave",
            isPaid = o.optBoolean("isPaid"),
            allowHalfDay = o.optBoolean("allowHalfDay"),
            requiresDocument = o.optBoolean("requiresDocument"),
            minimumNoticeDays = o.optInt("minimumNoticeDays"),
            maximumConsecutiveDays = o.optInt("maximumConsecutiveDays"),
        )
    }
}

data class LeaveBalance(
    val id: String,
    val leaveType: LeaveType,
    val leaveYear: Int,
    val allocated: Double,
    val carryForward: Double,
    val manualAdjustment: Double,
    val used: Double,
    val pending: Double,
    val available: Double,
) {
    companion object {
        /** Returns null for a balance whose leave type is missing (e.g. deleted), so it is skipped. */
        fun from(o: JSONObject): LeaveBalance? {
            val type = o.optJSONObject("leaveTypeId") ?: return null
            return LeaveBalance(
                id = o.str("_id").orEmpty(),
                leaveType = LeaveType.from(type),
                leaveYear = o.optInt("leaveYear"),
                allocated = o.optDouble("allocated", 0.0),
                carryForward = o.optDouble("carryForward", 0.0),
                manualAdjustment = o.optDouble("manualAdjustment", 0.0),
                used = o.optDouble("used", 0.0),
                pending = o.optDouble("pending", 0.0),
                available = o.optDouble("available", 0.0),
            )
        }
    }
}

enum class LeaveStatus { PENDING, APPROVED, REJECTED, CANCELLED }

enum class DayType(val apiValue: String, val label: String) {
    FULL_DAY("FULL_DAY", "Full day"),
    FIRST_HALF("FIRST_HALF", "First half"),
    SECOND_HALF("SECOND_HALF", "Second half"),
}

data class LeaveRequest(
    val id: String,
    val leaveTypeName: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalDays: Double,
    val reason: String,
    val status: LeaveStatus?,
    val rejectionReason: String?,
) {
    companion object {
        fun from(o: JSONObject) = LeaveRequest(
            id = o.str("_id").orEmpty(),
            leaveTypeName = o.optJSONObject("leaveTypeId")?.str("name") ?: "Leave",
            startDate = LocalDate.parse(o.optString("startDate").take(10)),
            endDate = LocalDate.parse(o.optString("endDate").take(10)),
            totalDays = o.optDouble("totalDays", 0.0),
            reason = o.str("reason").orEmpty(),
            status = o.str("status")?.let { s -> LeaveStatus.entries.firstOrNull { it.name == s } },
            rejectionReason = o.str("rejectionReason"),
        )
    }
}
