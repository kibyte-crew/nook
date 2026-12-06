package io.github.kibyte_crew.nook.data.drive

import io.github.kibyte_crew.nook.data.common.AppDispatchers
import io.github.kibyte_crew.nook.data.common.Logger
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** What Drive said to a request. */
enum class DriveReply {
    OK,

    /** The token was refused. */
    UNAUTHORIZED,

    /** Refused for this project, usually because the Drive API isn't turned on. */
    FORBIDDEN,
    OFFLINE,
    ERROR
}

/** Drive's REST API. Only this package makes HTTP calls. */
@Singleton
class DriveApi @Inject constructor(private val dispatchers: AppDispatchers, private val logger: Logger) {
    private val http = OkHttpClient()

    /** The smallest request that proves [token] opens Nook's folder: list one file in it. */
    suspend fun ping(token: String): DriveReply = withContext(dispatchers.io) {
        val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
            .addQueryParameter("spaces", DriveLayout.SPACE)
            .addQueryParameter("pageSize", "1")
            .addQueryParameter("fields", "files(id)")
            .build()
        val request = Request.Builder().url(url).header("Authorization", "Bearer $token").build()
        try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) logger.w(TAG, "Drive answered ${response.code}")
                when {
                    response.isSuccessful -> DriveReply.OK
                    response.code == UNAUTHORIZED -> DriveReply.UNAUTHORIZED
                    response.code == FORBIDDEN -> DriveReply.FORBIDDEN
                    else -> DriveReply.ERROR
                }
            }
        } catch (e: IOException) {
            logger.w(TAG, "Drive unreachable", e)
            DriveReply.OFFLINE
        }
    }

    private companion object {
        const val TAG = "NookDrive"
        const val UNAUTHORIZED = 401
        const val FORBIDDEN = 403
    }
}
