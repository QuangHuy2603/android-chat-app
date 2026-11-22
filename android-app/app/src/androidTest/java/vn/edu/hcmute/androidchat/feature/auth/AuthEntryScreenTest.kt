package vn.edu.hcmute.androidchat.feature.auth

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import vn.edu.hcmute.androidchat.R
import vn.edu.hcmute.androidchat.feature.auth.data.AuthRepository
import vn.edu.hcmute.androidchat.feature.auth.model.AuthResult
import vn.edu.hcmute.androidchat.feature.auth.model.User
import vn.edu.hcmute.androidchat.feature.auth.ui.AuthEntryScreen
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthFormMode
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import kotlinx.coroutines.Dispatchers

class AuthEntryScreenTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test fun passwordVisibilityPreservesTextFocusAndResetsForNewForm() {
        val vm = AuthViewModel(FakeAuthRepository(), Dispatchers.Unconfined)
        composeRule.setContent { AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) { AuthEntryScreen(vm) } }
        val password = composeRule.onNodeWithText("Mật khẩu")
        password.performClick().performTextReplacement("visibility-fixture")
        val before = password.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange]
        password.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        screenshot("login_password_hidden")
        composeRule.onNodeWithContentDescription("Hiện mật khẩu").performClick()
        password.assertIsFocused()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        password.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("visibility-fixture", layouts.single().layoutInput.text.text)
        assertEquals(before, password.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange])
        assertEquals("visibility-fixture", vm.uiState.value.password)
        composeRule.onNodeWithContentDescription("Ẩn mật khẩu").assertIsDisplayed()
        // Visible evidence contains no plaintext password, even the synthetic value.
        password.performTextReplacement("")
        screenshot("login_password_visible")
        password.performTextReplacement("visibility-fixture")
        composeRule.onNodeWithContentDescription("Ẩn mật khẩu").performClick()
        assertEquals("visibility-fixture", vm.uiState.value.password)
        password.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        layouts.clear()
        password.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("\u2022".repeat("visibility-fixture".length), layouts.single().layoutInput.text.text)
        Espresso.closeSoftKeyboard()
        composeRule.onNodeWithText("Chưa có tài khoản? Đăng ký").performScrollTo().performClick()
        composeRule.onNodeWithText("Mật khẩu").performScrollTo().assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        screenshot("register_password_hidden")
        composeRule.onNodeWithText("Mật khẩu").performTextReplacement("register-fixture")
        composeRule.onNodeWithContentDescription("Hiện mật khẩu").performClick()
        layouts.clear()
        composeRule.onNodeWithText("Mật khẩu").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("register-fixture", layouts.single().layoutInput.text.text)
        composeRule.onNodeWithContentDescription("Ẩn mật khẩu").assertIsDisplayed().performClick()
        assertEquals("register-fixture", vm.uiState.value.password)
        layouts.clear()
        composeRule.onNodeWithText("Mật khẩu").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("\u2022".repeat("register-fixture".length), layouts.single().layoutInput.text.text)
        composeRule.onNodeWithContentDescription("Hiện mật khẩu").performClick()
        Espresso.closeSoftKeyboard()
        composeRule.onNodeWithText("Đã có tài khoản? Đăng nhập").performScrollTo().performClick()
        composeRule.onNodeWithText("Mật khẩu").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        composeRule.onNodeWithContentDescription("Hiện mật khẩu").assertIsDisplayed()
    }

    private fun screenshot(name: String) {
        composeRule.waitForIdle()
        val inst = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val bitmap = requireNotNull(inst.uiAutomation.takeScreenshot())
        java.io.File(inst.targetContext.cacheDir, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }

    @Test fun englishIconActionsHaveAccessibleLabelsAndMinimumTouchTarget() {
        val vm = AuthViewModel(FakeAuthRepository(), Dispatchers.Unconfined)
        composeRule.setContent { AndroidChatTheme(darkTheme = true, appLanguage = AppLanguage.ENGLISH) { AuthEntryScreen(vm) } }
        val icon = composeRule.onNodeWithContentDescription("Show password")
        icon.assertIsDisplayed()
        val bounds = icon.fetchSemanticsNode().boundsInRoot
        val density = composeRule.activity.resources.displayMetrics.density
        assertTrue(bounds.width / density >= 48f); assertTrue(bounds.height / density >= 48f)
        icon.performClick()
        composeRule.onNodeWithContentDescription("Hide password").assertIsDisplayed().performClick()
        icon.assertIsDisplayed()
        composeRule.onAllNodesWithText("Show").assertCountEquals(0)
    }

    @Test fun loginFormDisplaysLocalizedEmailAndPasswordFields() {
        val viewModel = AuthViewModel(FakeAuthRepository(), Dispatchers.Unconfined)
        composeRule.setContent { AndroidChatTheme { AuthEntryScreen(viewModel) } }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.auth_email)).assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.auth_password)).assertIsDisplayed()
    }

    @Test fun textLinksReplaceModeButtonsAndBackReturnsToLogin() {
        val viewModel = AuthViewModel(FakeAuthRepository(), Dispatchers.Unconfined)
        composeRule.setContent { AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) { AuthEntryScreen(viewModel) } }
        composeRule.onAllNodesWithText("Đăng nhập").assertCountEquals(1)
        composeRule.onAllNodesWithText("Đăng ký").assertCountEquals(0)
        composeRule.onNodeWithText("Chưa có tài khoản? Đăng ký").performClick()
        composeRule.onNodeWithText("Tên hiển thị").assertIsDisplayed()
        composeRule.onNodeWithText("Đã có tài khoản? Đăng nhập").performScrollTo().performClick()
        composeRule.onNodeWithText("Đăng nhập vào tài khoản").assertIsDisplayed()
        composeRule.onNodeWithText("Chưa có tài khoản? Đăng ký").performClick()
        composeRule.onNodeWithText("Tên hiển thị").assertIsDisplayed()
        composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.onNodeWithText("Đăng nhập vào tài khoản").assertIsDisplayed()
        assertEquals(AuthFormMode.LOGIN, viewModel.uiState.value.mode)
    }

    @Test fun registerThroughFormReturnsToLoginAndRequiresExplicitSignIn() {
        val repository = FakeAuthRepository()
        val viewModel = AuthViewModel(repository, Dispatchers.Unconfined)
        composeRule.setContent { AndroidChatTheme(appLanguage = AppLanguage.VIETNAMESE) { AuthEntryScreen(viewModel) } }
        composeRule.onNodeWithText("Chưa có tài khoản? Đăng ký").performClick()
        composeRule.onNodeWithText("Tên hiển thị").performTextReplacement("QA UI Test")
        composeRule.onNodeWithText("Tên người dùng").performTextReplacement("qa_ui_test")
        composeRule.onNodeWithText("Email").performTextReplacement("qa-ui@example.invalid")
        composeRule.onNodeWithText("Mật khẩu").performTextReplacement("valid-test-password")
        composeRule.onNodeWithText("Đăng ký").performScrollTo().performClick()
        composeRule.onNodeWithText("Đăng ký thành công. Vui lòng đăng nhập để tiếp tục.").assertIsDisplayed()
        assertNull(viewModel.uiState.value.authenticatedUser)
        assertEquals("", viewModel.uiState.value.password)
        assertEquals("qa-ui@example.invalid", viewModel.uiState.value.email)
        assertEquals(0, repository.loginCalls)
        composeRule.onNodeWithText("Mật khẩu").performTextReplacement("valid-test-password")
        composeRule.onNodeWithText("Đăng nhập").performScrollTo().performClick()
        assertEquals(1, repository.loginCalls)
        assertNotNull(viewModel.uiState.value.authenticatedUser)
    }

    @Test fun darkRegisterWithKeyboardCanScrollToPasswordSubmitAndReturnLink() {
        val viewModel = AuthViewModel(FakeAuthRepository(), Dispatchers.Unconfined)
        composeRule.setContent { AndroidChatTheme(darkTheme = true, appLanguage = AppLanguage.VIETNAMESE) { AuthEntryScreen(viewModel) } }
        composeRule.onNodeWithText("Chưa có tài khoản? Đăng ký").performClick()
        composeRule.onNodeWithText("Mật khẩu").performScrollTo().performClick().performTextInput("qa-keyboard")
        composeRule.waitUntil(8000) {
            androidx.core.view.ViewCompat.getRootWindowInsets(composeRule.activity.window.decorView)
                ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
        }
        composeRule.onNodeWithText("Mật khẩu").assertIsDisplayed()
        composeRule.onNodeWithText("Đăng ký").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Đã có tài khoản? Đăng nhập").performScrollTo().assertIsDisplayed()
        val instrumentation = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        java.io.File(instrumentation.targetContext.cacheDir, "auth-register-dark-ime.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
        Espresso.closeSoftKeyboard()
    }
}

private class FakeAuthRepository : AuthRepository {
    var loginCalls = 0
    override suspend fun register(email: String, password: String, displayName: String, username: String) =
        AuthResult(User(1L, email, username, displayName), "test-session")
    override suspend fun login(email: String, password: String): AuthResult {
        loginCalls++
        return AuthResult(User(1L, email, "test_user", "Test User"), "test-session")
    }
    override suspend fun logout() = true
    override suspend fun currentUser() = User(1L, "test@example.com", "test_user", "Test User")
    override suspend fun updateProfile(displayName: String?, bio: String?) =
        User(1L, "test@example.com", "test_user", displayName ?: "Test User", bio = bio)
}
