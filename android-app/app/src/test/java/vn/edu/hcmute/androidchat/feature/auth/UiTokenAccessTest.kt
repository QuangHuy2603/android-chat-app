package vn.edu.hcmute.androidchat.feature.auth

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.AuthNetworkException
import vn.edu.hcmute.androidchat.feature.auth.session.AuthTokenProvider
import vn.edu.hcmute.androidchat.feature.auth.session.accessTokenForUi

class UiTokenAccessTest {
    @Test fun failedOfflineRefreshReturnsControlToUiAndNextActionCanRecover() = runTest {
        var online = false
        val tokens = object : AuthTokenProvider {
            override suspend fun accessToken(): String {
                if (!online) throw AuthNetworkException("offline", IOException("network down"))
                return "renewed"
            }
            override suspend fun refreshAfterUnauthorized(): String? = error("Not called")
        }
        var failures = 0
        assertNull(tokens.accessTokenForUi { failures++ })
        online = true
        assertEquals("renewed", tokens.accessTokenForUi { failures++ })
        assertEquals(1, failures)
    }

    @Test fun cancellationStillCancelsTheOwningUiAction() = runTest {
        val tokens = object : AuthTokenProvider {
            override suspend fun accessToken(): String? = throw CancellationException("screen closed")
            override suspend fun refreshAfterUnauthorized(): String? = error("Not called")
        }
        try {
            tokens.accessTokenForUi { fail("Cancellation is not a network failure") }
            fail("Expected cancellation")
        } catch (_: CancellationException) { }
    }
}
