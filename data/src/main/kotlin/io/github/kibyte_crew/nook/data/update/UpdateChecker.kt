package io.github.kibyte_crew.nook.data.update

import io.github.kibyte_crew.nook.data.common.AppConfig
import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface UpdateResult {
    data object UpToDate : UpdateResult

    data class Available(val version: String, val page: String) : UpdateResult

    data object Failed : UpdateResult
}

/**
 * Asks GitHub for the latest release. It runs when the user taps "Check for updates", and once a day
 * only if they have turned on update notifications. The request carries no identifier of the user
 * or phone.
 */
@Singleton
class UpdateChecker @Inject constructor(
    private val config: AppConfig,
    private val dispatchers: AppDispatchers,
    private val logger: Logger
) {
    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(): UpdateResult = withContext(dispatchers.io) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/${config.githubRepo}/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
        try {
            http.newCall(request).execute().use { response ->
                // No release has been published yet, so there is nothing newer.
                if (response.code == NOT_FOUND) return@withContext UpdateResult.UpToDate
                if (!response.isSuccessful) {
                    logger.w(TAG, "GitHub answered ${response.code}")
                    return@withContext UpdateResult.Failed
                }
                val body = response.body?.string() ?: return@withContext UpdateResult.Failed
                decide(json.parseToJsonElement(body).jsonObject)
            }
        } catch (e: IOException) {
            logger.w(TAG, "GitHub unreachable", e)
            UpdateResult.Failed
        } catch (e: IllegalArgumentException) {
            logger.w(TAG, "GitHub's answer wasn't understood", e)
            UpdateResult.Failed
        }
    }

    private fun decide(release: JsonObject): UpdateResult {
        val tag = (release["tag_name"] as? JsonPrimitive)?.content ?: return UpdateResult.Failed
        val page = (release["html_url"] as? JsonPrimitive)?.content
            ?: "https://github.com/${config.githubRepo}/releases/latest"
        val latest = numbers(tag)
        return when {
            latest.isEmpty() -> UpdateResult.Failed
            isNewer(latest, numbers(config.versionName)) -> UpdateResult.Available(tag.trimStart('v', 'V'), page)
            else -> UpdateResult.UpToDate
        }
    }

    internal companion object {
        private const val TAG = "NookUpdate"
        private const val NOT_FOUND = 404

        /** "v1.2.3-beta" gives 1, 2, 3. */
        fun numbers(version: String): List<Int> =
            version.trimStart('v', 'V').substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }

        fun isNewer(latest: List<Int>, current: List<Int>): Boolean {
            for (i in 0 until maxOf(latest.size, current.size)) {
                val a = latest.getOrElse(i) { 0 }
                val b = current.getOrElse(i) { 0 }
                if (a != b) return a > b
            }
            return false
        }
    }
}
