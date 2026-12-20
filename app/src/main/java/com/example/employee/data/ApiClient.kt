package com.example.employee.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** An error to show the user. [message] is the backend's `message` where there is one. */
class ApiException(val status: Int, override val message: String) : Exception(message)

/**
 * The one HTTP client for the app: adds the token to every protected call and handles
 * 401 (session over -> [onUnauthorized]) and 403 ("You don't have access") in one place.
 */
class ApiClient(
    private val baseUrl: String,
    private val session: SessionStore,
    private val onUnauthorized: () -> Unit,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * Sends a request and returns the response body text.
     * [authenticated] is false only for login: its 401 means "Invalid code", not an expired session.
     */
    suspend fun send(
        method: String,
        path: String,
        body: JSONObject? = null,
        authenticated: Boolean = true,
    ): String = withContext(Dispatchers.IO) {
        val requestBody = when {
            body != null -> body.toString().toRequestBody(JSON)
            method == "GET" -> null
            else -> "".toRequestBody(JSON) // POST/PATCH need a body, even an empty one
        }
        val request = Request.Builder().url(baseUrl.trimEnd('/') + path).method(method, requestBody).apply {
            if (authenticated) session.token?.let { header("Authorization", "Bearer $it") }
        }.build()

        // Both sending the request and reading the reply can fail on a bad connection.
        val (r, text) = try {
            http.newCall(request).execute().use { it to it.body?.string().orEmpty() }
        } catch (e: IOException) {
            throw ApiException(0, "Can't reach the server. Check your connection and try again.")
        }

        if (r.isSuccessful) return@withContext text

        val backendMessage = runCatching { JSONObject(text).optString("message") }.getOrNull()
            ?.takeIf { it.isNotBlank() }
        when {
            r.code == 401 && authenticated -> {
                withContext(Dispatchers.Main) { onUnauthorized() }
                throw ApiException(401, "Your session has ended. Please log in again.")
            }
            r.code == 403 -> throw ApiException(403, "You don't have access")
            else -> throw ApiException(r.code, backendMessage ?: "Something went wrong (${r.code})")
        }
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
