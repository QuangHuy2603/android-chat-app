package vn.edu.hcmute.androidchat.feature.auth

import org.junit.Test
import org.junit.Assert.*
import vn.edu.hcmute.androidchat.feature.auth.model.*
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.*
import vn.edu.hcmute.androidchat.feature.chat.ui.accountHeaderName

class Ui05IdentityTest {
    @Test fun headerUsesProfileThenUsernameThenNeutralPlaceholder() {
        assertEquals("Tên mới", accountHeaderName("  Tên mới  ", "user", "Account"))
        assertEquals("user", accountHeaderName("  ", " user ", "Account"))
        assertEquals("Account", accountHeaderName(null, null, "Account"))
    }
    @Test fun lateProfileDoesNotOverwriteAnotherAccountOrNewSession() {
        val a = User(17,null,"demo01","Old name")
        val b = User(18,null,"demo02","Current name")
        val state = AuthUiState(authenticatedUser = AuthResult(b,"b"), isLoading = true)
        assertSame(state,profileResponseForSession(state,"a",a))
        assertSame(state,profileResponseForSession(state,"b",a))
        val reLogin = state.copy(authenticatedUser = AuthResult(a,"new-a"))
        assertSame(reLogin,profileResponseForSession(reLogin,"old-a",a.copy(displayName="Late")))
        val loggedOut = AuthUiState()
        assertSame(loggedOut,profileResponseForSession(loggedOut,"old-a",a))
    }
    @Test fun successfulCurrentProfileUpdatesAuthenticatedNameImmediately() {
        val a = User(17,null,"demo01","Old")
        val state = AuthUiState(authenticatedUser = AuthResult(a,"a"), isLoading = true)
        val updated = profileResponseForSession(state,"a",a.copy(displayName="New"))
        assertEquals("New",updated.authenticatedUser?.user?.displayName)
        assertEquals("New",updated.profileDisplayName)
        assertFalse(updated.isLoading)
    }
}
