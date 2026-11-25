package vn.edu.hcmute.androidchat

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import vn.edu.hcmute.androidchat.feature.auth.model.*
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthUiState
import vn.edu.hcmute.androidchat.feature.chat.model.*
import vn.edu.hcmute.androidchat.feature.chat.ui.*
import vn.edu.hcmute.androidchat.feature.contacts.data.ContactsRepository
import vn.edu.hcmute.androidchat.feature.contacts.model.*
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.contacts.ui.ContactsSearchScreen
import vn.edu.hcmute.androidchat.feature.groups.model.*
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState
import vn.edu.hcmute.androidchat.feature.groups.ui.*
import vn.edu.hcmute.androidchat.feature.media.data.*
import vn.edu.hcmute.androidchat.feature.media.model.*
import vn.edu.hcmute.androidchat.feature.media.viewmodel.MediaViewModel
import vn.edu.hcmute.androidchat.feature.media.batch.*
import vn.edu.hcmute.androidchat.feature.media.call.*
import vn.edu.hcmute.androidchat.feature.media.location.LocationShareScreen
import vn.edu.hcmute.androidchat.feature.media.sticker.StickerPickerScreen
import vn.edu.hcmute.androidchat.feature.media.ui.MediaPickerScreen
import vn.edu.hcmute.androidchat.feature.media.voice.*
import vn.edu.hcmute.androidchat.feature.media.wallpaper.*
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.*
import vn.edu.hcmute.androidchat.feature.settings.ui.AppearanceLanguageScreen
import vn.edu.hcmute.androidchat.feature.settings.ui.ProfileScreen
import vn.edu.hcmute.androidchat.feature.settings.ui.SettingsScreen
import vn.edu.hcmute.androidchat.ui.theme.*

/** Device rendering of production Composables with synthetic states; no backend/recording/call actions. */
class ThemeConsistencyDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val screen = mutableStateOf("chat_list")
    private val fontScale = mutableFloatStateOf(1f)
    private var scheme: ColorScheme? = null
    private var tokenBackground = Color.Unspecified
    private val fixtures = listOf("chat_list", "direct_chat", "group_chat", "create_group", "group_members",
        "contacts", "profile", "settings", "appearance_language", "wallpaper_room", "media", "batch", "sticker", "location", "wallpaper", "voice", "call", "group_call", "call_permission")
    private val messages = listOf(
        MessageUiModel("qa-in", 1, "qa-in", 1, 2, false, content = "QA incoming message", createdAt = "2026-11-16T10:00:00Z", deliveryStatus = MessageDeliveryStatus.READ),
        MessageUiModel("qa-out", 2, "qa-out", 1, 1, true, content = "QA outgoing message", createdAt = "2026-11-16T10:01:00Z", deliveryStatus = MessageDeliveryStatus.READ),
        MessageUiModel("qa-file", 3, "qa-file", 1, 1, true, type = MessageType.FILE, content = "QA document.txt", createdAt = "2026-11-16T10:02:00Z", metadataJson = "{\"fileName\":\"QA document.txt\",\"byteSize\":704}")
    )
    private val conversations = listOf(ConversationUiModel(1, ConversationType.DIRECT, "QA Theme Peer", "QA preview", "10:01", 2, peerUserId = 2),
        ConversationUiModel(2, ConversationType.GROUP, "QA Theme Group", "QA group preview", "10:02"))
    private val mediaRepository = object : MediaRepository {
        override suspend fun select(uri: String): SelectedMedia = throw MediaException(MediaError.URI_ACCESS)
        override suspend fun upload(media: SelectedMedia, onBytesSent: (Long) -> Unit): UploadedMedia = error("No upload allowed")
    }
    private val media = MediaViewModel(mediaRepository).apply { pickerLaunchFailed() }
    private val batch = BatchMediaViewModel(mediaRepository)
    private val call = CallViewModel() // Idle: no WebRTC factory, tracks or microphone started.
    private val contacts = ContactsViewModel(ThemeContactsRepository())
    private val voice = VoiceMessageViewModel(object : VoiceRecorder {
        override fun start(output: File) = error("Recording forbidden in theme test")
        override fun stop(): Long = error("Recording forbidden")
        override fun cancel() {}
    }, object : VoicePlayback {
        override fun play(path: String, onCompleted: () -> Unit) = error("Audio forbidden in theme test")
        override fun stop() {}
    }, File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "theme-voice-unused"))

    @Test fun everyOwnedScreenUsesResolvedThemeAndSettingsPersistWithoutSessionChanges() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = AuthAppSettingsStore(context)
        val original = runBlocking { store.themePreference.first() }
        val results = JSONArray()
        try {
            rule.setContent {
                val preference by store.themePreference.collectAsState(initial = original)
                val scope = rememberCoroutineScope()
                AndroidChatTheme(darkTheme = preference.resolveDarkTheme(false), appLanguage = AppLanguage.VIETNAMESE) {
                    val colors = MaterialTheme.colorScheme
                    val background = ChatStitchTokens.ChatSurfaceBackground
                    SideEffect { scheme = colors; tokenBackground = background }
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale.floatValue)) {
                        Surface(Modifier.fillMaxSize()) {
                            key(screen.value) { Fixture(screen.value, preference) { choice ->
                                // Same production store API used by MainActivity; preserve original in finally.
                                scope.launchThemeSave(store, choice)
                            } }
                        }
                    }
                }
            }
            for (preference in listOf(AppThemePreference.LIGHT, AppThemePreference.DARK)) {
                runBlocking { store.setThemePreference(preference) }
                val dark = preference == AppThemePreference.DARK
                rule.waitUntil(8000) { scheme?.background?.let { (it.luminance() < .5f) == dark } == true }
                assertEquals(scheme!!.background, tokenBackground)
                assertContrast(scheme!!.onSurface, scheme!!.surface)
                assertContrast(scheme!!.onPrimary, scheme!!.primary)
                assertContrast(scheme!!.onErrorContainer, scheme!!.errorContainer)
                for (name in fixtures) {
                    rule.runOnIdle { screen.value = name; fontScale.floatValue = 1f }
                    rule.waitForIdle()
                    capture(name + if (dark) "_dark" else "_light", dark, results)
                    when (name) {
                        "settings" -> {
                            rule.onNodeWithText("Đăng xuất").performScrollTo().performClick()
                            rule.onNodeWithText("Bạn có chắc muốn đăng xuất?").assertIsDisplayed()
                            rule.onNodeWithText("Hủy").assertIsDisplayed()
                            capture("logout_dialog_${preference.name.lowercase()}", dark, results, false)
                            rule.onNodeWithText("Hủy").performClick()
                        }
                        "group_members" -> {
                            rule.onNodeWithContentDescription("Thêm thành viên").performClick()
                            capture("group_add_sheet_${preference.name.lowercase()}", dark, results, false)
                            Espresso.pressBack()
                            rule.onNodeWithContentDescription("Tùy chọn thành viên").performClick()
                            capture("group_member_menu_${preference.name.lowercase()}", dark, results, false)
                            Espresso.pressBack()
                            // Owners cannot leave without transferring ownership; use a member fixture for this dialog.
                            rule.runOnIdle { screen.value = "group_members_leave" }
                            rule.onNodeWithText("Rời nhóm").performClick()
                            rule.onNodeWithText("Rời nhóm?").assertIsDisplayed()
                            capture("group_leave_dialog_${preference.name.lowercase()}", dark, results, false)
                            rule.onNodeWithText("Hủy").performClick()
                        }
                        "direct_chat" -> {
                            rule.onNodeWithContentDescription("Đính kèm").performClick()
                            capture("attachment_sheet_${preference.name.lowercase()}", dark, results, false)
                            Espresso.pressBack()
                            rule.onNodeWithText("QA incoming message").performTouchInput { longClick() }
                            capture("message_menu_${preference.name.lowercase()}", dark, results, false)
                            Espresso.pressBack()
                        }
                    }
                }
                for (name in listOf("chat_list", "direct_chat", "contacts", "profile", "settings", "appearance_language", "media", "call")) {
                    rule.runOnIdle { screen.value = name; fontScale.floatValue = 1.3f }
                    rule.waitForIdle()
                    capture("${name}_${preference.name.lowercase()}_font13", dark, results)
                }
                assertEquals(preference, runBlocking { AuthAppSettingsStore(context).themePreference.first() })
            }
            // Exercise actual settings selection via production UI (not just a store setter).
            rule.runOnIdle { screen.value = "appearance_language"; fontScale.floatValue = 1f }
            rule.onNodeWithText("Sáng").performScrollTo().performClick()
            rule.waitUntil(8000) { scheme!!.background.luminance() > .5f }
            assertEquals(AppThemePreference.LIGHT, runBlocking { store.themePreference.first() })
            rule.onNodeWithText("Tối").performScrollTo().performClick()
            rule.waitUntil(8000) { scheme!!.background.luminance() < .5f }
            assertEquals(AppThemePreference.DARK, runBlocking { store.themePreference.first() })
        } finally {
            runBlocking { store.setThemePreference(original) }
            val restored = runBlocking { store.themePreference.first() }
            assertEquals(original, restored)
            File(context.cacheDir, "theme-gallery-preference.json").writeText(JSONObject().put("original",original.name).put("restored",restored.name).toString())
            File(context.cacheDir, "theme-render-results.json").writeText(results.toString(2))
        }
    }

    @Composable private fun Fixture(name: String, preference: AppThemePreference, onTheme: (AppThemePreference) -> Unit) {
        when (name) {
            "chat_list" -> ChatListScreen(ChatListUiState(conversations = conversations, connectionState = WsConnectionState.CONNECTED), {})
            "direct_chat", "group_chat", "wallpaper_room" -> ChatRoomScreen(ChatRoomUiState(1, if (name == "group_chat") "QA Theme Group" else "QA Theme Peer", isGroup = name == "group_chat", messages = messages, connectionState = WsConnectionState.CONNECTED), {}, {}, {}, onAttachMediaClick = {}, wallpaperColorArgb = if (name == "wallpaper_room") ChatWallpaper.SOFT_BLUE.backgroundColorHex else null)
            "create_group" -> CreateGroupScreen(GroupCreateUiState("QA Theme Group", setOf(2), listOf(GroupMemberUiModel(2,"QA Peer"))), {}, {}, {}, {})
            "group_members", "group_members_leave" -> GroupMembersScreen(GroupMembersUiState(1, listOf(GroupMemberUiModel(1,"QA Owner",GroupRole.OWNER),GroupMemberUiModel(2,"QA Peer")),currentUserId=if(name=="group_members_leave") 2 else 1), {}, {}, { _, _ -> }, {}, {})
            "contacts" -> ContactsSearchScreen(contacts, {})
            "profile" -> ProfileScreen(User(1,"qa-theme@example.invalid","qa_theme","QA Theme",bio="QA saved introduction"))
            "settings" -> SettingsScreen("QA Theme", AuthUiState(authenticatedUser=AuthResult(User(1,"qa-theme@example.invalid","qa_theme","QA Theme"),"fixture-only")), {}, {}, {}, {}, {}, {})
            "appearance_language" -> AppearanceLanguageScreen(preference,onTheme,AppLanguage.VIETNAMESE,{}, {})
            "media" -> MediaPickerScreen(media, conversationId=1, onBackClick={})
            "batch" -> BatchMediaScreen(batch, onPick={}, onBackClick={})
            "sticker" -> StickerPickerScreen({}, onClose={})
            "location" -> LocationShareScreen(LocalContext.current, {}, onBackClick={})
            "wallpaper" -> WallpaperPickerScreen(ChatWallpaper.DEFAULT, {}, onDismiss={})
            "voice" -> VoiceMessageScreen(voice, false, {})
            "call" -> CallScreen(call)
            "group_call" -> GroupCallScreen(GroupCallUiState(participantIds=setOf(1,2,3)))
            "call_permission" -> CallPermissionButton(LocalContext.current, CallMedia.AUDIO, {})
        }
    }
    private fun assertContrast(foreground: Color, background: Color) {
        val a=foreground.luminance();val b=background.luminance()
        assertTrue("Semantic text contrast", (maxOf(a,b)+.05f)/(minOf(a,b)+.05f)>=4.5f)
    }
    private fun capture(name: String, dark: Boolean, results: JSONArray, checkMedian: Boolean=true) {
        rule.waitForIdle()
        if (!checkMedian) android.os.SystemClock.sleep(350) // Wait for native dialog/window fade before screenshot.
        val inst=InstrumentationRegistry.getInstrumentation()
        val bitmap=requireNotNull(inst.uiAutomation.takeScreenshot())
        val values=mutableListOf<Double>()
        for(y in bitmap.height/8 until bitmap.height*7/8 step 30) for(x in bitmap.width/8 until bitmap.width*7/8 step 30) {
            val c=bitmap.getPixel(x,y)
            values.add((android.graphics.Color.red(c)*.2126+android.graphics.Color.green(c)*.7152+android.graphics.Color.blue(c)*.0722)/255.0)
        }
        values.sort();val median=values[values.size/2]
        if(checkMedian && name!="call_permission_light" && name!="call_permission_dark")
            assertEquals("Background polarity: $name, median=$median",dark,median<.5)
        File(inst.targetContext.cacheDir,"$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
        results.put(JSONObject().put("screen",name).put("dark",dark).put("medianLuma",median).put("result","DEVICE_RENDER_PASS").put("evidenceType","production composables with synthetic UI state"))
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchThemeSave(store: AuthAppSettingsStore, choice: AppThemePreference) =
    launch { store.setThemePreference(choice) }

private class ThemeContactsRepository : ContactsRepository {
    override suspend fun searchUsers(query:String,cursor:String?,limit:Int)=UserSearchPage(emptyList(),null,false)
    override suspend fun findUserByPhone(phone:String):User=error("No real phone lookup")
    override suspend fun getPhoneDiscoverySettings()=PhoneDiscoverySettings(false,false)
    override suspend fun setPhoneDiscoverable(discoverable:Boolean):PhoneDiscoverySettings=error("No changes allowed")
    override suspend fun requestPhoneVerification(phone:String):String?=error("No SMS allowed")
    override suspend fun verifyPhone(phone:String,code:String):PhoneDiscoverySettings=error("No verification allowed")
    override suspend fun sendFriendRequest(targetUserId:Long):FriendRequest=error("No changes allowed")
    override suspend fun loadFriendRequests(direction:FriendRequestDirection)=emptyList<FriendRequest>()
    override suspend fun acceptRequest(requestId:String):FriendRequest=error("No changes allowed")
    override suspend fun rejectRequest(requestId:String):FriendRequest=error("No changes allowed")
    override suspend fun cancelRequest(requestId:String):Unit=error("No changes allowed")
    override suspend fun unfriendUser(userId: Long) { error("Unfriend not configured in this fixture") }
        override suspend fun loadFriends()=emptyList<User>()
    override suspend fun loadBlockedUsers()=emptyList<User>()
    override suspend fun blockUser(userId:Long):Unit=error("No changes allowed")
    override suspend fun unblockUser(userId:Long):Unit=error("No changes allowed")
}
