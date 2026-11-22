package vn.edu.hcmute.androidchat.feature.auth

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.platform.app.InstrumentationRegistry
import android.graphics.Bitmap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.auth.data.*
import vn.edu.hcmute.androidchat.feature.auth.model.AuthCredentials
import vn.edu.hcmute.androidchat.feature.auth.session.AuthSessionManager
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.auth.ui.AuthEntryScreen
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthFormMode
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import java.util.UUID

/** Explicit QA-only UI + HTTP integration. Never reads/writes the installed user's Keystore session. */
class QaAuthRegistrationDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun realQaRegistrationReturnsToLoginBeforeExplicitLogin() {
        val store = QaRegistrationMemoryStore()
        val api = AuthHttpApi(UrlConnectionAuthTransport("http://127.0.0.1:18080", true))
        val manager = AuthSessionManager(store, api)
        val repository = RemoteAuthRepository(api, manager)
        val viewModel = AuthViewModel(repository)
        val name = "qa_ux_" + UUID.randomUUID().toString().take(8)
        val email = "$name@example.invalid"
        val password = UUID.randomUUID().toString() + "Aa1!"
        try {
            rule.setContent { AndroidChatTheme(darkTheme = false, appLanguage = AppLanguage.VIETNAMESE) { AuthEntryScreen(viewModel) } }
            rule.waitUntil(10000) { !viewModel.uiState.value.isRestoringSession }
            capture("auth-login-light.png")
            rule.onNodeWithText("Chưa có tài khoản? Đăng ký").performClick()
            capture("auth-register-light.png")
            rule.onNodeWithText("Tên hiển thị").performTextReplacement("QA Auth UI")
            rule.onNodeWithText("Tên người dùng").performTextReplacement(name)
            rule.onNodeWithText("Email").performTextReplacement(email)
            rule.onNodeWithText("Mật khẩu").performTextReplacement(password)
            rule.onNodeWithText("Đăng ký").performScrollTo().performClick()
            rule.waitUntil(25000) { viewModel.uiState.value.registrationSucceeded || viewModel.uiState.value.errorMessage != null }
            rule.onNodeWithText("Đăng ký thành công. Vui lòng đăng nhập để tiếp tục.").assertIsDisplayed()
            assertEquals(AuthFormMode.LOGIN, viewModel.uiState.value.mode)
            assertNull(viewModel.uiState.value.authenticatedUser)
            assertEquals(email, viewModel.uiState.value.email)
            assertEquals("", viewModel.uiState.value.password)
            assertNull(store.read())
            assertEquals(0, store.writes)
            rule.onNodeWithText("AndroidChat").assertIsDisplayed()
            capture("auth-register-success-login.png")
            rule.onNodeWithText("Mật khẩu").performTextReplacement(password)
            rule.onNodeWithText("Đăng nhập").performScrollTo().performClick()
            rule.waitUntil(20000) { viewModel.uiState.value.authenticatedUser != null || viewModel.uiState.value.errorMessage != null }
            val loggedIn = requireNotNull(viewModel.uiState.value.authenticatedUser)
            assertEquals(name, loggedIn.user.username)
            assertEquals(1, store.writes)
            android.util.Log.i("AuthUxQA", "REAL_REGISTER_MANUAL_LOGIN_PASS userId=${loggedIn.user.id} username=$name noSessionPersistedOnRegister=true")
        } finally {
            runBlocking { if (store.read() != null) assertTrue(manager.logout()) }
        }
    }
    private fun capture(name: String) {
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        java.io.File(instrumentation.targetContext.cacheDir, name).outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }
}

private class QaRegistrationMemoryStore : AuthSessionStore {
    private var value: AuthCredentials? = null
    var writes = 0
    override fun read() = value
    override fun write(credentials: AuthCredentials) { value = credentials; writes++ }
    override fun clear() { value = null }
}
