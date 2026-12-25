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
    object NoAccount : ApiError("noAccount")
    /** A wrong PIN. [waitSeconds] is how long to wait before the next try (0 for none). */
    class BadPin(val waitSeconds: Long) : ApiError("badPin")
    class PinLocked(val waitSeconds: Long) : ApiError("pinLocked")
    object PinFormat : ApiError("pinFormat")
    class Http(val status: Int) : ApiError("http$status")
}

@Serializable private data class StatusResponse(val app: String? = null, val serverVersion: String? = null)
@Serializable private data class LoginUser(
    val id: String, val username: String, val accessToken: String? = null, val refreshToken: String? = null,
)
@Serializable private data class LoginResponse(val user: LoginUser? = null)
@Serializable private data class LoginBody(val username: String, val password: String)

/** What launching the app should do. */
sealed class Restore {
    object NoAccount : Restore()
    object ChooseUser : Restore()
    class Locked(val account: Account) : Restore()
    class Opened(val account: Account) : Restore()
}

/** A saved user as the users screen shows them. Nothing secret. */
data class SavedUser(val account: Account, val hasPin: Boolean, val current: Boolean)

/**
 * The only code that talks to the server. Requests that touch tokens run one at a time, so two
 * requests can never refresh the rotating refresh token at once.
 */
class AbsClient(
    private val store: AccountStore,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build(),
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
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

    /** At launch: resume the last user, unless they are PIN protected or nobody is chosen. */
    suspend fun restore(): Restore {
        val data = store.load()
        if (data.accounts.isEmpty()) return Restore.NoAccount
        val last = data.accounts.firstOrNull { it.id == data.lastId } ?: return Restore.ChooseUser
        // nothing of a protected user is loaded until activate() has checked the PIN
        if (Pins.hasPin(last)) return Restore.Locked(last)
        return Restore.Opened(activate(last.id, ""))
    }

    fun listUsers(): List<SavedUser> =
        store.load().accounts.map { SavedUser(it, Pins.hasPin(it), it.id == account?.id) }

    /**
     * Make a saved account the current one, after checking its PIN. On failure the previous
     * account stays current. An [ApiError.Expired] means the user must sign in again.
     */
    suspend fun activate(id: String, pin: String): Account = lock.withLock {
        checkPinLocked(id, pin)
        val saved = store.load().accounts.firstOrNull { it.id == id } ?: throw ApiError.NoAccount
        val previous = Triple(account, baseUrl, accessToken)
        account = saved; accessToken = ""
        try {
            if (saved.refreshToken.isEmpty()) throw ApiError.Expired
            baseUrl = chooseServer(saved.localUrl, saved.remoteUrl)
            refresh()
            store.save(store.load().copy(lastId = id))
            account!!
        } catch (e: ApiError) {
            account = previous.first; baseUrl = previous.second; accessToken = previous.third
            store.load().let { d -> store.save(d.copy(lastId = previous.first?.id ?: "")) }
            throw e
        }
    }

    /** Check a saved user's PIN, recording a failure (and a wait after several in a row). */
    suspend fun checkPin(id: String, pin: String) = lock.withLock { checkPinLocked(id, pin) }

    private fun checkPinLocked(id: String, pin: String) {
        val saved = store.load().accounts.firstOrNull { it.id == id } ?: throw ApiError.NoAccount
        val result = Pins.check(saved, pin, clock())
        saveAccount(result.account)
        if (!result.ok) {
            throw if (result.error == Pins.Error.Locked) ApiError.PinLocked(result.waitSeconds)
            else ApiError.BadPin(result.waitSeconds)
        }
    }

    /** Changing an existing PIN needs the current one. */
    suspend fun setPin(currentPin: String, newPin: String) = lock.withLock {
        val current = account ?: throw ApiError.NoAccount
        if (!Pins.isValid(newPin)) throw ApiError.PinFormat
        checkPinLocked(current.id, currentPin)
        saveAccount(Pins.withPin(store.load().accounts.first { it.id == current.id }, newPin))
    }

    suspend fun removePin(currentPin: String) = lock.withLock {
        val current = account ?: throw ApiError.NoAccount
        checkPinLocked(current.id, currentPin)
        saveAccount(Pins.withoutPin(store.load().accounts.first { it.id == current.id }))
    }

    suspend fun setAvatar(number: Int) = lock.withLock {
        val current = account ?: throw ApiError.NoAccount
        saveAccount(store.load().accounts.first { it.id == current.id }.copy(avatar = number))
    }

    /** Change something about the current user (library choice, settings) and save it. */
    suspend fun updateAccount(change: (Account) -> Account) = lock.withLock {
        val current = account ?: throw ApiError.NoAccount
        saveAccount(change(store.load().accounts.first { it.id == current.id }))
    }

    /** Forget a saved user. Nothing is deleted on the server, and the session of anyone but the current user is left to expire. */
    suspend fun removeUser(id: String) = lock.withLock {
        val saved = store.load().accounts.firstOrNull { it.id == id } ?: return@withLock
        if (account?.id == id) {
            if (baseUrl.isNotEmpty() && saved.refreshToken.isNotEmpty()) {
                runCatching { call("POST", "$baseUrl/logout", mapOf("x-refresh-token" to saved.refreshToken), "", 8) }
            }
            account = null; accessToken = ""; baseUrl = ""
        }
        store.save(store.load().remove(id))
    }

    /** Save one account's changes without changing which account is the last used. */
    private fun saveAccount(updated: Account) {
        val data = store.load()
        store.save(data.copy(accounts = data.accounts.map { if (it.id == updated.id) updated else it }))
        if (account?.id == updated.id) account = updated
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
    suspend fun send(method: String, path: String, body: String): JsonElement? = request(method, path, body)

    /** Identifies this install to the server's session list. Set by the app; a fixed value in tests. */
    var deviceId: String = "homeshelf-android"
    var appVersion: String = "0"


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
