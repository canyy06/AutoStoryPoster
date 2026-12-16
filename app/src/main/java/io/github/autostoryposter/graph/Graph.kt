package io.github.autostoryposter.graph

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import io.github.autostoryposter.data.model.RunResult
import io.github.autostoryposter.data.model.Target
import io.github.autostoryposter.share.PublishResult
import io.github.autostoryposter.share.StoryPublisher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Instagram Graph API (stage 6: skeleton). This is the only part of the app that talks to
 * the network, and only when the user selects "Instagram API" and connects an account.
 */

/** Long-lived access token, encrypted at rest. Never logged. */
class SecureStore(context: Context) {
    private val prefs: SharedPreferences by lazy {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        @Suppress("DEPRECATION")
        EncryptedSharedPreferences.create(
            context,
            "secure_store",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    var accessToken: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) = prefs.edit { if (value.isNullOrBlank()) remove(KEY_TOKEN) else putString(KEY_TOKEN, value) }

    private companion object {
        const val KEY_TOKEN = "ig_access_token"
    }
}

/**
 * Uploads a video somewhere publicly reachable and returns its URL; the Graph API fetches
 * the video from there. Not implemented yet: the owner will choose Firebase Storage or
 * Cloudflare R2 (see README, "Instagram API").
 */
interface MediaHost {
    suspend fun upload(file: File): String
}

class GraphApiClient(
    private val http: OkHttpClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build(),
    private val baseUrl: String = BASE_URL,
) {
    /** URL for the connection test. The token travels in the Authorization header, never in the URL. */
    fun testUrl(igUserId: String): HttpUrl =
        baseUrl.toHttpUrl().newBuilder()
            .addPathSegment(igUserId.trim())
            .addQueryParameter("fields", "id,username")
            .build()

    /** Returns the account's username (or id) on success. Error messages never contain the token. */
    suspend fun testConnection(igUserId: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(testUrl(igUserId)).header("Authorization", authHeader(token.trim())).build()
            http.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(body) }.getOrNull()
                if (!resp.isSuccessful) {
                    val msg = json?.optJSONObject("error")?.optString("message").orEmpty()
                    error("HTTP ${resp.code}${if (msg.isNotBlank()) ": $msg" else ""}")
                }
                json?.optString("username")?.takeIf { it.isNotBlank() } ?: json?.optString("id").orEmpty()
            }
        }
    }

    // Future (needs a MediaHost): POST /{ig-user-id}/media (media_type=STORIES, video_url),
    // poll GET /{container-id}?fields=status_code until FINISHED, then POST /{ig-user-id}/media_publish.

    companion object {
        /** Graph API version; bump when Meta retires it. */
        const val BASE_URL = "https://graph.facebook.com/v23.0"

        fun authHeader(token: String) = "Bearer $token"
    }
}

/**
 * Posts stories through the Graph API. Fully in the background (no screen needed) once a
 * [MediaHost] exists; until then it reports that manual sharing is needed.
 */
class InstagramGraphApiPublisher(private val mediaHost: MediaHost?) : StoryPublisher {
    override val target = Target.INSTAGRAM

    override suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult {
        if (mediaHost == null) return PublishResult(RunResult.NEEDS_MANUAL, "Instagram API: no media host configured yet")
        return PublishResult(RunResult.NEEDS_MANUAL, "Instagram API publishing is not implemented yet")
    }
}
