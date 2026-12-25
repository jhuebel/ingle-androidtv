package io.github.jhuebel.homeshelf.data

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AbsClientTest {
    private lateinit var server: MockWebServer
    private lateinit var store: MemoryAccountStore
    private lateinit var client: AbsClient
    private lateinit var base: String

    private fun status(version: String = "2.38.0", app: String = "audiobookshelf") =
        MockResponse().setBody("""{"app":"$app","serverVersion":"$version"}""")
    private fun login(access: String, refresh: String) =
        MockResponse().setBody("""{"user":{"id":"u1","username":"ann","accessToken":"$access","refreshToken":"$refresh"}}""")

    @Before fun setUp() {
        server = MockWebServer().also { it.start() }
        base = server.url("/").toString().trimEnd('/')
        store = MemoryAccountStore()
        client = AbsClient(store)
    }

    @After fun tearDown() = server.shutdown()

    @Test fun signInSavesAccountWithRefreshTokenOnly() = runBlocking {
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        val account = client.signIn(base, "", "ann", "secret")
        assertEquals("r1", account.refreshToken)
        assertEquals(account, store.load().accounts.single())
        assertFalse(store.load().toString().contains("secret"))
        assertEquals("/status", server.takeRequest().path)
        val loginRequest = server.takeRequest()
        assertEquals("true", loginRequest.getHeader("x-return-tokens"))
    }

    @Test fun rejectsOldServersAndOtherApps() = runBlocking {
        server.enqueue(status("2.25.0"))
        try { client.signIn(base, "", "ann", "x"); fail() } catch (e: ApiError) { assertSame(ApiError.ServerTooOld, e) }
        server.enqueue(status(app = "plex"))
        try { client.signIn(base, "", "ann", "x"); fail() } catch (e: ApiError) { assertSame(ApiError.NotAudiobookshelf, e) }
    }

    @Test fun badPasswordIsReported() = runBlocking {
        server.enqueue(status()); server.enqueue(MockResponse().setResponseCode(401))
        try { client.signIn(base, "", "ann", "x"); fail() } catch (e: ApiError) { assertSame(ApiError.BadCredentials, e) }
    }

    @Test fun expiredAccessTokenRefreshesOnceAndRotatesTheRefreshToken() = runBlocking {
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        client.signIn(base, "", "ann", "pw")
        server.takeRequest(); server.takeRequest()
        server.enqueue(MockResponse().setResponseCode(401))
        server.enqueue(login("a2", "r2"))
        server.enqueue(MockResponse().setBody("""{"ok":true}"""))
        val result = client.get("/api/libraries")
        assertNotNull(result)
        assertEquals("Bearer a1", server.takeRequest().getHeader("Authorization"))
        val refresh = server.takeRequest()
        assertEquals("/auth/refresh", refresh.path)
        assertEquals("r1", refresh.getHeader("x-refresh-token"))
        assertEquals("Bearer a2", server.takeRequest().getHeader("Authorization"))
        assertEquals("r2", store.load().accounts.single().refreshToken)
    }

    @Test fun deadRefreshTokenClearsItAndReportsExpired() = runBlocking {
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        client.signIn(base, "", "ann", "pw")
        server.enqueue(MockResponse().setResponseCode(401)); server.enqueue(MockResponse().setResponseCode(401))
        try { client.get("/api/libraries"); fail() } catch (e: ApiError) { assertSame(ApiError.Expired, e) }
        assertEquals("", store.load().accounts.single().refreshToken)
    }
}
