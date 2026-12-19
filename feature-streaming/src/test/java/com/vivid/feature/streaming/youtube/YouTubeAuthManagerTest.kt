package com.vivid.feature.streaming.youtube

import android.content.Intent
import android.content.IntentSender
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.vivid.feature.chat.twitch.AesGcmTokenCipher
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import javax.crypto.KeyGenerator

class YouTubeAuthManagerTest {

    @TempDir
    lateinit var tempDir: File

    private class InMemoryTokenStore : YouTubeTokenStore {
        private val flow = MutableStateFlow<YouTubeAuthSession?>(null)
        override val session: Flow<YouTubeAuthSession?> = flow
        override suspend fun read(): YouTubeAuthSession? = flow.value
        override suspend fun save(session: YouTubeAuthSession) {
            flow.value = session
        }

        override suspend fun updateToken(accessToken: String, expiresAtEpochMs: Long) {
            flow.value = flow.value?.copy(accessToken = accessToken, expiresAtEpochMs = expiresAtEpochMs)
        }

        override suspend fun selectChannel(channelId: String) {
            val current = flow.value ?: return
            if (current.channels.any { it.id == channelId }) {
                flow.value = current.copy(selectedChannelId = channelId)
            }
        }

        override suspend fun clear() {
            flow.value = null
        }
    }

    @Test
    fun `connect loads channels, allows selecting channel, and disconnect revokes and clears store`() = runTest {
        val channels = listOf(
            YouTubeChannelInfo(id = "UC_MAIN", title = "Matchday Main", thumbnailUrl = "https://example.com/a.jpg"),
            YouTubeChannelInfo(id = "UC_ACADEMY", title = "Academy U19"),
        )
        val authClient = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.Authorized("tok-1", expiresAtEpochMs = 999_999_999L)
        }
        val api = mockk<YouTubeLiveApi> {
            coEvery { getMyChannels("tok-1") } returns YouTubeApiResult.Success(channels)
        }
        val store = InMemoryTokenStore()
        val manager = YouTubeAuthManager(authClient, store, api).apply { timeSourceMs = { 1_000L } }

        manager.connect()
        assertTrue(manager.state.value.isConnected)
        assertEquals("UC_MAIN", manager.state.value.session?.selectedChannel?.id)

        manager.selectChannel("UC_ACADEMY")
        assertEquals("UC_ACADEMY", manager.state.value.session?.selectedChannel?.id)
        assertEquals("UC_ACADEMY", store.read()?.selectedChannelId)

        manager.disconnect()
        assertFalse(manager.state.value.isConnected)
        assertNull(store.read())
        coVerify { authClient.revokeAccess("tok-1") }
    }

    @Test
    fun `consent resolution flow completes authorization and loads channel`() = runTest {
        val sender = mockk<IntentSender>(relaxed = true)
        val authClient = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.NeedsUserConsent(sender)
            coEvery { handleConsentResult(any()) } returns YouTubeAuthOutcome.Authorized("tok-consent", 999_999L)
        }
        val api = mockk<YouTubeLiveApi> {
            coEvery { getMyChannels("tok-consent") } returns YouTubeApiResult.Success(
                listOf(YouTubeChannelInfo(id = "UC_CONSENT", title = "Sports Club")),
            )
        }
        val store = InMemoryTokenStore()
        val manager = YouTubeAuthManager(authClient, store, api).apply { timeSourceMs = { 1_000L } }

        manager.connect()
        assertEquals(sender, manager.state.value.pendingConsentIntent)
        assertFalse(manager.state.value.isConnected)

        manager.onConsentResult(resultOk = true, data = Intent())
        assertTrue(manager.state.value.isConnected)
        assertEquals("UC_CONSENT", manager.state.value.session?.selectedChannel?.id)
        assertNull(manager.state.value.pendingConsentIntent)
    }

    @Test
    fun `empty channel list produces NoYouTubeChannel error`() = runTest {
        val authClient = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.Authorized("tok-empty", 999_999L)
        }
        val api = mockk<YouTubeLiveApi> {
            coEvery { getMyChannels("tok-empty") } returns YouTubeApiResult.Success(emptyList())
        }
        val manager = YouTubeAuthManager(authClient, InMemoryTokenStore(), api)

        manager.connect()
        assertFalse(manager.state.value.isConnected)
        assertEquals(YouTubeError.NoYouTubeChannel, manager.state.value.error)
    }

    @Test
    fun `withValidToken refreshes expired token and retries once after HTTP 401`() = runTest {
        val store = InMemoryTokenStore().apply {
            save(
                YouTubeAuthSession(
                    accessToken = "stale-tok",
                    expiresAtEpochMs = 500L, // expired relative to timeSourceMs=10_000
                    channels = listOf(YouTubeChannelInfo("UC_1", "Club TV")),
                ),
            )
        }
        val authClient = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returnsMany listOf(
                YouTubeAuthOutcome.Authorized("refreshed-tok-1", 500_000L),
                YouTubeAuthOutcome.Authorized("refreshed-tok-2", 900_000L),
            )
        }
        val api = mockk<YouTubeLiveApi>()
        val manager = YouTubeAuthManager(authClient, store, api).apply { timeSourceMs = { 10_000L } }
        manager.restoreSession()

        val usedTokens = mutableListOf<String>()
        val res = manager.withValidToken { token ->
            usedTokens.add(token)
            if (token == "refreshed-tok-1") {
                YouTubeApiResult.Failure(YouTubeError.TokenExpired)
            } else {
                YouTubeApiResult.Success("ok-after-retry")
            }
        }

        assertEquals(listOf("refreshed-tok-1", "refreshed-tok-2"), usedTokens)
        assertEquals(YouTubeApiResult.Success("ok-after-retry"), res)
        assertEquals("refreshed-tok-2", store.read()?.accessToken)
        coVerify(exactly = 1) { authClient.clearCachedToken("refreshed-tok-1") }
    }

    @Test
    fun `DataStoreYouTubeTokenStore encrypts stored token with AES-GCM cipher`() = runTest {
        val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
        val cipher = AesGcmTokenCipher(keyGen.generateKey())
        val dsFile = File(tempDir, "yt_auth_test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = backgroundScope) { dsFile }
        val tokenStore = DataStoreYouTubeTokenStore(dataStore, cipher)

        val secretToken = "ya29.super_secret_access_token_xyz"
        tokenStore.save(
            YouTubeAuthSession(
                accessToken = secretToken,
                expiresAtEpochMs = 123_456_789L,
                channels = listOf(YouTubeChannelInfo("UC_99", "Encrypted FC")),
            ),
        )

        val rawPrefs = dataStore.data.first()
        val storedString = rawPrefs.asMap().values.joinToString()
        assertFalse(storedString.contains(secretToken))
        assertFalse(tokenStore.read().toString().contains(secretToken))

        val loaded = tokenStore.read()
        assertEquals(secretToken, loaded?.accessToken)
        assertEquals("UC_99", loaded?.selectedChannel?.id)

        tokenStore.clear()
        assertNull(tokenStore.read())
    }

    @Test
    fun `two-step account picker then consent PendingIntent completes only after channels list succeeds`() = runTest {
        val pickerIntent = mockk<IntentSender>(relaxed = true)
        val consentIntent = mockk<IntentSender>(relaxed = true)
        val authClient = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.NeedsUserConsent(pickerIntent)
            coEvery { handleConsentResult(any()) } returnsMany listOf(
                YouTubeAuthOutcome.NeedsUserConsent(consentIntent),
                YouTubeAuthOutcome.Authorized("tok-final", 999_999L, accountEmail = "coach@example.com"),
            )
        }
        val api = mockk<YouTubeLiveApi> {
            coEvery { getMyChannels("tok-final") } returns YouTubeApiResult.Success(
                listOf(YouTubeChannelInfo(id = "UC_CLUB", title = "Seddouk Sports", thumbnailUrl = "https://yt3.ggpht.com/ch.jpg")),
            )
        }
        val store = InMemoryTokenStore()
        val manager = YouTubeAuthManager(authClient, store, api).apply { timeSourceMs = { 1_000L } }

        manager.connect()
        assertEquals(YouTubeAuthPhase.AWAITING_CONSENT, manager.state.value.phase)
        assertEquals(pickerIntent, manager.state.value.pendingConsentIntent)
        assertFalse(manager.state.value.isConnected)

        // Step 1: account picker returns second PendingIntent for scope consent
        manager.onConsentResult(resultOk = true, data = Intent())
        assertEquals(YouTubeAuthPhase.AWAITING_CONSENT, manager.state.value.phase)
        assertEquals(consentIntent, manager.state.value.pendingConsentIntent)
        assertFalse(manager.state.value.isConnected)

        // Step 2: consent succeeds -> channels.list verified -> CONNECTED + persisted
        manager.onConsentResult(resultOk = true, data = Intent())
        assertEquals(YouTubeAuthPhase.CONNECTED, manager.state.value.phase)
        assertTrue(manager.state.value.isConnected)
        assertEquals("Seddouk Sports", manager.state.value.session?.selectedChannel?.title)
        assertEquals("coach@example.com", store.read()?.accountEmail)
    }

    @Test
    fun `missing authorization result with resultOk true sets AUTHORIZATION_FAILED`() = runTest {
        val authClient = mockk<YouTubeAuthClient>(relaxed = true)
        val api = mockk<YouTubeLiveApi>()
        val manager = YouTubeAuthManager(authClient, InMemoryTokenStore(), api)

        manager.onConsentResult(resultOk = true, data = null)
        assertEquals(YouTubeAuthPhase.AUTHORIZATION_FAILED, manager.state.value.phase)
        assertFalse(manager.state.value.isConnected)
        assertTrue(manager.state.value.error is YouTubeError.AuthorizationFailed)
    }

    @Test
    fun `channels list HTTP 401 and 403 prevent Connected and preserve exact error phase`() = runTest {
        val authClient401 = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.Authorized("tok-401", 999_999L)
        }
        val api401 = mockk<YouTubeLiveApi> {
            coEvery { getMyChannels("tok-401") } returns YouTubeApiResult.Failure(YouTubeError.TokenExpired)
        }
        val store401 = InMemoryTokenStore()
        val mgr401 = YouTubeAuthManager(authClient401, store401, api401)
        mgr401.connect()
        assertEquals(YouTubeAuthPhase.TOKEN_EXPIRED, mgr401.state.value.phase)
        assertFalse(mgr401.state.value.isConnected)
        assertNull(store401.read())
        coVerify(exactly = 1) { authClient401.clearCachedToken("tok-401") }

        val authClient403 = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.Authorized("tok-403", 999_999L)
        }
        val api403 = mockk<YouTubeLiveApi> {
            coEvery { getMyChannels("tok-403") } returns YouTubeApiResult.Failure(
                YouTubeError.AuthorizationFailed("YouTube Data API v3 is not enabled.", statusCode = 403),
            )
        }
        val store403 = InMemoryTokenStore()
        val mgr403 = YouTubeAuthManager(authClient403, store403, api403)
        mgr403.connect()
        assertEquals(YouTubeAuthPhase.AUTHORIZATION_FAILED, mgr403.state.value.phase)
        assertFalse(mgr403.state.value.isConnected)
        assertNull(store403.read())
        assertEquals(
            "YouTube Data API v3 is not enabled.",
            (mgr403.state.value.error as YouTubeError.AuthorizationFailed).reason,
        )
    }

    @Test
    fun `restoreSession restores valid session as CONNECTED and expired session as TOKEN_EXPIRED`() = runTest {
        val store = InMemoryTokenStore()
        store.save(
            YouTubeAuthSession(
                accessToken = "valid-tok",
                expiresAtEpochMs = 500_000L,
                channels = listOf(YouTubeChannelInfo("UC_RESTORE", "Restored TV")),
            ),
        )
        val authClient = mockk<YouTubeAuthClient>(relaxed = true)
        val api = mockk<YouTubeLiveApi>()

        val validManager = YouTubeAuthManager(authClient, store, api).apply { timeSourceMs = { 10_000L } }
        validManager.restoreSession()
        assertEquals(YouTubeAuthPhase.CONNECTED, validManager.state.value.phase)
        assertTrue(validManager.state.value.isConnected)
        assertEquals("Restored TV", validManager.state.value.session?.selectedChannel?.title)

        val expiredManager = YouTubeAuthManager(authClient, store, api).apply { timeSourceMs = { 600_000L } }
        expiredManager.restoreSession()
        assertEquals(YouTubeAuthPhase.TOKEN_EXPIRED, expiredManager.state.value.phase)
        assertFalse(expiredManager.state.value.isConnected)
        assertEquals(YouTubeError.TokenExpired, expiredManager.state.value.error)
    }

    @Test
    fun `token retrieval failure sets AUTHORIZATION_FAILED with exact message`() = runTest {
        val authClient = mockk<YouTubeAuthClient>(relaxed = true) {
            coEvery { authorize() } returns YouTubeAuthOutcome.Failed(
                YouTubeError.AuthorizationFailed("Google OAuth configuration error (code 10 / DEVELOPER_ERROR).", 10),
            )
        }
        val manager = YouTubeAuthManager(authClient, InMemoryTokenStore(), mockk())

        manager.connect()
        assertEquals(YouTubeAuthPhase.AUTHORIZATION_FAILED, manager.state.value.phase)
        assertFalse(manager.state.value.isConnected)
        assertEquals(
            "Google OAuth configuration error (code 10 / DEVELOPER_ERROR).",
            (manager.state.value.error as YouTubeError.AuthorizationFailed).reason,
        )
    }
}
