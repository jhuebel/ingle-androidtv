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
    private var now = 1_000_000L

    private fun status(version: String = "2.38.0", app: String = "audiobookshelf") =
        MockResponse().setBody("""{"app":"$app","serverVersion":"$version"}""")
    private fun login(access: String, refresh: String) =
        MockResponse().setBody("""{"user":{"id":"u1","username":"ann","accessToken":"$access","refreshToken":"$refresh"}}""")

    @Before fun setUp() {
        server = MockWebServer().also { it.start() }
        base = server.url("/").toString().trimEnd('/')
        store = MemoryAccountStore()
        client = AbsClient(store, clock = { now })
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

    private fun signedInTwice() = runBlocking {
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        client.signIn(base, "", "ann", "pw")
        val first = store.load().accounts.single()
        client.setPin("", "1234")
        first.id
    }

    @Test fun restoreOpensTheLastUserWithoutAPin() = runBlocking {
        assertTrue(client.restore() is Restore.NoAccount)
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        val account = client.signIn(base, "", "ann", "pw")
        val fresh = AbsClient(store, clock = { now })
        server.enqueue(status()); server.enqueue(login("a2", "r2"))
        val restored = fresh.restore()
        assertTrue(restored is Restore.Opened)
        assertEquals("r2", store.load().accounts.single().refreshToken)
        assertEquals(account.id, fresh.account?.id)
    }

    @Test fun restoreWaitsForThePinOfAProtectedUser() = runBlocking {
        signedInTwice()
        val fresh = AbsClient(store, clock = { now })
        val requestsBefore = server.requestCount
        assertTrue(fresh.restore() is Restore.Locked)
        assertEquals(requestsBefore, server.requestCount) // nothing was contacted or loaded
    }

    @Test fun wrongPinsLockTheUserOutForAWhile() = runBlocking {
        val id = signedInTwice()
        val fresh = AbsClient(store, clock = { now })
        repeat(2) { try { fresh.activate(id, "0000"); fail() } catch (e: ApiError.BadPin) { assertEquals(0L, e.waitSeconds) } }
        try { fresh.activate(id, "0000"); fail() } catch (e: ApiError.BadPin) { assertEquals(30L, e.waitSeconds) }
        try { fresh.activate(id, "1234"); fail() } catch (e: ApiError.PinLocked) { assertEquals(30L, e.waitSeconds) }
        now += 31
        server.enqueue(status()); server.enqueue(login("a2", "r2"))
        assertEquals("ann", fresh.activate(id, "1234").username)
    }

    @Test fun failedSwitchKeepsThePreviousUser() = runBlocking {
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        val ann = client.signIn(base, "", "ann", "pw")
        val bob = store.load().let { store.save(it.upsert(ann.copy(id = "b@s", userId = "b", username = "bob", refreshToken = "rb"))); "b@s" }
        store.save(store.load().copy(lastId = ann.id))
        server.enqueue(MockResponse().setResponseCode(500)) // server unreachable-ish: /status fails
        try { client.activate(bob, ""); fail() } catch (e: ApiError) { }
        assertEquals(ann.id, client.account?.id)
        assertEquals(ann.id, store.load().lastId)
    }

    @Test fun changingAPinNeedsTheCurrentOne() = runBlocking {
        signedInTwice()
        try { client.setPin("0000", "5678"); fail() } catch (e: ApiError.BadPin) { }
        try { client.setPin("1234", "56"); fail() } catch (e: ApiError.PinFormat) { }
        client.setPin("1234", "5678")
        client.removePin("5678")
        assertFalse(Pins.hasPin(store.load().accounts.single()))
    }

    @Test fun removingAUserForgetsThemLocally() = runBlocking {
        server.enqueue(status()); server.enqueue(login("a1", "r1"))
        val ann = client.signIn(base, "", "ann", "pw")
        server.enqueue(MockResponse().setResponseCode(200)) // logout
        client.removeUser(ann.id)
        assertTrue(store.load().accounts.isEmpty())
        assertNull(client.account)
        assertEquals("/logout", server.takeRequest().also { server.takeRequest() }.let { server.takeRequest().path })
    }
}
