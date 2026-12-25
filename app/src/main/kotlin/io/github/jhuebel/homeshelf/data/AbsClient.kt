package io.github.jhuebel.homeshelf.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Why a request failed. [Expired] means the refresh token is dead and the user must sign in again. */
sealed class ApiError(message: String) : Exception(message) {
    object Unreachable : ApiError("unreachable")
    object NotAudiobookshelf : ApiError("notAudiobookshelf")
    object ServerTooOld : ApiError("serverTooOld")
    object BadCredentials : ApiError("badCredentials")
    object RateLimited : ApiError("rateLimited")
    object Expired : ApiError("expired")
    object NoAddress : ApiError("noAddress")
    object BadResponse : ApiError("badResponse")
    class Http(val status: Int) : ApiError("http$status")
}

@Serializable private data class StatusResponse(val app: String? = null, val serverVersion: String? = null)
@Serializable private data class LoginUser(
    val id: String, val username: String, val accessToken: String? = null, val refreshToken: String? = null,
)
@Serializable private data class LoginResponse(val user: LoginUser? = null)
@Serializable private data class LoginBody(val username: String, val password: String)

/**
 * The only code that talks to the server. Requests that touch tokens run one at a time, so two
 * requests can never refresh the rotating refresh token at once.
 */
class AbsClient(
    private val store: AccountStore,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build(),
) {
    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val lock = Mutex()
    var account: Account? = null
        private set
    var baseUrl: String = ""
        private set
    private var accessToken: String = ""

    private class Reply(val status: Int, val body: String)

    suspend fun signIn(localInput: String, remoteInput: String, username: String, password: String): Account {
        val local = Urls.normalize(localInput, "http")
        val remote = Urls.normalize(remoteInput, "https")
        if (local.isEmpty() && remote.isEmpty()) throw ApiError.NoAddress
        return lock.withLock {
            val server = chooseServer(local, remote)
            val body = json.encodeToString(LoginBody.serializer(), LoginBody(username, password))
            val res = call("POST", "$server/login", mapOf("x-return-tokens" to "true"), body, 20)
            when (res.status) {
                401 -> throw ApiError.BadCredentials
                429 -> throw ApiError.RateLimited
                200 -> {}
                else -> throw errorFor(res.status)
            }
            val user = runCatching { json.decodeFromString(LoginResponse.serializer(), res.body).user }.getOrNull()
            if (user?.refreshToken == null || user.accessToken == null) throw ApiError.BadResponse
            val id = Account.makeId(user.id, local, remote)
            val data = store.load()
            val existing = data.accounts.firstOrNull { it.id == id }
            val saved = (existing ?: Account(id, user.id, user.username, local, remote, user.refreshToken))
                .copy(username = user.username, refreshToken = user.refreshToken)
            store.save(data.upsert(saved))
            account = saved; baseUrl = server; accessToken = user.accessToken
            saved
        }
    }

    /** Make a saved account the current one and open a session with its refresh token. */
    suspend fun activate(id: String) = lock.withLock {
        val saved = store.load().accounts.firstOrNull { it.id == id } ?: throw ApiError.Expired
        if (saved.refreshToken.isEmpty()) throw ApiError.Expired
        account = saved; accessToken = ""
        baseUrl = chooseServer(saved.localUrl, saved.remoteUrl)
        store.save(store.load().copy(lastId = id))
        refresh()
    }

    suspend fun signOut() = lock.withLock {
        val current = account ?: return@withLock
        if (baseUrl.isNotEmpty() && current.refreshToken.isNotEmpty()) {
            runCatching { call("POST", "$baseUrl/logout", mapOf("x-refresh-token" to current.refreshToken), "", 8) }
        }
        store.save(store.load().remove(current.id))
        account = null; accessToken = ""; baseUrl = ""
    }

    suspend fun get(path: String): JsonElement? = request("GET", path, null)
    suspend fun post(path: String, body: String): JsonElement? = request("POST", path, body)
    suspend fun delete(path: String): JsonElement? = request("DELETE", path, null)

    /** The access token, for URLs the player fetches itself (covers, audio). */
    fun token(): String = accessToken

    private suspend fun request(method: String, path: String, body: String?): JsonElement? = lock.withLock {
        authorized(method, path, body, retried = false)
    }

    private suspend fun authorized(method: String, path: String, body: String?, retried: Boolean): JsonElement? {
        val current = account ?: throw ApiError.Expired
        val res = call(method, baseUrl + path, mapOf("Authorization" to "Bearer $accessToken"), body ?: "", 20)
        if (res.status == 401 && !retried) {
            refresh()
            return authorized(method, path, body, true)
        }
        // the network may have changed (home vs away): find a working address, and repeat only safe requests
        if (res.status <= 0) {
            val server = runCatching { chooseServer(current.localUrl, current.remoteUrl) }.getOrNull()
            if (server != null) baseUrl = server
            if (method == "GET" && !retried && server != null) return authorized(method, path, body, true)
        }
        if (res.status !in 200..299) throw errorFor(res.status)
        val first = res.body.firstOrNull()
        return if (first == '{' || first == '[') json.parseToJsonElement(res.body) else null
    }

    private suspend fun refresh() {
        val current = account ?: throw ApiError.Expired
        val res = call("POST", "$baseUrl/auth/refresh", mapOf("x-refresh-token" to current.refreshToken), "", 20)
        if (res.status == 401) {
            store.load().let { d -> store.save(d.copy(accounts = d.accounts.map { if (it.id == current.id) it.copy(refreshToken = "") else it })) }
            account = current.copy(refreshToken = ""); accessToken = ""
            throw ApiError.Expired
        }
        // keep the token on network or server errors; only a 401 means it is dead
        if (res.status != 200) throw errorFor(res.status)
        val user = runCatching { json.decodeFromString(LoginResponse.serializer(), res.body).user }.getOrNull()
        if (user?.refreshToken == null || user.accessToken == null) throw ApiError.BadResponse
        // the refresh token rotates: save the new one before doing anything else
        val updated = current.copy(refreshToken = user.refreshToken)
        store.save(store.load().upsert(updated))
        account = updated; accessToken = user.accessToken
    }

    /** Prefer the local address; fall back to the remote one. */
    private suspend fun chooseServer(local: String, remote: String): String {
        var last: ApiError = ApiError.Unreachable
        for ((url, timeout) in listOf(local to 3L, remote to 12L)) {
            if (url.isEmpty()) continue
            val res = call("GET", "$url/status", emptyMap(), null, timeout)
            if (res.status != 200) continue
            val status = runCatching { json.decodeFromString(StatusResponse.serializer(), res.body) }.getOrNull()
            last = when {
                status?.app != "audiobookshelf" -> ApiError.NotAudiobookshelf
                status.serverVersion == null || !Urls.versionAtLeast(status.serverVersion, MIN_SERVER) -> ApiError.ServerTooOld
                else -> return url
            }
        }
        throw last
    }

    private fun errorFor(status: Int): ApiError = if (status <= 0) ApiError.Unreachable else ApiError.Http(status)

    /** Status 0 means no HTTP response arrived. Never log headers or bodies: they hold tokens. */
    private suspend fun call(method: String, url: String, headers: Map<String, String>, body: String?, timeoutSeconds: Long): Reply =
        withContext(Dispatchers.IO) {
            try {
                val builder = Request.Builder().url(url)
                headers.forEach { (k, v) -> builder.header(k, v) }
                builder.method(method, if (method == "GET") null else (body ?: "").toRequestBody("application/json".toMediaType()))
                val client = http.newBuilder().callTimeout(timeoutSeconds, TimeUnit.SECONDS).build()
                client.newCall(builder.build()).execute().use { Reply(it.code, it.body?.string().orEmpty()) }
            } catch (e: IOException) {
                Reply(0, "")
            } catch (e: IllegalArgumentException) {
                Reply(0, "") // a malformed address
            }
        }

    companion object { const val MIN_SERVER = "2.26.0" }
}
