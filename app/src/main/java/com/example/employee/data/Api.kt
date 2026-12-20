package com.example.employee.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** The eight endpoints the mobile app uses. Nothing else. */
class Api(private val client: ApiClient) {

    // 1. POST /api/auth/login-code
    suspend fun login(code: String): Pair<String, User> {
        val o = JSONObject(
            client.send("POST", "/api/auth/login-code", JSONObject().put("code", code), authenticated = false)
        )
        return o.getString("token") to User.from(o.getJSONObject("user"))
    }

    // 2. POST /api/mobile/attendance/check-in
    suspend fun checkIn() {
        client.send("POST", "/api/mobile/attendance/check-in")
    }

    // 3. POST /api/mobile/attendance/check-out
    suspend fun checkOut() {
        try {
            client.send("POST", "/api/mobile/attendance/check-out")
        } catch (e: ApiException) {
            if (e.status == 400 && e.message == "checking first") throw ApiException(400, "Please check in first")
            throw e
        }
    }

    // 4. GET /api/mobile/attendance — 404 is normal: not checked in yet, returns null.
    suspend fun todayAttendance(): AttendanceRecord? = try {
        AttendanceRecord.from(JSONObject(client.send("GET", "/api/mobile/attendance")).getJSONObject("record"))
    } catch (e: ApiException) {
        if (e.status == 404) null else throw e
    }

    // 5. GET /api/mobile/leave/balances — plain array
    suspend fun balances(): List<LeaveBalance> =
        JSONArray(client.send("GET", "/api/mobile/leave/balances")).objects().mapNotNull(LeaveBalance::from)

    // 6. POST /api/mobile/leave/requests
    suspend fun applyLeave(
        leaveTypeId: String,
        startDate: LocalDate,
        endDate: LocalDate,
        reason: String,
        dayType: DayType?,
    ) {
        val body = JSONObject()
            .put("leaveTypeId", leaveTypeId)
            .put("startDate", startDate.toString())
            .put("endDate", endDate.toString())
            .put("reason", reason)
        if (dayType != null && startDate == endDate) body.put("dayType", dayType.apiValue)
        client.send("POST", "/api/mobile/leave/requests", body)
    }

    // 7. GET /api/mobile/leave/requests?status= — plain array, newest first
    suspend fun myLeaveRequests(status: LeaveStatus?): List<LeaveRequest> {
        val query = status?.let { "?status=${it.name}" }.orEmpty()
        return JSONArray(client.send("GET", "/api/mobile/leave/requests$query")).objects().map(LeaveRequest::from)
    }

    // 8. PATCH /api/mobile/leave/requests/:id/cancel — response not used; callers refresh the list.
    suspend fun cancelLeave(id: String, reason: String?) {
        val body = reason?.takeIf { it.isNotBlank() }?.let { JSONObject().put("reason", it) }
        client.send("PATCH", "/api/mobile/leave/requests/$id/cancel", body)
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
}
