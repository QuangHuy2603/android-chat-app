package vn.edu.hcmute.androidchat

import vn.edu.hcmute.androidchat.feature.auth.session.accessTokenForUi

import vn.edu.hcmute.androidchat.core.session.MainTab
import vn.edu.hcmute.androidchat.core.session.MainTabScaffold
import vn.edu.hcmute.androidchat.feature.chat.data.visibleConversations
import vn.edu.hcmute.androidchat.feature.chat.data.hiddenConversationsMatching
import vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport
import androidx.compose.material3.MaterialTheme
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.relationshipTo
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactRelationship
import vn.edu.hcmute.androidchat.feature.search.ui.UnifiedSearchScreen
import vn.edu.hcmute.androidchat.core.session.SessionViewModels
import vn.edu.hcmute.androidchat.feature.contacts.ui.ContactsSection
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.first
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.edu.hcmute.androidchat.feature.auth.AuthFeature
import vn.edu.hcmute.androidchat.feature.auth.data.AuthHttpException
import vn.edu.hcmute.androidchat.feature.auth.ui.AuthEntryScreen
import vn.edu.hcmute.androidchat.feature.auth.viewmodel.AuthViewModel
import vn.edu.hcmute.androidchat.feature.chat.data.ChatServerEvent
import vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatApiService
import vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatWebSocketClient
import vn.edu.hcmute.androidchat.feature.chat.data.SqliteChatLocalCache
import vn.edu.hcmute.androidchat.feature.chat.model.ConversationType
import vn.edu.hcmute.androidchat.feature.chat.model.MessageType
import vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState
import vn.edu.hcmute.androidchat.feature.chat.ui.ChatListScreen
import vn.edu.hcmute.androidchat.feature.chat.ui.ChatRoomScreen
import vn.edu.hcmute.androidchat.feature.chat.ui.extractVoiceMediaId
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatListViewModel
import vn.edu.hcmute.androidchat.feature.chat.viewmodel.ChatRoomViewModel
import vn.edu.hcmute.androidchat.feature.contacts.ui.ContactsSearchScreen
import vn.edu.hcmute.androidchat.feature.contacts.viewmodel.ContactsViewModel
import vn.edu.hcmute.androidchat.feature.groups.model.GroupMemberUiModel
import vn.edu.hcmute.androidchat.feature.groups.ui.CreateGroupScreen
import vn.edu.hcmute.androidchat.feature.groups.ui.GroupMembersScreen
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.CreateGroupViewModel
import vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersViewModel
import vn.edu.hcmute.androidchat.feature.media.batch.BatchMediaScreen
import vn.edu.hcmute.androidchat.feature.media.batch.BatchMediaViewModel
import vn.edu.hcmute.androidchat.feature.media.call.CallMedia
import vn.edu.hcmute.androidchat.feature.media.call.CallPhase
import vn.edu.hcmute.androidchat.feature.media.call.CallScreen
import vn.edu.hcmute.androidchat.feature.media.call.CallSignalSender
import vn.edu.hcmute.androidchat.feature.media.call.CallSignalTypes
import vn.edu.hcmute.androidchat.feature.media.call.CallSessionRuntime
import vn.edu.hcmute.androidchat.feature.media.call.CallSessionSnapshot
import vn.edu.hcmute.androidchat.feature.media.call.HttpCallSessionApi
import vn.edu.hcmute.androidchat.feature.media.push.NotificationVisibility
import vn.edu.hcmute.androidchat.feature.media.call.CallViewModel
import vn.edu.hcmute.androidchat.feature.media.call.GroupCallPhase
import vn.edu.hcmute.androidchat.feature.media.call.GroupCallScreen
import vn.edu.hcmute.androidchat.feature.media.call.GroupCallViewModel
import vn.edu.hcmute.androidchat.feature.media.data.AndroidMediaSource
import vn.edu.hcmute.androidchat.feature.media.data.FileMediaSource
import vn.edu.hcmute.androidchat.feature.media.data.HttpMediaUploadService
import vn.edu.hcmute.androidchat.feature.media.data.HttpPushTokenClient
import vn.edu.hcmute.androidchat.feature.media.data.StreamMediaRepository
import vn.edu.hcmute.androidchat.feature.media.location.LocationAttachment
import vn.edu.hcmute.androidchat.feature.media.location.LocationShareScreen
import vn.edu.hcmute.androidchat.feature.media.location.toMapIntent
import vn.edu.hcmute.androidchat.feature.media.push.ChatNotificationManager
import vn.edu.hcmute.androidchat.feature.media.push.DevicePushRegistrar
import vn.edu.hcmute.androidchat.feature.media.sticker.StickerPickerScreen
import vn.edu.hcmute.androidchat.feature.media.ui.MediaPickerScreen
import vn.edu.hcmute.androidchat.feature.media.viewmodel.MediaViewModel
import vn.edu.hcmute.androidchat.feature.media.voice.AndroidVoicePlayback
import vn.edu.hcmute.androidchat.feature.media.voice.AndroidVoiceRecorder
import vn.edu.hcmute.androidchat.feature.media.voice.VoiceMessageViewModel
import vn.edu.hcmute.androidchat.feature.media.voice.VoicePhase
import vn.edu.hcmute.androidchat.feature.media.wallpaper.ChatWallpaper
import vn.edu.hcmute.androidchat.feature.media.wallpaper.WallpaperPickerScreen
import vn.edu.hcmute.androidchat.feature.settings.data.AuthAppSettingsStore
import vn.edu.hcmute.androidchat.feature.settings.model.AppLanguage
import vn.edu.hcmute.androidchat.feature.settings.model.AppThemePreference
import vn.edu.hcmute.androidchat.feature.settings.model.resolveDarkTheme
import vn.edu.hcmute.androidchat.feature.settings.ui.ProfileSettingsScreen
import vn.edu.hcmute.androidchat.ui.theme.applyThemeWindow
import vn.edu.hcmute.androidchat.ui.theme.DarkColorScheme
import vn.edu.hcmute.androidchat.ui.theme.LightColorScheme
import vn.edu.hcmute.androidchat.ui.theme.AndroidChatTheme
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SkeletonRoute {
    OTHER_USER_PROFILE,
    PERSONAL_INFORMATION,
    CHAT_LIST,
    UNIFIED_SEARCH,
    CHAT_ROOM,
    CONVERSATION_INFO,
    CREATE_GROUP,
    GROUP_INFO,
    GROUP_MEMBERS,
    CONTACTS,
    FRIEND_REQUESTS,
    PRIVACY,
    PROFILE_SETTINGS,
    SETTINGS,
    PASSWORD_CHANGE,
    ACCOUNT_MANAGER,
    PROFILE_EDIT,
    AVATAR_EDIT,
    BIO_EDIT,
    MY_QR,
    QR_SCAN,
    APPEARANCE_LANGUAGE,
    MEDIA_PICKER,
    BATCH_MEDIA,
    LOCATION_SHARE,
    CALL,
    GROUP_CALL
}

private data class PendingCallAction(
    val conversationId: Long,
    val isGroup: Boolean,
    val media: CallMedia,
    val peerUserId: Long?,
    val title: String,
    val initialParticipants: Set<Long> = emptySet(),
    val groupCallId: String? = null
)

class MainActivity : ComponentActivity() {
    private val backendBaseUrl by lazy { authApiBaseUrl().trimEnd('/') }
    private val authFeature by lazy { AuthFeature(applicationContext, backendBaseUrl, beforeAccountChange = {
        CallSessionRuntime.endCurrent()
        try { devicePushRegistrar.unregister() }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { /* New account registration replaces the device token when online. */ }
    }) }
    private val appSettingsStore by lazy { AuthAppSettingsStore(applicationContext) }

    private val chatApiService by lazy { OkHttpChatApiService(tokens = authFeature.tokenProvider) }
    private val connectionOwner: vn.edu.hcmute.androidchat.core.session.ChatConnectionViewModel by viewModels()
    private val chatTransport get() = connectionOwner.transport
    private val callApi by lazy { HttpCallSessionApi(backendBaseUrl, authFeature.tokenProvider) }
    private val chatLocalCache get() = SqliteChatLocalCache(applicationContext, sessionModels.userId)
    private val notificationManager by lazy { ChatNotificationManager(applicationContext) }

    private var pendingFriendRequestsUserId by mutableLongStateOf(0L)
    private var pendingNotificationConversationId by mutableLongStateOf(0L)
    private var pendingNotificationCallId by mutableStateOf<String?>(null)

    private val tokenAccessor: suspend () -> String = {
        authFeature.tokenProvider.accessToken() ?: throw AuthHttpException(401)
    }

    private val devicePushRegistrar by lazy {
        DevicePushRegistrar(applicationContext) {
            HttpPushTokenClient(
                endpoint = URL("$backendBaseUrl/devices/push-token"),
                accessToken = tokenAccessor
            )
        }
    }

    private val callSignalSender: CallSignalSender = { conversationId, callId, signalType, targetUserId, sdpOrCandidate ->
        chatTransport.sendCallSignal(
            conversationId = conversationId,
            callId = callId,
            signalType = signalType,
            targetUserId = targetUserId,
            sdpOrCandidate = sdpOrCandidate
        )
    }

    private val authViewModel: AuthViewModel by viewModels { authFeature.viewModelFactory }
    private val sessionModels: SessionViewModels by viewModels()
    private val contactsViewModel: ContactsViewModel get() = sessionModels.get(ContactsViewModel::class.java) { authFeature.contactsViewModelFactoryFor(sessionModels.userId) }
    private val chatListViewModel: ChatListViewModel get() = sessionModels.get(ChatListViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatListViewModel(
                    transport = chatTransport,
                    apiService = chatApiService,
                    localCache = chatLocalCache,
                    tokens = authFeature.tokenProvider
                ) as T
            }
        }
    }
    private val chatRoomViewModel: ChatRoomViewModel get() = sessionModels.get(ChatRoomViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatRoomViewModel(
                    transport = chatTransport,
                    apiService = chatApiService,
                    localCache = chatLocalCache,
                    tokens = authFeature.tokenProvider,
                    calls = callApi
                ) as T
            }
        }
    }
    private val createGroupViewModel: CreateGroupViewModel get() = sessionModels.get(CreateGroupViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CreateGroupViewModel(apiService = chatApiService) as T
            }
        }
    }
    private val groupMembersViewModel: GroupMembersViewModel get() = sessionModels.get(GroupMembersViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return GroupMembersViewModel(apiService = chatApiService) as T
            }
        }
    }

    private fun createMediaUploadService(): HttpMediaUploadService = HttpMediaUploadService(
        endpoint = URL("$backendBaseUrl/media/upload"),
        accessToken = tokenAccessor
    )

    private val mediaViewModel: MediaViewModel get() = sessionModels.get(MediaViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = StreamMediaRepository(
                    source = AndroidMediaSource(applicationContext.contentResolver, "${applicationContext.packageName}.fileprovider"),
                    service = createMediaUploadService()
                )
                return MediaViewModel(repository) as T
            }
        }
    }

    private val batchMediaViewModel: BatchMediaViewModel get() = sessionModels.get(BatchMediaViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = StreamMediaRepository(
                    source = AndroidMediaSource(applicationContext.contentResolver, "${applicationContext.packageName}.fileprovider"),
                    service = createMediaUploadService()
                )
                return BatchMediaViewModel(repository) as T
            }
        }
    }

    private val callViewModel: CallViewModel get() = CallSessionRuntime.retainedDirect ?: sessionModels.get(CallViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CallViewModel(signalSender = callSignalSender) as T
            }
        }
    }

    private val groupCallViewModel: GroupCallViewModel get() = CallSessionRuntime.retainedGroup ?: sessionModels.get(GroupCallViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return GroupCallViewModel(signalSender = callSignalSender) as T
            }
        }
    }

    private val voiceMessagePlayback: vn.edu.hcmute.androidchat.feature.media.voice.ReceivedVoiceViewModel get() = sessionModels.get(vn.edu.hcmute.androidchat.feature.media.voice.ReceivedVoiceViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(modelClass: Class<T>): T =
                vn.edu.hcmute.androidchat.feature.media.voice.ReceivedVoiceViewModel(AndroidVoicePlayback(applicationContext)) as T
        }
    }

    private val voiceViewModel: VoiceMessageViewModel get() = sessionModels.get(VoiceMessageViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val repository = StreamMediaRepository(
                    source = FileMediaSource(),
                    service = createMediaUploadService()
                )
                return VoiceMessageViewModel(
                    recorder = AndroidVoiceRecorder(),
                    playback = AndroidVoicePlayback(applicationContext),
                    outputDirectory = File(cacheDir, "voice"),
                    mediaRepository = repository
                ) as T
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingFriendRequestsUserId = intent.getLongExtra(ChatNotificationManager.EXTRA_FRIEND_REQUESTS_USER_ID, 0L)
        pendingNotificationCallId = intent.getStringExtra(ChatNotificationManager.EXTRA_CALL_ID)
        extractNotificationConversationId(intent)?.let {
            pendingNotificationConversationId = it
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        chatTransport.updateTokenProviders({ authFeature.tokenProvider.accessToken() }, { authFeature.tokenProvider.refreshAfterUnauthorized() })
        pendingNotificationCallId = intent?.getStringExtra(ChatNotificationManager.EXTRA_CALL_ID)
        pendingFriendRequestsUserId = intent?.getLongExtra(ChatNotificationManager.EXTRA_FRIEND_REQUESTS_USER_ID, 0L) ?: 0L
        enableEdgeToEdge()
        notificationManager.ensureChannels()
        extractNotificationConversationId(intent)?.let {
            pendingNotificationConversationId = it
        }

        // Load existing DataStore preferences independently of Compose frames before first app draw.
        // The readiness flag is updated by lifecycleScope, never by a blocked draw/SideEffect cycle.
        var startupReady = false
        val startupView = window.decorView
        startupView.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (startupReady) startupView.viewTreeObserver.removeOnPreDrawListener(this)
                return startupReady
            }
        })
        lifecycleScope.launch {
            val initialTheme = appSettingsStore.themePreference.first()
            val initialLanguage = appSettingsStore.languagePreference.first()
            val systemDark = resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
            val initialDark = initialTheme.resolveDarkTheme(systemDark)
            applyThemeWindow(window, startupView, initialDark, (if (initialDark) DarkColorScheme else LightColorScheme).background)
        setContent {
            val themePreference by appSettingsStore.themePreference.collectAsState(initial = initialTheme)
            val languagePreference by appSettingsStore.languagePreference.collectAsState(initial = initialLanguage)
            AndroidChatTheme(
                darkTheme = themePreference.resolveDarkTheme(isSystemInDarkTheme()),
                appLanguage = languagePreference
            ) {
                val authState by authViewModel.uiState.collectAsState()
                if (!authState.isRestoringSession && sessionModels.bind(authState.authenticatedUser?.sessionId, authState.authenticatedUser?.user?.id)) {
                    if (authState.authenticatedUser?.sessionId != CallSessionRuntime.ownerSessionId) CallSessionRuntime.endCurrent()
                    if (CallSessionRuntime.currentCallId() == null) chatTransport.disconnect()

                }
                key(authState.authenticatedUser?.sessionId) {
                val settingsScope = rememberCoroutineScope()
                val personalInformation = sessionModels.get(vn.edu.hcmute.androidchat.feature.settings.PersonalInformationViewModel::class.java) {
                    object : androidx.lifecycle.ViewModelProvider.Factory {
                        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                            @Suppress("UNCHECKED_CAST")
                            return vn.edu.hcmute.androidchat.feature.settings.PersonalInformationViewModel(
                                vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport(backendBaseUrl, BuildConfig.DEBUG),authFeature.tokenProvider) as T
                        }
                    }
                }
                val profileTools = sessionModels.get(vn.edu.hcmute.androidchat.feature.settings.ProfileToolsViewModel::class.java) {
                    object:androidx.lifecycle.ViewModelProvider.Factory {
                        override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T {
                            @Suppress("UNCHECKED_CAST")
                            return vn.edu.hcmute.androidchat.feature.settings.ProfileToolsViewModel(
                                vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport(backendBaseUrl,BuildConfig.DEBUG),authFeature.tokenProvider,{contactsViewModel.loadConnections()}) as T
                        }
                    }
                }
                val profileToolsState by profileTools.state.collectAsState()
                val personalInfoState by personalInformation.state.collectAsState()
                val otherProfile = sessionModels.get(vn.edu.hcmute.androidchat.feature.settings.OtherUserProfileViewModel::class.java) {
                    object : androidx.lifecycle.ViewModelProvider.Factory {
                        override fun <T : androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T {
                            @Suppress("UNCHECKED_CAST")
                            return vn.edu.hcmute.androidchat.feature.settings.OtherUserProfileViewModel(
                                vn.edu.hcmute.androidchat.feature.settings.RemoteOtherProfileRepository(
                                    vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport(backendBaseUrl,BuildConfig.DEBUG),authFeature.tokenProvider)) as T
                        }
                    }
                }
                val otherProfileState by otherProfile.state.collectAsState()
                var openRoomSearch by rememberSaveable {mutableStateOf(false)}
                var openGroupAdd by rememberSaveable {mutableStateOf(false)}
                var avatarEditorVisit by rememberSaveable {mutableStateOf(0)}
                var otherProfileReturnRoute by rememberSaveable {mutableStateOf(SkeletonRoute.CHAT_ROOM)}
                var qrReturnRoute by rememberSaveable {mutableStateOf(SkeletonRoute.SETTINGS)}
                var accountManagerReturnRoute by rememberSaveable {mutableStateOf(SkeletonRoute.SETTINGS)}
                var qrScanReturnRoute by rememberSaveable {mutableStateOf(SkeletonRoute.MY_QR)}
                val routeState = rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                // Every departure discards only that form, synchronously, even for rapid
                // A -> B -> A navigation before Compose launches another effect.
                var currentRoute by remember(routeState) { object : androidx.compose.runtime.MutableState<SkeletonRoute> by routeState {
                    override var value: SkeletonRoute
                        get() = routeState.value
                        set(next) {
                            if (next != routeState.value) {
                                if (routeState.value == SkeletonRoute.CREATE_GROUP) createGroupViewModel.discardDraft()
                                if (routeState.value in setOf(SkeletonRoute.PROFILE_EDIT,SkeletonRoute.BIO_EDIT,SkeletonRoute.AVATAR_EDIT)) authViewModel.discardProfileDraft()
                                if (routeState.value == SkeletonRoute.PERSONAL_INFORMATION) personalInformation.discard()
                                if (routeState.value == SkeletonRoute.OTHER_USER_PROFILE)
                                    otherProfile.onScreenDeparture(next in setOf(SkeletonRoute.CALL, SkeletonRoute.GROUP_CALL))
                            }
                            routeState.value = next
                        }
                } }
                var selectedHistoryCall by rememberSaveable { mutableStateOf("") }
                var createGroupReturnRoute by rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                val routeStateHolder = rememberSaveableStateHolder()
                val searchKeyboard = LocalSoftwareKeyboardController.current
                val searchImeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                var searchReturnRoute by rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                var requestsReturnRoute by rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                var roomReturnRoute by rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                var previousRouteBeforeCall by rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                var activeSessionId by rememberSaveable { mutableStateOf<String?>(null) }
                val directPreferences=remember {vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationPreferences(this@MainActivity)}
                val ownerId=authState.authenticatedUser?.user?.id
                val preferenceRevision by directPreferences.revisions.collectAsState()
                val rawListState by chatListViewModel.uiState.collectAsState()
                val peerPresence by chatListViewModel.peerPresence.collectAsState()
                val rawRoomState by chatRoomViewModel.uiState.collectAsState()
                val listState=remember(rawListState,ownerId,preferenceRevision) {
                    rawListState.copy(conversations=directPreferences.visibleConversations(ownerId, rawListState.conversations),searchMessageResults=rawListState.searchMessageResults.filter {m->ownerId!=null && !directPreferences.get(ownerId,m.conversationId).hidden && !directPreferences.get(ownerId,m.conversationId).deleted})
                }
                val roomState=(if(!rawRoomState.isGroup && ownerId!=null && rawRoomState.conversationId>0)
                    rawRoomState.copy(conversationTitle=directPreferences.get(ownerId,rawRoomState.conversationId).alias.ifBlank {rawListState.conversations.firstOrNull {it.id==rawRoomState.conversationId}?.title ?: rawRoomState.conversationTitle})else rawRoomState).let { room ->
                    rawListState.conversations.firstOrNull { it.id == room.conversationId }?.let { room.copy(avatarUrl = it.avatarUrl) } ?: room
                }
                val directInfo = sessionModels.get(vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel::class.java) {
                    object:androidx.lifecycle.ViewModelProvider.Factory {
                        override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T {
                            @Suppress("UNCHECKED_CAST")
                            return vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel(backendBaseUrl,authFeature.tokenProvider,
                                vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport(backendBaseUrl,BuildConfig.DEBUG),chatApiService,directPreferences,chatLocalCache) { id, cutoff ->
                                    chatRoomViewModel.onHistoryCleared(id,cutoff)
                                    chatListViewModel.onHistoryCleared(id,cutoff)
                                } as T
                        }
                    }
                }
                val callState by callViewModel.uiState.collectAsState()
                val groupCallState by groupCallViewModel.uiState.collectAsState()
                val contactsState by contactsViewModel.uiState.collectAsState()
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current

                var isAppForeground by remember { mutableStateOf(true) }
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> { isAppForeground = true; CallSessionRuntime.setAppForeground(true); NotificationVisibility.foreground = true }
                            Lifecycle.Event.ON_STOP -> {
                                if (!this@MainActivity.isChangingConfigurations) {
                                    isAppForeground = false; CallSessionRuntime.setAppForeground(false)
                                    NotificationVisibility.foreground = false; chatRoomViewModel.setRoomVisible(false); chatListViewModel.setActiveConversation(null)
                                }
                            }
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(isAppForeground, currentRoute, roomState.conversationId) {
                    val visible = isAppForeground && currentRoute == SkeletonRoute.CHAT_ROOM
                    chatRoomViewModel.setRoomVisible(visible)
                    chatListViewModel.setActiveConversation(if (visible) roomState.conversationId else null)
                    NotificationVisibility.foreground = isAppForeground
                    NotificationVisibility.conversationId = if (visible) roomState.conversationId else null
                }
                val callPeerName: (CallSessionSnapshot) -> String = { snapshot ->
                    val owner = authViewModel.uiState.value.authenticatedUser?.user?.id ?: 0L
                    (if (owner > 0 && snapshot.conversationId > 0 && snapshot.mode == "DIRECT")
                        directPreferences.get(owner, snapshot.conversationId).alias.takeIf { it.isNotBlank() } else null)
                        ?: snapshot.callerName?.takeIf { it.isNotBlank() }
                        ?: contactsViewModel.uiState.value.friends.firstOrNull { it.id == snapshot.callerId }?.displayName?.takeIf { it.isNotBlank() }
                        ?: chatListViewModel.uiState.value.conversations.firstOrNull { it.peerUserId == snapshot.callerId }
                            ?.title?.takeIf { it.isNotBlank() && it != "Chat #${snapshot.conversationId}" }
                        ?: getString(R.string.stable_notification_calls)
                }
                val receiveCallSnapshot: (CallSessionSnapshot) -> Unit = snapshot@ { rawSnapshot ->
                    val owner = authViewModel.uiState.value.authenticatedUser?.user?.id ?: return@snapshot
                    val settings = if (rawSnapshot.conversationId > 0)
                        directPreferences.get(owner, rawSnapshot.conversationId)
                        else vn.edu.hcmute.androidchat.feature.chat.data.DirectConversationSettings()
                    if (!vn.edu.hcmute.androidchat.feature.media.call.shouldPresentCallSnapshot(
                            rawSnapshot, owner, settings, CallSessionRuntime.owns(rawSnapshot.callId))) {
                        notificationManager.cancelNotification(rawSnapshot.callId.hashCode())
                        return@snapshot
                    }
                    val snapshot = rawSnapshot.copy(callerName = callPeerName(rawSnapshot))
                    val occupied = CallSessionRuntime.currentCallId()
                    if (occupied != null && occupied != snapshot.callId) return@snapshot
                    if (snapshot.mode == "GROUP") groupCallViewModel.onSessionSnapshot(applicationContext, snapshot)
                    else callViewModel.onSessionSnapshot(applicationContext, snapshot)
                    if (!snapshot.isTerminal()) {
                        val activeUi = if (snapshot.mode == "GROUP")
                            groupCallViewModel.uiState.value.callId == snapshot.callId && !groupCallViewModel.isAvailableForCall
                        else callViewModel.uiState.value.callId == snapshot.callId && !callViewModel.isAvailableForCall
                        if (!activeUi) return@snapshot
                        val target = if (snapshot.mode == "GROUP") SkeletonRoute.GROUP_CALL else SkeletonRoute.CALL
                        if (currentRoute != target) { previousRouteBeforeCall = currentRoute; currentRoute = target }
                    } else {
                        notificationManager.cancelNotification(snapshot.callId.hashCode())
                        if (snapshot.state == "EXPIRED" && owner == snapshot.calleeId) {
                            notificationManager.showMissedCallNotification(snapshot.callId, callPeerName(snapshot),
                                snapshot.conversationId, snapshot.media == CallMedia.VIDEO, owner)
                        }
                    }
                }
                val activeWallpaper = ChatWallpaper.entries.firstOrNull { it.value == roomState.wallpaper } ?: ChatWallpaper.DEFAULT
                val changeWallpaper: (ChatWallpaper) -> Unit = { picked ->
                    chatRoomViewModel.updateWallpaper(backendBaseUrl, { authFeature.tokenProvider.accessToken() }, picked.value)
                }
                var showWallpaperSheet by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(rawRoomState.noticeSequence) {
                    if (rawRoomState.notice == vn.edu.hcmute.androidchat.feature.chat.model.ChatRoomNotice.WALLPAPER_FAILED) {
                        chatRoomViewModel.consumeNotice(rawRoomState.noticeSequence)
                        Toast.makeText(context, getString(R.string.chat_wallpaper_update_failed), Toast.LENGTH_LONG).show()
                    }
                }
                var showStickerSheet by rememberSaveable { mutableStateOf(false) }
                var pendingCallOwner by remember { mutableStateOf<String?>(null) }
                var pendingCallAction by remember { mutableStateOf<PendingCallAction?>(null) }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { }

                val callPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    val action = pendingCallAction ?: return@rememberLauncherForActivityResult
                    pendingCallAction = null
                    if (pendingCallOwner != authViewModel.uiState.value.authenticatedUser?.sessionId || !callViewModel.isAvailableForCall) return@rememberLauncherForActivityResult
                    pendingCallOwner = null
                    val currentUserId = authState.authenticatedUser?.user?.id ?: return@rememberLauncherForActivityResult
                    if(!action.isGroup && contactsViewModel.uiState.value.relationshipTo(action.peerUserId ?: 0) != ContactRelationship.FRIEND) {
                        Toast.makeText(context,getString(R.string.calls_friends_only),Toast.LENGTH_SHORT).show()
                        return@rememberLauncherForActivityResult
                    }
                    val hasAudio = grants[Manifest.permission.RECORD_AUDIO] == true ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    val hasCamera = action.media != CallMedia.VIDEO || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    if (!hasAudio || !hasCamera) {
                        Toast.makeText(context, getString(R.string.call_error_microphone_permission), Toast.LENGTH_SHORT).show()
                        return@rememberLauncherForActivityResult
                    }
                    previousRouteBeforeCall = currentRoute
                    if (action.isGroup) {
                        val participants = action.initialParticipants + currentUserId
                        groupCallViewModel.joinCall(
                            context = applicationContext,
                            conversationId = action.conversationId,
                            callId = action.groupCallId ?: "group-${action.conversationId}",
                            localUserId = currentUserId,
                            media = action.media,
                            initialParticipants = participants
                        )
                        currentRoute = SkeletonRoute.GROUP_CALL
                    } else {
                        val peerId = action.peerUserId
                        if (peerId == null || peerId <= 0L) {
                            Toast.makeText(context, getString(R.string.call_error_missing_peer), Toast.LENGTH_SHORT).show()
                        } else {
                            callViewModel.startWebRtcCall(
                                context = applicationContext,
                                conversationId = action.conversationId,
                                calleeId = peerId,
                                media = action.media,
                                peerName = action.title
                            )
                            currentRoute = SkeletonRoute.CALL
                        }
                    }
                }

                val launchCallWithPermissions: (PendingCallAction) -> Unit = launch@ { action ->
                    val owner = authViewModel.uiState.value.authenticatedUser ?: return@launch
                    if (pendingCallAction != null || !callViewModel.isAvailableForCall || groupCallViewModel.uiState.value.phase == GroupCallPhase.JOINED) return@launch
                    if (!action.isGroup && (action.peerUserId == null || action.peerUserId <= 0 || action.peerUserId == owner.user.id)) return@launch
                    if(!action.isGroup && contactsViewModel.uiState.value.relationshipTo(action.peerUserId ?: 0) != ContactRelationship.FRIEND) {
                        Toast.makeText(context,getString(R.string.calls_friends_only),Toast.LENGTH_SHORT).show();return@launch
                    }
                    if (listState.connectionState != vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState.CONNECTED) {
                        Toast.makeText(context, getString(R.string.ui11_call_unavailable), Toast.LENGTH_SHORT).show();return@launch
                    }
                    val required = buildList {
                        add(Manifest.permission.RECORD_AUDIO)
                        if (action.media == CallMedia.VIDEO) add(Manifest.permission.CAMERA)
                    }
                    val missing = required.filter {
                        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                    }
                    val currentUserId = authState.authenticatedUser?.user?.id ?: 0L
                    if (missing.isNotEmpty()) {
                        pendingCallOwner = owner.sessionId
                        pendingCallAction = action
                        callPermissionLauncher.launch(missing.toTypedArray())
                    } else if (currentUserId > 0L) {
                        previousRouteBeforeCall = currentRoute
                        if (action.isGroup) {
                            groupCallViewModel.joinCall(
                                context = applicationContext,
                                conversationId = action.conversationId,
                                callId = action.groupCallId ?: "group-${action.conversationId}",
                                localUserId = currentUserId,
                                media = action.media,
                                initialParticipants = action.initialParticipants + currentUserId
                            )
                            currentRoute = SkeletonRoute.GROUP_CALL
                        } else {
                            val peerId = action.peerUserId
                            if (peerId == null || peerId <= 0L) {
                                Toast.makeText(context, getString(R.string.call_error_missing_peer), Toast.LENGTH_SHORT).show()
                            } else {
                                callViewModel.startWebRtcCall(
                                    context = applicationContext,
                                    conversationId = action.conversationId,
                                    calleeId = peerId,
                                    media = action.media,
                                    peerName = action.title
                                )
                                currentRoute = SkeletonRoute.CALL
                            }
                        }
                    }
                }

                val openUserProfile: (vn.edu.hcmute.androidchat.feature.auth.model.User) -> Unit = profile@ { user ->
                    val owner=authViewModel.uiState.value.authenticatedUser?.user ?: return@profile
                    if(user.id==owner.id) { currentRoute=SkeletonRoute.PROFILE_SETTINGS;return@profile }
                    otherProfileReturnRoute=currentRoute
                    otherProfile.open(user.id,owner.id,user.discoveryToken)
                    contactsViewModel.loadConnections()
                    currentRoute=SkeletonRoute.OTHER_USER_PROFILE
                }

                var preparingFriendCall by remember { mutableStateOf(false) }
                val callFriend: (vn.edu.hcmute.androidchat.feature.auth.model.User, CallMedia) -> Unit = call@ { peer, media ->
                    val owner = authViewModel.uiState.value.authenticatedUser ?: return@call
                    if (preparingFriendCall || peer.id == owner.user.id || peer.id <= 0 || !callViewModel.isAvailableForCall || pendingCallAction != null || chatListViewModel.uiState.value.isOpeningDirect) return@call
                    val origin = currentRoute
                    val listModel = chatListViewModel
                    preparingFriendCall = true
                    settingsScope.launch {
                        try {
                        val token = uiAccessToken() ?: return@launch
                        if (authViewModel.uiState.value.authenticatedUser?.sessionId != owner.sessionId) return@launch
                        listModel.openDirectConversation(backendBaseUrl, token, peer.id) { conversation ->
                            if (authViewModel.uiState.value.authenticatedUser?.sessionId == owner.sessionId && currentRoute == origin)
                                launchCallWithPermissions(PendingCallAction(conversation.id,false,media,peer.id,peer.displayName))
                        }
                        listModel.uiState.first { !it.isOpeningDirect }
                        } finally { preparingFriendCall = false }
                    }
                }

                val openFriendChat: (vn.edu.hcmute.androidchat.feature.auth.model.User) -> Unit = { peer ->
                    val authenticated = authState.authenticatedUser
                    val originRoute = currentRoute
                    if (authenticated != null) {
                        val ownerSession = authenticated.sessionId
                        val listModel = chatListViewModel
                        val roomModel = chatRoomViewModel
                        settingsScope.launch {
                            val token = uiAccessToken()
                            if (token != null && authViewModel.uiState.value.authenticatedUser?.sessionId == ownerSession) {
                                listModel.openDirectConversation(backendBaseUrl, token, peer.id) { conversation ->
                                    if (authViewModel.uiState.value.authenticatedUser?.sessionId == ownerSession && currentRoute == originRoute) {
                                        val local=directPreferences.get(authenticated.user.id,conversation.id)
                                        if(local.deleted)directPreferences.set(authenticated.user.id,conversation.id,local.copy(deleted=false))
                                        roomReturnRoute = originRoute
                                        listModel.setActiveConversation(conversation.id)
                                        roomModel.openConversation(conversation.id, conversation.title, false,
                                            authenticated.user.id, conversation.peerUserId,
                                            conversation.isOnline, conversation.peerLastSeenAt)
                                        currentRoute = SkeletonRoute.CHAT_ROOM
                                    }
                                }
                            }
                        }
                    }
                }

                val beginSearch: (SkeletonRoute) -> Unit = { origin ->
                    contactsViewModel.cancelSearchSelection()
                    contactsViewModel.onQueryChanged("")
                    chatListViewModel.onSearchQueryChanged("")
                    searchReturnRoute = origin
                    currentRoute = SkeletonRoute.UNIFIED_SEARCH
                }
                val openConversation: (vn.edu.hcmute.androidchat.feature.chat.model.ConversationUiModel) -> Unit = { conversation ->
                                    roomReturnRoute = if (currentRoute == SkeletonRoute.UNIFIED_SEARCH) SkeletonRoute.UNIFIED_SEARCH else SkeletonRoute.CHAT_LIST
                                    val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                                    if(conversation.type==ConversationType.DIRECT) {
                                        val local=directPreferences.get(currentUserId,conversation.id)
                                        if(local.deleted)directPreferences.set(currentUserId,conversation.id,local.copy(deleted=false))
                                    }
                                    val latestPresence = conversation.peerUserId?.let {
                                        chatListViewModel.presenceForPeer(it)
                                    }
                                    chatListViewModel.setCurrentUserId(currentUserId)
                                    chatListViewModel.markConversationRead(conversation.id)
                                    chatListViewModel.setActiveConversation(conversation.id)
                                    chatRoomViewModel.openConversation(
                                        conversationId = conversation.id,
                                        title = rawListState.conversations.firstOrNull {it.id==conversation.id}?.title ?: conversation.title,
                                        isGroup = conversation.type == ConversationType.GROUP,
                                        currentUserId = currentUserId,
                                        peerUserId = conversation.peerUserId,
                                        initialPeerOnline = latestPresence?.first ?: conversation.isOnline,
                                        initialPeerLastSeenAt = latestPresence?.second ?: conversation.peerLastSeenAt
                                    )
                                    currentRoute = SkeletonRoute.CHAT_ROOM
                }
                val openSearchMessage: (vn.edu.hcmute.androidchat.feature.chat.model.MessageUiModel) -> Unit = { matchedMsg ->
                    roomReturnRoute = SkeletonRoute.UNIFIED_SEARCH
                                    val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                                    val conv = listState.conversations.firstOrNull { it.id == matchedMsg.conversationId }
                                    chatListViewModel.setCurrentUserId(currentUserId)
                                    chatListViewModel.markConversationRead(matchedMsg.conversationId)
                                    chatListViewModel.setActiveConversation(matchedMsg.conversationId)
                                    chatRoomViewModel.openConversation(
                                        conversationId = matchedMsg.conversationId,
                                        title = rawListState.conversations.firstOrNull {it.id==matchedMsg.conversationId}?.title ?: conv?.title ?: "Chat #${matchedMsg.conversationId}",
                                        isGroup = conv?.type == ConversationType.GROUP,
                                        currentUserId = currentUserId,
                                        peerUserId = conv?.peerUserId,
                                        initialPeerOnline = conv?.isOnline ?: false,
                                        initialPeerLastSeenAt = conv?.peerLastSeenAt
                                    )
                                    currentRoute = SkeletonRoute.CHAT_ROOM
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch
                                        chatRoomViewModel.loadUntilMessage(backendBaseUrl, token, currentUserId, matchedMsg.serverId ?: return@launch)
                                    }
                                }

                LaunchedEffect(roomState.conversationId) {
                    if (roomState.conversationId > 0L) {
                        notificationManager.cancelConversationNotification(roomState.conversationId)
                    }
                }

                // Auth session setup + push token registration + runtime notification permission
                LaunchedEffect(authState.authenticatedUser?.sessionId, authState.isRestoringSession, authState.authenticatedUser?.isOffline) {
                    if (authState.isRestoringSession) return@LaunchedEffect
                    val authenticated = authState.authenticatedUser
                    val currentSessionId = authenticated?.sessionId
                    if (authenticated == null) {
                        activeSessionId = null
                        currentRoute = SkeletonRoute.CHAT_LIST

                        chatListViewModel.setActiveConversation(null)
                        chatRoomViewModel.clearActiveConversation()
                        chatTransport.disconnect()
                    } else {
                        // Distinguish configuration change from fresh login or account switch:
                        // Only reset route to CHAT_LIST when a new session is established or changed.
                        if (activeSessionId == null || activeSessionId != currentSessionId) {
                            activeSessionId = currentSessionId
                            currentRoute = SkeletonRoute.CHAT_LIST
                        }
                        CallSessionRuntime.attachSession(authenticated.sessionId)
                        callViewModel.configureLifecycle(callApi, authenticated.user.id)
                        groupCallViewModel.configureLifecycle(callApi, authenticated.user.id)
                        callViewModel.attachNegotiationSignaling { conv, call, kind, target, data, negotiation ->
                            chatTransport.sendCallNegotiation(conv, call, kind, target, data, negotiation)
                        }
                        groupCallViewModel.attachNegotiationSignaling { conv, call, kind, target, data, negotiation ->
                            chatTransport.sendCallNegotiation(conv, call, kind, target, data, negotiation)
                        }
                        chatListViewModel.setCurrentUserId(authenticated.user.id)
                        groupMembersViewModel.setCurrentUserId(authenticated.user.id)
                        contactsViewModel.loadConnections()
                        if (authenticated.isOffline) {
                            chatListViewModel.onConnectionStateChanged(vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState.RECONNECTING)
                            chatListViewModel.restoreCachedConversations()
                        }
                        val token = try {
                            uiAccessToken(showFailure = false)
                        } catch (exception: kotlinx.coroutines.CancellationException) {
                            throw exception
                        } catch (_: Exception) {
                            null
                        }

                        if (!token.isNullOrBlank()) {
                            chatTransport.connect(toWebSocketUrl(backendBaseUrl), token)
                            chatListViewModel.loadConversations(backendBaseUrl, token)
                            settingsScope.launch(Dispatchers.IO) {
                                runCatching { devicePushRegistrar.register(enabled = true) }
                            }
                        } else {
                            chatTransport.connectWhenReady(toWebSocketUrl(backendBaseUrl))
                            chatListViewModel.loadConversations(backendBaseUrl, "")
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(contactsState.friends.map { it.id }.toSet(), listState.connectionState) {
                    if (listState.connectionState == WsConnectionState.CONNECTED) chatTransport.syncPresence()
                }

                // Feed friend list into GroupMembersViewModel for adding members
                LaunchedEffect(contactsState.friends) {
                    val mapped = contactsState.friends.map {
                        GroupMemberUiModel(
                            userId = it.id,
                            displayName = it.displayName,
                            avatarUrl = it.avatarUrl
                        )
                    }
                    createGroupViewModel.setContacts(mapped)
                    groupMembersViewModel.setAvailableFriends(mapped)
                }

                // Global incoming WebSocket listener for system notifications & call signaling
                LaunchedEffect(authState.authenticatedUser?.sessionId) {
                    val currentUser = authState.authenticatedUser?.user ?: return@LaunchedEffect
                    chatTransport.events.collect { event ->
                        when (event) {
                            is ChatServerEvent.FriendRequestChanged -> {
                                contactsViewModel.refreshConnections()
                                if (event.actorUserId != currentUser.id) {
                                    notificationManager.showFriendRequestNotification(event.requestId, event.status,
                                        event.eventId, currentUser.id)
                                }
                            }

                            is ChatServerEvent.MessageCreated -> {
                                val inThisRoom = isAppForeground &&
                                    currentRoute == SkeletonRoute.CHAT_ROOM &&
                                    chatRoomViewModel.uiState.value.conversationId == event.conversationId
                                if (event.senderId != currentUser.id && !inThisRoom && event.type != MessageType.SYSTEM) {
                                    val convTitle = event.senderName?.takeIf { it.isNotBlank() }
                                        ?: event.conversationTitle?.takeIf { it.isNotBlank() }
                                        ?: chatListViewModel.uiState.value.conversations
                                        .firstOrNull { it.id == event.conversationId }
                                        ?.title?.takeIf { it.isNotBlank() && it != "Chat #${event.conversationId}" }
                                        ?: contactsViewModel.uiState.value.friends.firstOrNull { it.id == event.senderId }
                                            ?.displayName?.takeIf { it.isNotBlank() }
                                        ?: getString(R.string.stable_notification_new_message)
                                    val preview = when (event.type) {
                                        MessageType.IMAGE, MessageType.VIDEO -> vn.edu.hcmute.androidchat.feature.chat.model.ChatMessageFormatter.preview(event.type, event.content, event.metadataJson, event.senderName ?: convTitle)
                                        MessageType.VOICE -> getString(R.string.notification_preview_voice)
                                        MessageType.AUDIO -> getString(R.string.notification_preview_audio)
                                        MessageType.FILE -> event.content
                                        MessageType.STICKER -> getString(R.string.notification_preview_sticker, event.content.orEmpty())
                                        MessageType.LOCATION -> getString(R.string.notification_preview_location)
                                        else -> event.content ?: getString(R.string.notification_preview_message)
                                    }
                                    notificationManager.showMessageNotification(
                                        conversationId = event.conversationId,
                                        senderName = convTitle,
                                        messagePreview = preview, eventId = "message:${event.id}", recipientUserId = currentUser.id
                                    )
                                }
                            }

                            is ChatServerEvent.Error -> {
                                if (event.requestId == callViewModel.uiState.value.callId) callViewModel.onSignalingFailure(event.message)
                            }
                            is ChatServerEvent.CallSessionChanged -> {
                                val snapshot = runCatching { CallSessionSnapshot.parse(event.snapshotJson) }.getOrNull()
                                if (snapshot != null) {
                                    receiveCallSnapshot(snapshot)
                                    if (!snapshot.isTerminal() && event.eventType in setOf("call.invite", "call.group.invite") && snapshot.callerId != currentUser.id) {
                                        notificationManager.showIncomingCallNotification(snapshot.callId,
                                            callPeerName(snapshot),
                                            snapshot.conversationId, snapshot.media == CallMedia.VIDEO,
                                            eventId = "call:${snapshot.callId}:${snapshot.revision}",
                                            recipientUserId = currentUser.id, expiresAt = snapshot.expiresAt)
                                    }
                                }
                            }
                            is ChatServerEvent.CallSignal -> {
                                if (CallSessionRuntime.owns(event.callId)) return@collect
                                if (event.callId == groupCallViewModel.uiState.value.callId) {
                                    groupCallViewModel.onIncomingSignal(applicationContext, event.conversationId, event.callId,
                                        event.signalType, event.fromUserId, event.targetUserId, event.sdpOrCandidate, event.negotiationId)
                                } else {
                                    callViewModel.onIncomingSignal(applicationContext, event.conversationId, event.callId,
                                        event.signalType, event.fromUserId, event.sdpOrCandidate, event.negotiationId)
                                }
                            }

                            else -> Unit
                        }
                    }
                }

                LaunchedEffect(pendingFriendRequestsUserId, authState.authenticatedUser?.sessionId, authState.isRestoringSession) {
                    val user = authState.authenticatedUser?.user ?: return@LaunchedEffect
                    if (authState.isRestoringSession || pendingFriendRequestsUserId == 0L) return@LaunchedEffect
                    val targetUserId = pendingFriendRequestsUserId
                    pendingFriendRequestsUserId = 0L
                    intent?.removeExtra(ChatNotificationManager.EXTRA_FRIEND_REQUESTS_USER_ID)
                    if (targetUserId == user.id) {
                        pendingNotificationConversationId = 0L
                        requestsReturnRoute = SkeletonRoute.CONTACTS
                        contactsViewModel.refreshConnections()
                        currentRoute = SkeletonRoute.FRIEND_REQUESTS
                    }
                }
                LaunchedEffect(pendingNotificationCallId, authState.authenticatedUser?.sessionId) {
                    if (authState.authenticatedUser == null) return@LaunchedEffect
                    val callId = pendingNotificationCallId ?: return@LaunchedEffect
                    pendingNotificationCallId = null
                    pendingNotificationConversationId = 0L
                    runCatching { callApi.get(callId) }.onSuccess(receiveCallSnapshot)
                        .onFailure { notificationManager.cancelNotification(callId.hashCode()) }
                }
                LaunchedEffect(listState.connectionState, authState.authenticatedUser?.sessionId) {
                    if (authState.authenticatedUser == null) return@LaunchedEffect
                    if (listState.connectionState == vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState.CONNECTED) {
                        contactsViewModel.refreshConnections()
                        if (CallSessionRuntime.currentCallId() == null) {
                            groupCallViewModel.onTransportRestored(); callViewModel.onTransportRestored()
                        }
                        runCatching { callApi.active() }.onSuccess { sessions ->
                            sessions.firstOrNull { !it.isTerminal() }?.let(receiveCallSnapshot)
                        }
                    } else {
                        if (CallSessionRuntime.currentCallId() == null) {
                            callViewModel.onTransportLost(); groupCallViewModel.onTransportLost()
                        }
                    }
                }
                LaunchedEffect(pendingNotificationConversationId, authState.authenticatedUser?.sessionId) {
                    if (pendingNotificationConversationId > 0 && authState.authenticatedUser != null && chatListViewModel.uiState.value.conversations.none { it.id == pendingNotificationConversationId }) {
                        chatListViewModel.loadConversations(backendBaseUrl, uiAccessToken().orEmpty())
                    }
                }
                // Deep-link from tapped system notification
                LaunchedEffect(pendingNotificationConversationId, listState.conversations, authState.authenticatedUser?.sessionId) {
                    val targetConvId = pendingNotificationConversationId
                    val currentUser = authState.authenticatedUser?.user ?: return@LaunchedEffect
                    val match = listState.conversations.firstOrNull { it.id == targetConvId }
                    if (targetConvId > 0L && match != null) {
                        pendingNotificationConversationId = 0L
                        val latestPresence = match.peerUserId?.let { chatListViewModel.presenceForPeer(it) }
                        chatListViewModel.setCurrentUserId(currentUser.id)
                        chatListViewModel.markConversationRead(match.id)
                        chatListViewModel.setActiveConversation(match.id)
                        chatRoomViewModel.openConversation(
                            conversationId = match.id,
                            title = match.title,
                            isGroup = match.type == ConversationType.GROUP,
                            currentUserId = currentUser.id,
                            peerUserId = match.peerUserId,
                            initialPeerOnline = latestPresence?.first ?: match.isOnline,
                            initialPeerLastSeenAt = latestPresence?.second ?: match.peerLastSeenAt
                        )
                        currentRoute = SkeletonRoute.CHAT_ROOM
                    }
                }

                if (authState.authenticatedUser == null) {
                    AuthEntryScreen(viewModel = authViewModel)
                } else {
                    BackHandler(enabled = currentRoute != SkeletonRoute.CHAT_LIST) {
                        when (currentRoute) {
                            SkeletonRoute.UNIFIED_SEARCH -> {
                                if (searchImeOpen) searchKeyboard?.hide()
                                else {
                                    contactsViewModel.cancelSearchSelection()
                                    contactsViewModel.onQueryChanged("")
                                    chatListViewModel.onSearchQueryChanged("")
                                    currentRoute = searchReturnRoute
                                }
                            }
                            SkeletonRoute.CALL -> {
                                callViewModel.end()
                                currentRoute = previousRouteBeforeCall
                            }
                            SkeletonRoute.GROUP_CALL -> {
                                groupCallViewModel.leaveCall()
                                currentRoute = previousRouteBeforeCall
                            }
                            SkeletonRoute.MEDIA_PICKER, SkeletonRoute.BATCH_MEDIA -> {
                                mediaViewModel.clear(); batchMediaViewModel.clear()
                                currentRoute = SkeletonRoute.CHAT_ROOM
                            }
                            SkeletonRoute.LOCATION_SHARE,
                            SkeletonRoute.CONVERSATION_INFO,
                            SkeletonRoute.GROUP_INFO -> currentRoute = SkeletonRoute.CHAT_ROOM
                            SkeletonRoute.OTHER_USER_PROFILE -> currentRoute = otherProfileReturnRoute
                            SkeletonRoute.GROUP_MEMBERS -> currentRoute = SkeletonRoute.GROUP_INFO
                        SkeletonRoute.CHAT_ROOM -> {
                                voiceViewModel.clear()
                                voiceMessagePlayback.stop()
                                chatListViewModel.setActiveConversation(null)
                                chatRoomViewModel.clearActiveConversation()
                                currentRoute = roomReturnRoute
                            }
                            SkeletonRoute.FRIEND_REQUESTS -> currentRoute = requestsReturnRoute
                            SkeletonRoute.PRIVACY -> if (searchImeOpen) searchKeyboard?.hide() else currentRoute = SkeletonRoute.SETTINGS
                            SkeletonRoute.MY_QR -> currentRoute = qrReturnRoute
                            SkeletonRoute.QR_SCAN -> currentRoute = qrScanReturnRoute
                            SkeletonRoute.PASSWORD_CHANGE -> {
                                authViewModel.discardPasswordDraft()
                                currentRoute = SkeletonRoute.SETTINGS
                            }
                            SkeletonRoute.ACCOUNT_MANAGER -> currentRoute = accountManagerReturnRoute
                            SkeletonRoute.PROFILE_EDIT,
                            SkeletonRoute.BIO_EDIT, SkeletonRoute.AVATAR_EDIT,
                            SkeletonRoute.APPEARANCE_LANGUAGE -> if (searchImeOpen) searchKeyboard?.hide() else currentRoute = SkeletonRoute.SETTINGS
                            SkeletonRoute.CONTACTS,
                            SkeletonRoute.PROFILE_SETTINGS -> if (searchImeOpen) searchKeyboard?.hide() else currentRoute = SkeletonRoute.CHAT_LIST
                            SkeletonRoute.PERSONAL_INFORMATION -> if (searchImeOpen) searchKeyboard?.hide() else currentRoute = SkeletonRoute.SETTINGS
                        SkeletonRoute.SETTINGS -> if (searchImeOpen) searchKeyboard?.hide() else currentRoute = SkeletonRoute.PROFILE_SETTINGS
                            SkeletonRoute.CREATE_GROUP -> currentRoute = createGroupReturnRoute
                            SkeletonRoute.CHAT_LIST -> Unit
                        }
                    }

                    val mainTab = when(currentRoute) {
                        SkeletonRoute.CHAT_LIST -> MainTab.CHATS
                        SkeletonRoute.CONTACTS -> MainTab.CONTACTS
                        SkeletonRoute.PROFILE_SETTINGS -> MainTab.PROFILE
                        else -> null
                    }
                    MainTabScaffold(mainTab, incomingRequestCount = contactsState.incomingRequests.size,
                        onScanQr = { qrReturnRoute=currentRoute;qrScanReturnRoute=currentRoute;currentRoute=SkeletonRoute.QR_SCAN }, profileTopBar = {
                        vn.edu.hcmute.androidchat.feature.settings.ui.ProfileTopBar(
                            authState.authenticatedUser?.user?.username.orEmpty(),
                            onSettings = { currentRoute = SkeletonRoute.SETTINGS },
                            onSwitchAccount = {
                                accountManagerReturnRoute = SkeletonRoute.PROFILE_SETTINGS
                                currentRoute = SkeletonRoute.ACCOUNT_MANAGER
                            })
                    }, onSelect = { tab ->
                        searchKeyboard?.hide()
                        currentRoute = when(tab) {
                            MainTab.CHATS -> SkeletonRoute.CHAT_LIST
                            MainTab.CONTACTS -> SkeletonRoute.CONTACTS
                            MainTab.PROFILE -> SkeletonRoute.PROFILE_SETTINGS
                        }
                    }, onSearch = { beginSearch(currentRoute) }, onCreateGroup = {
                        createGroupReturnRoute = currentRoute
                        contactsViewModel.loadConnections()
                        currentRoute = SkeletonRoute.CREATE_GROUP
                    }, onFriendRequests = {
                        when(currentRoute) {
                            SkeletonRoute.CHAT_LIST, SkeletonRoute.CONTACTS, SkeletonRoute.PROFILE_SETTINGS -> {
                                requestsReturnRoute = currentRoute
                                currentRoute = SkeletonRoute.FRIEND_REQUESTS
                            }
                            else -> Unit
                        }
                    }) {
                    routeStateHolder.SaveableStateProvider(currentRoute.name) {
                    when (currentRoute) {
                        SkeletonRoute.UNIFIED_SEARCH -> UnifiedSearchScreen(
                            viewModel = contactsViewModel,
                            conversations = listState.visibleConversations + directPreferences.hiddenConversationsMatching(ownerId, rawListState.conversations, rawListState.searchQuery),
                            onQueryChanged = { query ->
                                contactsViewModel.cancelSearchSelection()
                                contactsViewModel.onQueryChanged(query)
                                chatListViewModel.onSearchQueryChanged(query)
                            },
                            onBack = {
                                contactsViewModel.cancelSearchSelection()
                                contactsViewModel.onQueryChanged("")
                                chatListViewModel.onSearchQueryChanged("")
                                currentRoute = searchReturnRoute
                            },
                            onConversationClick = openConversation,
                            onFriendClick = openFriendChat,
                            onProfileClick = openUserProfile,
                            avatarBaseUrl = backendBaseUrl,
                            openingChat = listState.isOpeningDirect,
                            chatOpenError = listState.directOpenError,
                            messageResults = listState.searchMessageResults,
                            onMessageClick = openSearchMessage,
                            onSubmitSearch = {
                                contactsViewModel.searchUsers()
                                settingsScope.launch {
                                    val token = uiAccessToken() ?: return@launch
                                    chatListViewModel.searchGlobalMessages(backendBaseUrl, token, contactsState.query)
                                }
                            }
                        )
                        SkeletonRoute.CHAT_LIST -> {
                            ChatListScreen(
                                avatarBaseUrl = backendBaseUrl,
                                uiState = listState,
                                onConversationClick = openConversation,
                                onTogglePinClick = { conversation ->
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch

                                        chatListViewModel.togglePinConversation(backendBaseUrl, token, conversation.id)
                                    }
                                }
                            )
                        }

                        SkeletonRoute.OTHER_USER_PROFILE -> {
                            val peerId = otherProfileState.peerId
                            DisposableEffect(lifecycleOwner,peerId) {
                                val observer=LifecycleEventObserver { _,event ->
                                    if(event==Lifecycle.Event.ON_RESUME && peerId!=null) {
                                        authState.authenticatedUser?.user?.id?.let { otherProfile.open(peerId,it,otherProfile.state.value.discoveryToken,otherProfile.state.value.friendRequestAllowed) }
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }
                            vn.edu.hcmute.androidchat.feature.settings.ui.OtherUserProfileScreen(
                                otherProfileState,backendBaseUrl,
                                onBack={ currentRoute=otherProfileReturnRoute },
                                onRetry={ if(peerId!=null) authState.authenticatedUser?.user?.id?.let { otherProfile.open(peerId,it,otherProfile.state.value.discoveryToken,otherProfile.state.value.friendRequestAllowed) } },
                                connections=contactsState,
                                onMessage=openFriendChat,
                                onAddFriend={ if(peerId!=null) contactsViewModel.sendFriendRequest(peerId,otherProfile.state.value.discoveryToken) },
                                onAccept={ contactsState.incomingRequests.firstOrNull {it.sender.id==peerId}?.let {contactsViewModel.acceptRequest(it.id)} },
                                onReject={ contactsState.incomingRequests.firstOrNull {it.sender.id==peerId}?.let {contactsViewModel.rejectRequest(it.id)} },
                                onCancelRequest={ contactsState.outgoingRequests.firstOrNull {it.recipient.id==peerId}?.let {contactsViewModel.cancelRequest(it.id)} },
                                onVoiceCall={callFriend(it,CallMedia.AUDIO)}, onVideoCall={callFriend(it,CallMedia.VIDEO)},
                                onBlock=contactsViewModel::blockUser,
                                onUnblock={ if(peerId!=null) contactsViewModel.unblockUser(peerId) },
                                onReloadConnections=contactsViewModel::refreshConnections,
                                openingChat=listState.isOpeningDirect || preparingFriendCall,
                                chatOpenError=listState.directOpenError
                            )
                        }
                            SkeletonRoute.CONVERSATION_INFO -> {
                            val peer = (contactsState.friends + contactsState.users + contactsState.recentContacts)
                                .firstOrNull { it.id == roomState.peerUserId }
                            LaunchedEffect(roomState.conversationId,roomState.peerUserId) {
                                val peerId=roomState.peerUserId;val owner=authState.authenticatedUser?.user?.id
                                if(!roomState.isGroup && peerId!=null && owner!=null && peerId>0 && peerId!=owner)otherProfile.open(peerId,owner)
                            }
                            val resolvedPeer=otherProfileState.profile?.user?.takeIf {it.id==roomState.peerUserId && !otherProfileState.loading && !otherProfileState.failed}
                            LaunchedEffect(ownerId,roomState.conversationId,roomState.peerUserId) {
                                val owner=ownerId;val target=roomState.peerUserId
                                if(owner!=null && target!=null && target!=owner && roomState.conversationId>0)directInfo.open(owner,target,roomState.conversationId)
                            }
                            vn.edu.hcmute.androidchat.feature.chat.ui.DirectInfoScreen(
                                name=rawRoomState.conversationTitle,avatar=resolvedPeer?.avatarUrl ?: peer?.avatarUrl,baseUrl=backendBaseUrl,vm=directInfo,
                                onBack={currentRoute=SkeletonRoute.CHAT_ROOM},
                                onSearch={openRoomSearch=true;currentRoute=SkeletonRoute.CHAT_ROOM},
                                wallpaper=activeWallpaper,onWallpaper=changeWallpaper,
                                onOpen={message->openAttachmentMessage(message,settingsScope,context) {error->android.widget.Toast.makeText(context,error,android.widget.Toast.LENGTH_LONG).show()}},
                                onLink={url->runCatching {this@MainActivity.startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))}.onFailure {android.widget.Toast.makeText(context,getString(R.string.ui19_error),android.widget.Toast.LENGTH_LONG).show()}},
                                onBlocksChanged={contactsViewModel.loadConnections()},
                                onGroup=openConversation,onDeleted={chatListViewModel.setActiveConversation(null);chatRoomViewModel.clearActiveConversation();currentRoute=SkeletonRoute.CHAT_LIST},
                                onProfile=if(!roomState.isGroup && roomState.peerUserId != null && roomState.peerUserId != authState.authenticatedUser?.user?.id) ({
                                        val peerId=roomState.peerUserId
                                        val ownerId=authState.authenticatedUser?.user?.id
                                        if(currentRoute==SkeletonRoute.CONVERSATION_INFO && peerId!=null && ownerId!=null && peerId>0 && peerId!=ownerId) {
                                            searchKeyboard?.hide()
                                            otherProfileReturnRoute=SkeletonRoute.CONVERSATION_INFO
                                            otherProfile.open(peerId,ownerId)
                                            currentRoute=SkeletonRoute.OTHER_USER_PROFILE
                                        }
                                    }) else null
                            )
                        }

                        SkeletonRoute.CHAT_ROOM -> {
                            val voiceState by voiceViewModel.uiState.collectAsState()
                            var hasMicPermission by remember {
                                mutableStateOf(
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                )
                            }
                            val micPermissionLauncher = rememberLauncherForActivityResult(
                                contract = ActivityResultContracts.RequestPermission()
                            ) { granted ->
                                hasMicPermission = granted
                                if (granted) {
                                    voiceViewModel.startRecording()
                                }
                            }
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            LaunchedEffect(voiceState.phase, voiceState.attachment) {
                                val attachment = voiceState.attachment
                                if (voiceState.phase == VoicePhase.SENT && attachment != null) {
                                    val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                    chatRoomViewModel.queueOutgoingVoiceMessage(
                                        currentUserId = currentUserId,
                                        mediaId = attachment.mediaId,
                                        durationMs = attachment.durationMs,
                                        createdAtLabel = nowLabel,
                                        isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED
                                    )
                                    voiceViewModel.clear()
                                }
                            }
                            LaunchedEffect(roomState.conversationId, authState.authenticatedUser?.sessionId) {
                                if (roomState.conversationId > 0L) {
                                    chatRoomViewModel.loadInitialHistory(
                                        baseUrl = backendBaseUrl,
                                        accessToken = "",
                                        currentUserId = currentUserId
                                    )
                                }
                            }
                            val receivedVoiceState by voiceMessagePlayback.state.collectAsState()
                            val playingVoiceMessageId = receivedVoiceState.messageId.takeIf { receivedVoiceState.playing }
                            var playingVoicePositionMs by remember { mutableStateOf(0L) }
                            var playingVoiceDurationMs by remember { mutableStateOf(0L) }
                            var voiceStatusMessage by remember { mutableStateOf<String?>(null) }
                            val noAudioMessage = stringResource(R.string.chat_voice_no_audio)
                            val playFailedMessage = stringResource(R.string.chat_voice_play_failed)
                            LaunchedEffect(receivedVoiceState.messageId) {
                                if (receivedVoiceState.messageId == null) {
                                    playingVoicePositionMs = 0L
                                    playingVoiceDurationMs = 0L
                                    return@LaunchedEffect
                                }
                                while (isActive && voiceMessagePlayback.state.value.messageId != null) {
                                    playingVoicePositionMs = voiceMessagePlayback.positionMs()
                                    val duration = voiceMessagePlayback.durationMs()
                                    if (duration > 0L) {
                                        playingVoiceDurationMs = duration
                                    }
                                    delay(150L)
                                }
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                ChatRoomScreen(
                                    avatarBaseUrl = backendBaseUrl,
                                    onNoticeShown = chatRoomViewModel::consumeNotice,
                                    uiState = roomState,
                                    onConversationInfoClick = { if(currentRoute==SkeletonRoute.CHAT_ROOM){searchKeyboard?.hide();currentRoute=SkeletonRoute.CONVERSATION_INFO} },
                                    openSearchOnEntry=openRoomSearch, onSearchEntryConsumed={openRoomSearch=false},
                                    onNavigateToMessage = { id -> lifecycleScope.launch { uiAccessToken()?.let { token ->
                                        chatRoomViewModel.loadUntilMessage(backendBaseUrl, token, authState.authenticatedUser!!.user.id, id) } } },
                                    onLoadMoreSearch = { lifecycleScope.launch { uiAccessToken()?.let { token -> chatRoomViewModel.loadMoreSearch(backendBaseUrl, token) } } },
                                    onBackClick = {
                                        voiceViewModel.clear()
                                        voiceMessagePlayback.stop()
                                        playingVoicePositionMs = 0L
                                        playingVoiceDurationMs = 0L
                                        voiceStatusMessage = null
                                        chatListViewModel.setActiveConversation(null)
                                        chatRoomViewModel.clearActiveConversation()
                                        currentRoute = roomReturnRoute
                                    },
                                    onDraftChange = chatRoomViewModel::onDraftChanged,
                                    onSendClick = {
                                        if (roomState.editingMessage != null) {
                                            settingsScope.launch {
                                                val token = uiAccessToken() ?: return@launch

                                                chatRoomViewModel.submitEdit(backendBaseUrl, token)
                                            }
                                        } else {
                                            val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                            chatRoomViewModel.queueOutgoingTextMessage(
                                                currentUserId = currentUserId,
                                                createdAtLabel = nowLabel,
                                                isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED
                                            )
                                        }
                                    },
                                    onAttachMediaClick = {
                                        mediaViewModel.clear()
                                        batchMediaViewModel.clear()
                                        currentRoute = SkeletonRoute.MEDIA_PICKER
                                    },
                                    voiceState = voiceState,
                                    hasMicrophonePermission = hasMicPermission,
                                    onRequestMicrophonePermission = {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    },
                                    onStartVoiceRecording = {
                                        voiceStatusMessage = null
                                        voiceMessagePlayback.stop()
                                        voiceViewModel.startRecording()
                                    },
                                    onStopVoiceRecording = voiceViewModel::stopRecording,
                                    onCancelVoiceRecording = voiceViewModel::interrupt,
                                    onToggleVoicePlayback = voiceViewModel::togglePlayback,
                                    onSendVoice = { voiceViewModel.upload(roomState.conversationId) },
                                    onDiscardVoice = voiceViewModel::clear,
                                    playingVoiceMessageId = playingVoiceMessageId,
                                    playingVoicePositionMs = playingVoicePositionMs,
                                    playingVoiceDurationMs = playingVoiceDurationMs,
                                    voiceStatusMessage = if (receivedVoiceState.failed) playFailedMessage else voiceStatusMessage,
                                    onPlayVoiceMessage = { message ->
                                        voiceStatusMessage = null
                                        val mediaId = message.mediaRef ?: extractVoiceMediaId(message.content)
                                        if (mediaId == null) voiceStatusMessage = noAudioMessage
                                        else voiceMessagePlayback.toggle(message.localId) { downloadVoiceFileIfNeeded(mediaId) }
                                    },
                                    availableConversations = listState.conversations,
                                    wallpaperColorArgb = activeWallpaper.takeUnless { it == ChatWallpaper.DEFAULT }?.backgroundColorHex,
                                    onToggleReaction = { messageId, emoji ->
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.toggleReaction(backendBaseUrl, token, messageId, emoji)
                                        }
                                    },
                                    onStartReply = chatRoomViewModel::setReplyingTo,
                                    onCancelReply = { chatRoomViewModel.setReplyingTo(null) },
                                    onStartEdit = chatRoomViewModel::startEditing,
                                    onCancelEdit = { chatRoomViewModel.startEditing(null) },
                                    onSubmitEdit = {
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.submitEdit(backendBaseUrl, token)
                                        }
                                    },
                                    onForwardMessage = { sourceMsgId, targetConvId ->
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.forwardMessage(
                                                baseUrl = backendBaseUrl,
                                                accessToken = token,
                                                sourceMessageId = sourceMsgId,
                                                targetConversationId = targetConvId
                                            ) {
                                                Toast.makeText(context, getString(R.string.chat_message_forwarded), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    onTogglePinMessage = { messageId, currentlyPinned ->
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            if (currentlyPinned) {
                                                chatRoomViewModel.unpinMessage(backendBaseUrl, token, messageId)
                                            } else {
                                                chatRoomViewModel.pinMessage(backendBaseUrl, token, messageId)
                                            }
                                        }
                                    },
                                    onRecallMessage = { messageId ->
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.recallMessage(backendBaseUrl, token, messageId)
                                        }
                                    },
                                    onDeleteMessage = { messageId ->
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.deleteMessage(backendBaseUrl, token, messageId)
                                        }
                                    },
                                    onRetryMessage = chatRoomViewModel::retryMessage,
                                    onCancelFailedMessage = chatRoomViewModel::cancelFailedMessage,
                                    onSearchQueryChange = { query ->
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.searchInConversation(backendBaseUrl, token, query)
                                        }
                                    },
                                    onClearSearch = chatRoomViewModel::clearSearch,
                                    onLoadOlderHistory = {
                                        settingsScope.launch {
                                            val token = uiAccessToken() ?: return@launch

                                            chatRoomViewModel.loadOlderHistory(backendBaseUrl, token, currentUserId)
                                        }
                                    },
                                    onOpenMediaClick = { message ->
                                        openAttachmentMessage(message, settingsScope, context) { errorMsg ->
                                            Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onOpenLocationClick = { message ->
                                        val attachment = parseLocationAttachment(message)
                                        if (attachment == null) {
                                            Toast.makeText(context, getString(R.string.location_error_invalid_coordinates), Toast.LENGTH_SHORT).show()
                                        } else {
                                            runCatching {
                                                context.startActivity(attachment.toMapIntent())
                                            }.onFailure {
                                                Toast.makeText(context, getString(R.string.location_error_no_map_app), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    mediaPreviewLoader = { mediaId, mod ->
                                        AuthenticatedImagePreview(mediaId = mediaId, modifier = mod)
                                    },
                                    onAttachBatchMediaClick = {
                                        batchMediaViewModel.clear()
                                        currentRoute = SkeletonRoute.BATCH_MEDIA
                                    },
                                    onAttachLocationClick = { currentRoute = SkeletonRoute.LOCATION_SHARE },
                                    onOpenStickerClick = { showStickerSheet = true },
                                    onJoinGroupCall = {
                                        roomState.activeGroupCall?.let { call ->
                                            launchCallWithPermissions(PendingCallAction(roomState.conversationId, true, call.media,
                                                null, roomState.conversationTitle, call.activeParticipantIds, call.callId))
                                        }
                                    },
                                    canDirectCall = contactsState.relationshipTo(roomState.peerUserId ?: 0) == ContactRelationship.FRIEND,
                                    onVoiceCallClick = {
                                        val resolvedPeerId = roomState.peerUserId
                                            ?: listState.conversations.firstOrNull { it.id == roomState.conversationId }?.peerUserId
                                        launchCallWithPermissions(
                                            PendingCallAction(
                                                conversationId = roomState.conversationId,
                                                isGroup = roomState.isGroup,
                                                media = CallMedia.AUDIO,
                                                peerUserId = resolvedPeerId,
                                                title = roomState.conversationTitle,
                                                initialParticipants = roomState.memberNamesByUserId.keys
                                            )
                                        )
                                    },
                                    onVideoCallClick = {
                                        val resolvedPeerId = roomState.peerUserId
                                            ?: listState.conversations.firstOrNull { it.id == roomState.conversationId }?.peerUserId
                                        launchCallWithPermissions(
                                            PendingCallAction(
                                                conversationId = roomState.conversationId,
                                                isGroup = roomState.isGroup,
                                                media = CallMedia.VIDEO,
                                                peerUserId = resolvedPeerId,
                                                title = roomState.conversationTitle,
                                                initialParticipants = roomState.memberNamesByUserId.keys
                                            )
                                        )
                                    },
                                    onGroupMembersClick = {
                                        if(currentRoute==SkeletonRoute.CHAT_ROOM && roomState.isGroup && roomState.conversationId>0) {
                                            searchKeyboard?.hide();currentRoute=SkeletonRoute.GROUP_INFO
                                        }
                                    },
                                    onWallpaperClick = { showWallpaperSheet = true }
                                )

                                if (showStickerSheet) {
                                    ModalBottomSheet(onDismissRequest = { showStickerSheet = false }) {
                                        StickerPickerScreen(
                                            onStickerSelected = { stickerAttachment ->
                                                val found = vn.edu.hcmute.androidchat.feature.media.sticker.StickerCatalog
                                                    .find(stickerAttachment.stickerId)
                                                val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                                chatRoomViewModel.queueOutgoingStickerMessage(
                                                    currentUserId = currentUserId,
                                                    stickerId = stickerAttachment.stickerId,
                                                    unicode = found?.unicode ?: stickerAttachment.stickerId,
                                                    label = found?.label.orEmpty(),
                                                    createdAtLabel = nowLabel,
                                                    isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED
                                                )
                                                showStickerSheet = false
                                            },
                                            onClose = { showStickerSheet = false }
                                        )
                                    }
                                }

                                if (showWallpaperSheet) {
                                    ModalBottomSheet(onDismissRequest = { showWallpaperSheet = false }) {
                                        WallpaperPickerScreen(
                                            selected = activeWallpaper,
                                            onSelected = { picked ->
                                                changeWallpaper(picked)
                                                showWallpaperSheet = false
                                            },
                                            onDismiss = { showWallpaperSheet = false }
                                        )
                                    }
                                }
                            }
                        }

                        SkeletonRoute.CREATE_GROUP -> {
                            val groupState by createGroupViewModel.uiState.collectAsState()
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            CreateGroupScreen(
                                uiState = groupState,
                                onBackClick = { currentRoute = createGroupReturnRoute },
                                onGroupNameChange = createGroupViewModel::onGroupNameChanged,
                                onToggleMember = createGroupViewModel::toggleMemberSelection,
                                onSubmitClick = {
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch

                                        createGroupViewModel.submitCreateGroup(
                                            baseUrl = backendBaseUrl,
                                            accessToken = token
                                        ) { created ->
                                            roomReturnRoute = createGroupReturnRoute
                                            chatListViewModel.setCurrentUserId(currentUserId)
                                            chatListViewModel.loadConversations(backendBaseUrl, token)
                                            chatListViewModel.markConversationRead(created.id)
                                            chatListViewModel.setActiveConversation(created.id)
                                            chatRoomViewModel.openConversation(
                                                conversationId = created.id,
                                                title = created.title,
                                                isGroup = true,
                                                currentUserId = currentUserId
                                            )
                                            currentRoute = SkeletonRoute.CHAT_ROOM
                                        }
                                    }
                                }
                            )
                        }

                        SkeletonRoute.GROUP_INFO -> {
                            val infoState by groupMembersViewModel.uiState.collectAsState()
                            val groupId=roomState.conversationId
                            LaunchedEffect(ownerId, groupId) {
                                if (ownerId != null && groupId > 0) directInfo.openVisibility(ownerId, groupId)
                            }
                            var infoEntered by remember(groupId){mutableStateOf(false)}
                            var infoEntryFailed by remember(groupId){mutableStateOf(false)}
                            val owner=authState.authenticatedUser
                            val refreshInfo:()->Unit={
                                infoEntered=false;infoEntryFailed=false
                                settingsScope.launch {
                                    try {
                                    val token=uiAccessToken()
                                    if(owner!=null && token!=null && authViewModel.uiState.value.authenticatedUser?.sessionId==owner.sessionId && groupId>0 && roomState.isGroup) {
                                        groupMembersViewModel.setCurrentUserId(owner.user.id)
                                        groupMembersViewModel.loadMembers(backendBaseUrl,token,groupId)
                                        infoEntered=true
                                    }else infoEntryFailed=true
                                    }catch(cancel:kotlinx.coroutines.CancellationException){throw cancel}
                                    catch(_:Exception){infoEntryFailed=true}
                                }
                            }
                            DisposableEffect(lifecycleOwner,groupId) {
                                val observer=LifecycleEventObserver {_,event ->if(event==Lifecycle.Event.ON_RESUME)refreshInfo()}
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose {lifecycleOwner.lifecycle.removeObserver(observer)}
                            }
                            val scoped=if(infoEntered && infoState.conversationId==groupId)infoState else vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState(isLoading=!infoEntryFailed,errorMessage=if(infoEntryFailed)"error_load" else null)
                            vn.edu.hcmute.androidchat.feature.groups.ui.GroupInfoScreen(roomState.conversationTitle,scoped,roomState.messages.filter {it.conversationId==groupId},
                                {currentRoute=SkeletonRoute.CHAT_ROOM},
                                {if(currentRoute==SkeletonRoute.GROUP_INFO){openGroupAdd=false;currentRoute=SkeletonRoute.GROUP_MEMBERS}},
                                {chatRoomViewModel.clearSearch();openRoomSearch=true;currentRoute=SkeletonRoute.CHAT_ROOM},
                                {if(currentRoute==SkeletonRoute.GROUP_INFO && scoped.canManageMembers){openGroupAdd=true;currentRoute=SkeletonRoute.GROUP_MEMBERS}},refreshInfo,
                                avatarUrl=listState.conversations.firstOrNull {it.id==groupId}?.avatarUrl,avatarBaseUrl=backendBaseUrl,
                                onRename={name -> groupMembersViewModel.renameGroup(backendBaseUrl,groupId,name){ updated ->
                                    chatRoomViewModel.updateGroupTitle(groupId,updated)
                                    settingsScope.launch { chatListViewModel.loadConversations(backendBaseUrl,uiAccessToken().orEmpty()) }
                                }},notificationSettings=directPreferences.get(requireNotNull(ownerId),groupId),
                                visibilityViewModel=directInfo,
                                onHidden={notificationManager.cancelConversationNotification(groupId)},
                                onNotificationChange={updated ->
                                    directInfo.updateSettings { updated }
                                    if(!updated.messagesEnabled())notificationManager.cancelConversationNotification(groupId)
                                })
                        }
                        SkeletonRoute.GROUP_MEMBERS -> {
                            val membersState by groupMembersViewModel.uiState.collectAsState()
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            LaunchedEffect(membersState.hasLeftGroup) {
                                if (membersState.hasLeftGroup) {
                                    val token = uiAccessToken()
                                    if (!token.isNullOrBlank()) {
                                        chatListViewModel.loadConversations(backendBaseUrl, token)
                                    }
                                    chatListViewModel.setActiveConversation(null)
                                    chatRoomViewModel.clearActiveConversation()
                                    currentRoute = SkeletonRoute.CHAT_LIST
                                }
                            }
                            GroupMembersScreen(
                                uiState = membersState,
                                groupTitle = roomState.conversationTitle,
                                openAddOnEntry=openGroupAdd,onAddEntryConsumed={openGroupAdd=false},
                                onBackClick = { openGroupAdd=false; currentRoute = SkeletonRoute.GROUP_INFO },
                                onAddMembersClick = { userIds ->
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch

                                        groupMembersViewModel.addMembers(
                                            backendBaseUrl,
                                            token,
                                            roomState.conversationId,
                                            userIds
                                        )
                                    }
                                },
                                onUpdateRoleClick = { targetUserId, newRole ->
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch

                                        groupMembersViewModel.updateRole(
                                            backendBaseUrl,
                                            token,
                                            roomState.conversationId,
                                            targetUserId,
                                            newRole
                                        )
                                    }
                                },
                                onRemoveMemberClick = { targetUserId ->
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch

                                        groupMembersViewModel.removeMember(
                                            backendBaseUrl,
                                            token,
                                            roomState.conversationId,
                                            targetUserId
                                        )
                                    }
                                },
                                onLeaveGroupClick = {
                                    settingsScope.launch {
                                        val token = uiAccessToken() ?: return@launch

                                        groupMembersViewModel.leaveGroup(
                                            baseUrl = backendBaseUrl,
                                            accessToken = token,
                                            conversationId = roomState.conversationId,
                                            currentUserId = currentUserId
                                        ) {
                                            chatListViewModel.loadConversations(backendBaseUrl, token)
                                            chatListViewModel.setActiveConversation(null)
                                            chatRoomViewModel.clearActiveConversation()
                                            currentRoute = SkeletonRoute.CHAT_LIST
                                        }
                                    }
                                },
                                onAddMemberQueryChange = groupMembersViewModel::onAddMemberQueryChanged,
                                onClearError = groupMembersViewModel::clearError
                            )
                        }

                        SkeletonRoute.CONTACTS -> ContactsSearchScreen(
                            viewModel = contactsViewModel,
                            onBackClick = { currentRoute = SkeletonRoute.CHAT_LIST },
                            onFriendClick = openFriendChat,
                            onProfileClick = openUserProfile,
                            onVoiceCall = { callFriend(it, CallMedia.AUDIO) },
                            onVideoCall = { callFriend(it, CallMedia.VIDEO) },
                            initialSection = ContactsSection.FRIENDS,
                            presenceByUserId = peerPresence,
                            showBack = false,
                            avatarBaseUrl = backendBaseUrl,
                            openingChat = listState.isOpeningDirect,
                            chatOpenError = listState.directOpenError,
                        )

                        SkeletonRoute.FRIEND_REQUESTS -> ContactsSearchScreen(
                            viewModel = contactsViewModel,
                            initialSection = ContactsSection.REQUESTS,
                            onProfileClick = openUserProfile,
                            onBackClick = { currentRoute = requestsReturnRoute },
                            avatarBaseUrl = backendBaseUrl
                        )
                        SkeletonRoute.PRIVACY -> vn.edu.hcmute.androidchat.feature.settings.ui.CommunicationPrivacyScreen(
                            profileToolsState,contactsViewModel,backendBaseUrl,profileTools::patch,profileTools::unblock,profileTools::load,
                            {currentRoute=SkeletonRoute.SETTINGS},onProfileClick=openUserProfile)
                        SkeletonRoute.PROFILE_SETTINGS -> vn.edu.hcmute.androidchat.feature.settings.ui.ProfileScreen(
                            user = authState.authenticatedUser?.user, avatarBaseUrl = backendBaseUrl, personalFields = personalInfoState.saved
                        )
                        SkeletonRoute.PERSONAL_INFORMATION -> {
                            LaunchedEffect(personalInfoState.savedSuccessfully) {
                                if(personalInfoState.savedSuccessfully) {
                                    android.widget.Toast.makeText(this@MainActivity, getString(R.string.ui14_saved), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            vn.edu.hcmute.androidchat.feature.settings.ui.EditPersonalInformationScreen(
                                personalInfoState,personalInformation::edit,
                                personalInformation::save,
                                { currentRoute=SkeletonRoute.SETTINGS }, onRetry=personalInformation::load)
                        }
                        SkeletonRoute.SETTINGS -> vn.edu.hcmute.androidchat.feature.settings.ui.SettingsScreen(
                            displayName = authState.authenticatedUser?.user?.displayName
                                ?.takeIf { it.isNotBlank() }
                                ?: authState.authenticatedUser?.user?.username.orEmpty(),
                            uiState = authState,
                            onBackClick = { currentRoute = SkeletonRoute.PROFILE_SETTINGS },
                            onPersonalInformationClick = { personalInformation.load(); currentRoute = SkeletonRoute.PERSONAL_INFORMATION },
                            onAvatarClick = { avatarEditorVisit++; authViewModel.discardProfileDraft(); profileTools.load(); currentRoute = SkeletonRoute.AVATAR_EDIT },
                            onBioClick = { authViewModel.discardProfileDraft(); currentRoute = SkeletonRoute.BIO_EDIT },
                            onPrivacyClick = { profileTools.load(); currentRoute = SkeletonRoute.PRIVACY },
                            onQrClick = { qrReturnRoute=SkeletonRoute.SETTINGS;currentRoute=SkeletonRoute.MY_QR },
                            onNameClick = { authViewModel.discardProfileDraft(); currentRoute=SkeletonRoute.PROFILE_EDIT },
                            onAppearanceLanguageClick = { currentRoute = SkeletonRoute.APPEARANCE_LANGUAGE },
                            onPasswordClick = { authViewModel.discardPasswordDraft(); currentRoute = SkeletonRoute.PASSWORD_CHANGE },
                            onAccountsClick = {
                                accountManagerReturnRoute = SkeletonRoute.SETTINGS
                                currentRoute = SkeletonRoute.ACCOUNT_MANAGER
                            },
                            onLogout = {
                                settingsScope.launch(Dispatchers.IO) {
                                    runCatching { devicePushRegistrar.unregister() }
                                }
                                authViewModel.logout()
                            }
                        )
                        SkeletonRoute.PASSWORD_CHANGE -> vn.edu.hcmute.androidchat.feature.auth.ui.PasswordScreen(
                            authViewModel,false,{ authViewModel.discardPasswordDraft(); currentRoute=SkeletonRoute.SETTINGS })
                        SkeletonRoute.ACCOUNT_MANAGER -> vn.edu.hcmute.androidchat.feature.auth.ui.AccountManagerScreen(
                            authViewModel,{ currentRoute = accountManagerReturnRoute },
                            onSelect={ id -> authViewModel.selectAccount(id) },
                            onAdd=authViewModel::addAccount)
                        SkeletonRoute.PROFILE_EDIT, SkeletonRoute.BIO_EDIT -> vn.edu.hcmute.androidchat.feature.settings.ui.TextProfileEditor(
                            authState,currentRoute==SkeletonRoute.BIO_EDIT,
                            if(currentRoute==SkeletonRoute.BIO_EDIT)authViewModel::onProfileBioChanged else authViewModel::onProfileDisplayNameChanged,
                            authViewModel::saveProfile,{currentRoute=SkeletonRoute.SETTINGS})
                        SkeletonRoute.AVATAR_EDIT -> key(avatarEditorVisit) { vn.edu.hcmute.androidchat.feature.settings.ui.AvatarEditor(
                            authState,profileToolsState.history,backendBaseUrl,authViewModel::uploadAvatar,authViewModel::selectPreviousAvatar,
                            authViewModel::saveProfile,{currentRoute=SkeletonRoute.SETTINGS},profileToolsState.loading,profileToolsState.failed,profileTools::load) }
                        SkeletonRoute.MY_QR -> authState.authenticatedUser?.user?.let { owner ->
                            vn.edu.hcmute.androidchat.feature.settings.ui.MyQrScreen(owner,backendBaseUrl,profileToolsState,
                                {payload ->profileTools.resolveUser(payload) {resolved ->
                                    val target=resolved.id
                                    if(target==owner.id)currentRoute=SkeletonRoute.PROFILE_SETTINGS
                                    else {otherProfileReturnRoute=SkeletonRoute.MY_QR;otherProfile.open(target,owner.id,resolved.discoveryToken,friendRequestAllowed=resolved.discoveryToken!=null);currentRoute=SkeletonRoute.OTHER_USER_PROFILE}
                                }},{currentRoute=qrReturnRoute},onScan={qrScanReturnRoute=SkeletonRoute.MY_QR;currentRoute=SkeletonRoute.QR_SCAN})
                        }
                        SkeletonRoute.QR_SCAN -> authState.authenticatedUser?.user?.let { owner ->
                            vn.edu.hcmute.androidchat.feature.settings.qr.QrScannerScreen(
                                onBack={currentRoute=qrScanReturnRoute},
                                onResult={payload ->
                                    currentRoute=SkeletonRoute.MY_QR
                                    profileTools.resolveUser(payload) {resolved ->
                                    val target=resolved.id
                                        if(target==owner.id)currentRoute=SkeletonRoute.PROFILE_SETTINGS
                                        else {otherProfileReturnRoute=SkeletonRoute.MY_QR;otherProfile.open(target,owner.id,resolved.discoveryToken,friendRequestAllowed=resolved.discoveryToken!=null);currentRoute=SkeletonRoute.OTHER_USER_PROFILE}
                                    }
                                })
                        }
                        SkeletonRoute.APPEARANCE_LANGUAGE -> vn.edu.hcmute.androidchat.feature.settings.ui.AppearanceLanguageScreen(
                            themePreference = themePreference,
                            onThemePreferenceChanged = { preference ->
                                lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    withContext(Dispatchers.IO) { appSettingsStore.setThemePreference(preference) }
                                }
                            },
                            languagePreference = languagePreference,
                            onLanguagePreferenceChanged = { preference ->
                                lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    withContext(Dispatchers.IO) { appSettingsStore.setLanguagePreference(preference) }
                                }
                            },
                            onBackClick = { currentRoute = SkeletonRoute.SETTINGS }
                        )

                        SkeletonRoute.MEDIA_PICKER -> {
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            val attachmentConversationId = remember { roomState.conversationId }
                            MediaPickerScreen(
                                viewModel = mediaViewModel,
                                batchViewModel = batchMediaViewModel,
                                onPhotosUploaded = photos@ { items ->
                                    if (chatRoomViewModel.uiState.value.conversationId != attachmentConversationId || authViewModel.uiState.value.authenticatedUser?.user?.id != currentUserId) return@photos
                                    val batchId = java.util.UUID.randomUUID().toString()
                                    items.forEach { (uploaded, selected) ->
                                        chatRoomViewModel.queueOutgoingMediaMessage(
                                            currentUserId = currentUserId,
                                            mediaId = uploaded.mediaId,
                                            fileName = uploaded.fileName.ifBlank { selected.name },
                                            mimeType = uploaded.mimeType,
                                            byteSize = uploaded.byteSize,
                                            createdAtLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                                            isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED,
                                            imageCount = items.size,
                                            batchId = batchId
                                        )
                                    }
                                    batchMediaViewModel.clear()
                                    currentRoute = SkeletonRoute.CHAT_ROOM
                                },
                                conversationId = attachmentConversationId,
                                onBackClick = { mediaViewModel.clear(); batchMediaViewModel.clear(); currentRoute = SkeletonRoute.CHAT_ROOM },
                                onMediaUploaded = media@ { uploaded, selected ->
                                    if (chatRoomViewModel.uiState.value.conversationId != attachmentConversationId || authViewModel.uiState.value.authenticatedUser?.user?.id != currentUserId) return@media
                                    val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                    chatRoomViewModel.queueOutgoingMediaMessage(
                                        currentUserId = currentUserId,
                                        mediaId = uploaded.mediaId,
                                        fileName = uploaded.fileName.ifBlank { selected.name },
                                        mimeType = uploaded.mimeType,
                                        byteSize = uploaded.byteSize,
                                        createdAtLabel = nowLabel,
                                        isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED,
                                        durationMs = selected.durationMs
                                    )
                                    mediaViewModel.clear()
                                    currentRoute = SkeletonRoute.CHAT_ROOM
                                }
                            )
                        }

                        SkeletonRoute.BATCH_MEDIA -> {
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            BatchMediaScreen(
                                viewModel = batchMediaViewModel,
                                conversationId = roomState.conversationId,
                                onBackClick = { currentRoute = SkeletonRoute.CHAT_ROOM },
                                onSendUploaded = { items ->
                                    val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                    val connected = roomState.connectionState == WsConnectionState.CONNECTED
                                    items.forEach { (uploaded, selected) ->
                                        chatRoomViewModel.queueOutgoingMediaMessage(
                                            currentUserId = currentUserId,
                                            mediaId = uploaded.mediaId,
                                            fileName = uploaded.fileName.ifBlank { selected.name },
                                            mimeType = uploaded.mimeType,
                                            byteSize = uploaded.byteSize,
                                            createdAtLabel = nowLabel,
                                            isTransportConnected = connected
                                        )
                                    }
                                    batchMediaViewModel.clear()
                                    currentRoute = SkeletonRoute.CHAT_ROOM
                                }
                            )
                        }

                        SkeletonRoute.LOCATION_SHARE -> {
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            LocationShareScreen(
                                context = context,
                                onBackClick = { currentRoute = SkeletonRoute.CHAT_ROOM },
                                onLocationSelected = { loc ->
                                    val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                    chatRoomViewModel.queueOutgoingLocationMessage(
                                        currentUserId = currentUserId,
                                        latitude = loc.latitude,
                                        longitude = loc.longitude,
                                        label = loc.label,
                                        createdAtLabel = nowLabel,
                                        isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED
                                    )
                                    currentRoute = SkeletonRoute.CHAT_ROOM
                                }
                            )
                        }

                        SkeletonRoute.CALL -> {
                            CallScreen(
                                viewModel = callViewModel,
                                avatarBaseUrl = backendBaseUrl,
                                peerAvatarUrl = (contactsState.friends + contactsState.users + contactsState.recentContacts)
                                    .firstOrNull { it.id == callState.peerId }?.avatarUrl
                                    ?: listState.conversations.firstOrNull { it.peerUserId == callState.peerId }?.avatarUrl
                                    ?: otherProfileState.profile?.user?.takeIf { it.id == callState.peerId }?.avatarUrl,
                                localAvatarUrl = authState.authenticatedUser?.user?.avatarUrl,
                                localName = authState.authenticatedUser?.user?.displayName.orEmpty(),
                                onCallEnded = {
                                    currentRoute = previousRouteBeforeCall
                                }
                            )
                        }

                        SkeletonRoute.GROUP_CALL -> {
                            GroupCallScreen(
                                viewModel = groupCallViewModel,
                                onBackClick = {
                                    if (groupCallViewModel.uiState.value.phase !in setOf(GroupCallPhase.LEFT, GroupCallPhase.ERROR)) groupCallViewModel.leaveCall()
                                    currentRoute = previousRouteBeforeCall
                                }
                            )
                        }
                    }
                    }
                    }
                }
                }
            }
        }
            startupReady = true
            startupView.invalidate()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            CallSessionRuntime.endCurrent()
            voiceMessagePlayback.stop()
            chatTransport.disconnect()
        }
    }

    @Composable
    private fun AuthenticatedImagePreview(
        mediaId: Long,
        modifier: Modifier = Modifier
    ) {
        val imageBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = mediaId) {
            value = withContext(Dispatchers.IO) {
                val file = downloadMediaFileIfNeeded(
                    mediaId = mediaId,
                    suggestedFileName = "img-$mediaId.jpg",
                    mimeType = "image/jpeg"
                ) ?: return@withContext null
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                    val maxDim = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                    val sample = (maxDim / 800).coerceAtLeast(1)
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, decodeOpts)?.asImageBitmap()
                }.getOrNull()
            }
        }
        val bmp = imageBitmap
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = stringResource(R.string.media_image_description),
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        } else {
            Box(
                modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }

    private fun openAttachmentMessage(
        message: MessageUiModel,
        scope: kotlinx.coroutines.CoroutineScope,
        context: android.content.Context,
        onError: (String) -> Unit
    ) {
        val meta = runCatching {
            message.metadataJson?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
        }.getOrNull()
        val mediaId = message.mediaRef
            ?: meta?.optLong("mediaId", -1L)?.takeIf { it > 0L }
            ?: extractVoiceMediaId(message.content)
        if (mediaId == null) {
            onError(getString(R.string.media_error_attachment_id_missing))
            return
        }
        val fileName = meta?.optString("fileName").orEmpty().ifBlank {
            message.content.ifBlank { "attachment-$mediaId" }
        }
        val mimeType = meta?.optString("mimeType").orEmpty().ifBlank {
            when (message.type) {
                MessageType.IMAGE -> "image/jpeg"
                MessageType.VIDEO -> "video/mp4"
                MessageType.AUDIO, MessageType.VOICE -> "audio/mp4"
                else -> MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(fileName.substringAfterLast('.', "").lowercase(Locale.US))
                    ?: "application/octet-stream"
            }
        }
        val openingSession=authViewModel.uiState.value.authenticatedUser?.sessionId
        scope.launch {
            val file = downloadMediaFileIfNeeded(mediaId, fileName, mimeType)
            if (file == null || file.length() <= 0L) {
                onError(getString(R.string.media_error_download_failed))
                return@launch
            }
            if(openingSession!=authViewModel.uiState.value.authenticatedUser?.sessionId)return@launch
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            if(message.type==MessageType.IMAGE || mimeType in setOf("text/plain","application/pdf")) {
                runCatching {this@MainActivity.startActivity(Intent(this@MainActivity,vn.edu.hcmute.androidchat.feature.media.MediaImagePreviewActivity::class.java).apply {setDataAndType(uri,mimeType);putExtra("ownerSession",openingSession)})}
                    .onFailure {onError(getString(R.string.media_error_no_app,mimeType))}
                return@launch
            }
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { this@MainActivity.startActivity(viewIntent) }.onFailure {
                onError(getString(R.string.media_error_no_app, mimeType))
            }
        }
    }

    private fun parseLocationAttachment(message: MessageUiModel): LocationAttachment? {
        val meta = runCatching {
            message.metadataJson?.takeIf { it.isNotBlank() }?.let { JSONObject(it) }
        }.getOrNull()
        if (meta != null && meta.has("latitude") && meta.has("longitude")) {
            val lat = meta.optDouble("latitude", Double.NaN)
            val lng = meta.optDouble("longitude", Double.NaN)
            val label = meta.optString("label").takeIf { it.isNotBlank() && it != "null" }
            if (!lat.isNaN() && !lng.isNaN()) {
                return LocationAttachment(lat, lng, label)
            }
        }
        val parts = message.content.split(",").map { it.trim().toDoubleOrNull() }
        if (parts.size >= 2 && parts[0] != null && parts[1] != null) {
            return LocationAttachment(parts[0]!!, parts[1]!!, null)
        }
        return null
    }

    private suspend fun downloadVoiceFileIfNeeded(mediaId: Long): File? = withContext(Dispatchers.IO) {
        val voiceDir = File(cacheDir, "voice").apply { mkdirs() }
        val target = File(voiceDir, "msg-$mediaId.m4a")
        downloadToTargetFile(mediaId, target)
    }

    private suspend fun downloadMediaFileIfNeeded(
        mediaId: Long,
        suggestedFileName: String,
        mimeType: String
    ): File? = withContext(Dispatchers.IO) {
        val mediaDir = File(cacheDir, "media_cache/${authViewModel.uiState.value.authenticatedUser?.user?.id ?: return@withContext null}").apply { mkdirs() }
        val cleanBaseName = suggestedFileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "media-$mediaId" }
        val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
        val finalName = if ('.' in cleanBaseName || extFromMime.isNullOrBlank()) {
            "$mediaId-$cleanBaseName"
        } else {
            "$mediaId-$cleanBaseName.$extFromMime"
        }
        val target = File(mediaDir, finalName)
        downloadToTargetFile(mediaId, target)
    }

    private suspend fun uiAccessToken(showFailure: Boolean = true): String? =
        authFeature.tokenProvider.accessTokenForUi {
            if (showFailure) runOnUiThread {
                Toast.makeText(this, getString(R.string.recovery_network_unavailable), Toast.LENGTH_SHORT).show()
            }
        }

    private suspend fun downloadToTargetFile(mediaId: Long, target: File): File? = withContext(Dispatchers.IO) {

        var token = uiAccessToken() ?: return@withContext null
        if (token.isBlank()) return@withContext null

        for (attempt in 0..1) {
            val connection = (URL("${backendBaseUrl.trimEnd('/')}/media/$mediaId/download")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            try {
                if (connection.responseCode == 401 && attempt == 0) {
                    connection.disconnect()
                    token = authFeature.tokenProvider.refreshAfterUnauthorized() ?: return@withContext null
                    continue
                }
                if (connection.responseCode !in 200..299) return@withContext null
                val temp = File(target.parentFile, "${target.name}.tmp")
                connection.inputStream.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                if (temp.length() <= 0L) {
                    temp.delete()
                    return@withContext null
                }
                if (target.exists()) target.delete()
                temp.renameTo(target)
                return@withContext target
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return@withContext null
            } finally {
                connection.disconnect()
            }
        }
        null
    }

    private fun extractNotificationConversationId(intent: Intent?): Long? {
        val value = intent?.getLongExtra(ChatNotificationManager.EXTRA_CONVERSATION_ID, 0L) ?: 0L
        return value.takeIf { it > 0L }
    }

    private fun toWebSocketUrl(httpBaseUrl: String): String {
        val wsBase = when {
            httpBaseUrl.startsWith("https://", ignoreCase = true) ->
                "wss://" + httpBaseUrl.removePrefix("https://")
            httpBaseUrl.startsWith("http://", ignoreCase = true) ->
                "ws://" + httpBaseUrl.removePrefix("http://")
            else -> httpBaseUrl
        }
        return "${wsBase.trimEnd('/')}/ws/chat"
    }

    private fun authApiBaseUrl(): String {
        val applicationInfo = packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
        return requireNotNull(applicationInfo.metaData?.getString(AUTH_API_BASE_URL_METADATA)) {
            "AUTH_API_BASE_URL metadata is missing"
        }
    }

    private companion object {
        const val AUTH_API_BASE_URL_METADATA = "vn.edu.hcmute.androidchat.AUTH_API_BASE_URL"
    }
}
