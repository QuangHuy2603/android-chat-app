package vn.edu.hcmute.androidchat.feature.chat

import java.net.ConnectException
import java.net.SocketTimeoutException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test
import vn.edu.hcmute.androidchat.core.ui.UserErrors
import vn.edu.hcmute.androidchat.feature.chat.data.ChatHttpException

class UserErrorsTest {
    @Test fun friendsOnlyCallDenialMapsToLocalizedHint() {
        assertEquals("error_not_friends",UserErrors.report("test","Call",IllegalStateException("NOT_FRIENDS")))
        assertEquals("error_not_friends",UserErrors.event("test","NOT_FRIENDS"))
    }

    @Test fun technicalDetailsNeverBecomeUiMessagesAndHttpIsNotMisclassifiedAsNetwork() {
        assertEquals("error_network", UserErrors.report("test","load",ConnectException("Failed to connect to /127.0.0.1:18080")))
        assertEquals("error_network", UserErrors.report("test","search",SocketTimeoutException("secret timeout")))
        assertEquals("error_session", UserErrors.report("test","load",ChatHttpException(401,"private server text")))
        assertEquals("error_forbidden", UserErrors.report("test","load",ChatHttpException(403,"private server text")))
        assertEquals("error_action", UserErrors.report("test","pin",IllegalStateException("raw native error")))
        assertEquals("error_call", UserErrors.report("test","Call negotiation",IllegalStateException("sdp details")))
    }
    @Test fun authRetryAndExpiredSessionRemainDistinct() {
        assertEquals("error_session_retrying",UserErrors.event("test","WS_AUTH_RETRYING"))
        assertEquals("error_session",UserErrors.event("test","WS_AUTH_TOKEN_UNAVAILABLE"))
    }
    @Test(expected=CancellationException::class) fun cancellationIsNotAnErrorMessage() {
        UserErrors.report("test","load",CancellationException())
    }
}
