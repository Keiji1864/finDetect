package com.ghostteam.findetect.data.sync

import com.ghostteam.findetect.core.di.AuthClient
import com.ghostteam.findetect.core.network.ApiStatusException
import com.ghostteam.findetect.core.network.SessionOwner
import com.ghostteam.findetect.domain.model.SessionIdentity
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.*
import io.ktor.utils.io.cancel
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

class FinanceSyncApi @Inject constructor(private val client: HttpClient, @AuthClient private val startup: HttpClient) {
    @Serializable
    internal data class Page(
        val revision: Long,
        val tables: Map<String, List<WireRow>>,
        val nextSection: Int? = null,
        val nextAfter: String? = null,
        @Transient val supportsStarterAchievements: Boolean = false,
    )

    internal fun paged(owner: SessionIdentity) = Paged(client) { attributes.put(SessionOwner, owner) }
    internal fun initialPaged(token: String) = Paged(startup) { bearerAuth(token) }

    internal class Paged(
        private val client: HttpClient,
        private val authorize: HttpRequestBuilder.() -> Unit,
    ) {
        suspend fun page(
            revision: Long,
            snapshot: Long? = null,
            section: Int = 0,
            after: String? = null,
            includeStarterHistory: Boolean = false,
        ): Page? {
            val response = try {
                client.get("sync/page") {
                    authorize()
                    starterHeader(includeStarterHistory)
                    parameter("revision", revision)
                    if (snapshot != null) parameter("snapshot", snapshot)
                    parameter("section", section)
                    if (after != null) parameter("after", after)
                }
            } catch (error: ApiStatusException) {
                if (error.status == 404 && snapshot == null) return null
                throw error
            }
            if (response.status == HttpStatusCode.NotFound && snapshot == null) {
                response.bodyAsChannel().cancel()
                return null
            }
            response.requireOk()
            return response.body<Page>().copy(supportsStarterAchievements = response.headers[STARTER_HEADER] == "1")
        }

        suspend fun push(data: Changes): Changes {
            val response = client.post("sync/push") {
                authorize()
                syncBody(data)
            }
            response.requireOk()
            return response.readChanges()
        }
    }

    internal suspend fun exchange(data: Changes, owner: SessionIdentity): Changes = client.post("sync") {
        attributes.put(SessionOwner, owner)
        syncBody(data)
    }.readChanges()

    // During activation the bearer belongs to the newly authenticated user; SessionManager is still locked.
    internal suspend fun initial(data: Changes, token: String): Changes {
        val response = startup.post("sync") {
            bearerAuth(token)
            syncBody(data)
        }
        response.requireOk()
        return response.readChanges()
    }

    private companion object {
        const val STARTER_HEADER = "X-FinDetect-Starter-Achievements"

        fun HttpRequestBuilder.starterHeader(includeHistory: Boolean) {
            header(STARTER_HEADER, if (includeHistory) "full" else "delta")
        }

        fun HttpRequestBuilder.syncBody(data: Changes) {
            starterHeader(data.includeStarterHistory)
            contentType(ContentType.Application.Json)
            setBody(data)
        }

        suspend fun HttpResponse.requireOk() {
            if (status != HttpStatusCode.OK) {
                bodyAsChannel().cancel()
                throw ApiStatusException(status.value)
            }
        }

        suspend fun HttpResponse.readChanges(): Changes =
            body<Changes>().copy(supportsStarterAchievements = headers[STARTER_HEADER] == "1")
    }
}
