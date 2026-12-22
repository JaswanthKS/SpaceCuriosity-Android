package com.spacecuriosity.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PastLaunch(
    val id: String,
    val name: String,
    val provider: String,
    val rocket: String,
    val pad: String,
    val launchAtMillis: Long,
    val precise: Boolean,
    val status: String,
    /** success, failure, partial or other — as classified by SpaceCuriosity's archive. */
    val outcome: String,
    val location: String = "",
    val imageUrl: String? = null,
    val detailUrl: String? = null,
    val webcastUrl: String? = null,
    val description: String = ""
)

data class PastLaunchPage(
    val launches: List<PastLaunch>,
    val total: Int,
    val hasMore: Boolean,
    val page: Int
)

/**
 * Past launches from the AWS launch library. Its year files stay on the phone and searching runs here, so the
 * website's server does no work and the archive still opens offline once it has been read.
 */
object PastLaunchRepository {
    suspend fun page(
        page: Int,
        query: String = "",
        outcome: String = "",
        forceRefresh: Boolean = false,
        fromMillis: Long? = null,
        toMillis: Long? = null,
        providerId: Int? = null,
        oldestFirst: Boolean = false
    ): Result<PastLaunchPage> = withContext(Dispatchers.IO) {
        runCatching { LaunchLibrary.pastPage(page, query, outcome, forceRefresh, fromMillis, toMillis, providerId, oldestFirst) }
    }
}
