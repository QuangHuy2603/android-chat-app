package vn.edu.hcmute.androidchat

import vn.edu.hcmute.androidchat.core.session.MainTab
import vn.edu.hcmute.androidchat.core.session.MainTabScaffold
import vn.edu.hcmute.androidchat.feature.calls.history.*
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
import vn.edu.hcmute.androidchat.feature.media.wallpaper.WallpaperPreferences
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
    PROFILE_EDIT,
    AVATAR_EDIT,
    BIO_EDIT,
    MY_QR,
    APPEARANCE_LANGUAGE,
    CALL_HISTORY,
    CALL_HISTORY_DETAILS,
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
    val initialParticipants: Set<Long> = emptySet()
)

class MainActivity : ComponentActivity() {
    private val backendBaseUrl by lazy { authApiBaseUrl().trimEnd('/') }
    private val authFeature by lazy { AuthFeature(applicationContext, backendBaseUrl) }
    private val appSettingsStore by lazy { AuthAppSettingsStore(applicationContext) }

    private val chatApiService by lazy { OkHttpChatApiService() }
    private val chatTransport by lazy {
        OkHttpChatWebSocketClient(
            accessTokenProvider = { authFeature.tokenProvider.accessToken() },
            refreshAccessToken = { authFeature.tokenProvider.refreshAfterUnauthorized() }
        )
    }
    private val chatLocalCache get() = SqliteChatLocalCache(applicationContext, sessionModels.userId)
    private val notificationManager by lazy { ChatNotificationManager(applicationContext) }

    @Volatile
    private var cachedAccessToken: String? = null

    private var pendingNotificationConversationId by mutableLongStateOf(0L)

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
                    localCache = chatLocalCache
                ) as T
            }
        }
    }
    private val callHistoryViewModel: CallHistoryViewModel get() = sessionModels.get(CallHistoryViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = CallHistoryViewModel(
                RemoteCallHistoryRepository(UrlConnectionAuthTransport(backendBaseUrl, allowLoopbackHttp = BuildConfig.DEBUG), authFeature.tokenProvider)
            ) as T
        }
    }
    private val chatRoomViewModel: ChatRoomViewModel get() = sessionModels.get(ChatRoomViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatRoomViewModel(
                    transport = chatTransport,
                    apiService = chatApiService,
                    localCache = chatLocalCache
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
                    source = AndroidMediaSource(applicationContext.contentResolver),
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
                    source = AndroidMediaSource(applicationContext.contentResolver),
                    service = createMediaUploadService()
                )
                return BatchMediaViewModel(repository) as T
            }
        }
    }

    private val callViewModel: CallViewModel get() = sessionModels.get(CallViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CallViewModel(signalSender = callSignalSender) as T
            }
        }
    }

    private val groupCallViewModel: GroupCallViewModel get() = sessionModels.get(GroupCallViewModel::class.java) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return GroupCallViewModel(signalSender = callSignalSender) as T
            }
        }
    }

    private val voiceMessagePlayback by lazy { AndroidVoicePlayback(applicationContext) }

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
        extractNotificationConversationId(intent)?.let {
            pendingNotificationConversationId = it
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                if (sessionModels.bind(authState.authenticatedUser?.sessionId, authState.authenticatedUser?.user?.id)) {
                    chatTransport.disconnect()
                    cachedAccessToken = null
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
                val routeState = rememberSaveable { mutableStateOf(SkeletonRoute.CHAT_LIST) }
                // Every departure discards only that form, synchronously, even for rapid
                // A -> B -> A navigation before Compose launches another effect.
                var currentRoute by remember(routeState) { object : androidx.compose.runtime.MutableState<SkeletonRoute> by routeState {
                    override var value: SkeletonRoute
                        get() = when(routeState.value) { SkeletonRoute.CALL_HISTORY, SkeletonRoute.CALL_HISTORY_DETAILS -> SkeletonRoute.CHAT_LIST; else -> routeState.value }
                        set(next) {
                            if (next != routeState.value) {
                                if (routeState.value == SkeletonRoute.CREATE_GROUP) createGroupViewModel.discardDraft()
                                if (routeState.value in setOf(SkeletonRoute.PROFILE_EDIT,SkeletonRoute.BIO_EDIT,SkeletonRoute.AVATAR_EDIT)) authViewModel.discardProfileDraft()
                                if (routeState.value == SkeletonRoute.PERSONAL_INFORMATION) personalInformation.discard()
                                if (routeState.value == SkeletonRoute.OTHER_USER_PROFILE) otherProfile.clear()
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
                var preferenceRevision by remember {mutableStateOf(0)}
                DisposableEffect(Unit) {
                    val prefs=getSharedPreferences("direct_conversation_settings",MODE_PRIVATE)
                    val listener=android.content.SharedPreferences.OnSharedPreferenceChangeListener {_,_->preferenceRevision++}
                    prefs.registerOnSharedPreferenceChangeListener(listener)
                    onDispose {prefs.unregisterOnSharedPreferenceChangeListener(listener)}
                }
                val rawListState by chatListViewModel.uiState.collectAsState()
                val rawRoomState by chatRoomViewModel.uiState.collectAsState()
                val listState=remember(rawListState,ownerId,preferenceRevision) {
                    rawListState.copy(conversations=rawListState.conversations.mapNotNull {c ->
                        if(c.type==ConversationType.GROUP || ownerId==null)c else {
                            val local=directPreferences.get(ownerId,c.id)
                            if(local.hidden || local.deleted)null else c.copy(title=local.alias.ifBlank {c.title})
                        }
                    },searchMessageResults=rawListState.searchMessageResults.filter {m->ownerId!=null && !directPreferences.get(ownerId,m.conversationId).hidden && !directPreferences.get(ownerId,m.conversationId).deleted})
                }
                val roomState=if(!rawRoomState.isGroup && ownerId!=null && rawRoomState.conversationId>0)
                    rawRoomState.copy(conversationTitle=directPreferences.get(ownerId,rawRoomState.conversationId).alias.ifBlank {rawRoomState.conversationTitle})else rawRoomState
                val wallpaperPreferences=remember(ownerId) {WallpaperPreferences(this@MainActivity,ownerId)}
                val directInfo = sessionModels.get(vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel::class.java) {
                    object:androidx.lifecycle.ViewModelProvider.Factory {
                        override fun <T:androidx.lifecycle.ViewModel> create(modelClass:Class<T>):T {
                            @Suppress("UNCHECKED_CAST")
                            return vn.edu.hcmute.androidchat.feature.chat.viewmodel.DirectInfoViewModel(backendBaseUrl,authFeature.tokenProvider,
                                vn.edu.hcmute.androidchat.feature.auth.data.UrlConnectionAuthTransport(backendBaseUrl,BuildConfig.DEBUG),chatApiService,directPreferences) as T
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
                            Lifecycle.Event.ON_START -> isAppForeground = true
                            Lifecycle.Event.ON_STOP -> isAppForeground = false
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                var activeWallpaper by remember { mutableStateOf(ChatWallpaper.DEFAULT) }
                var showWallpaperSheet by rememberSaveable { mutableStateOf(false) }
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
                            callId = "group-${action.conversationId}",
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
                                callId = "group-${action.conversationId}",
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

                var preparingFriendCall by remember { mutableStateOf(false) }
                val callFriend: (vn.edu.hcmute.androidchat.feature.auth.model.User, CallMedia) -> Unit = call@ { peer, media ->
                    val owner = authViewModel.uiState.value.authenticatedUser ?: return@call
                    if (preparingFriendCall || peer.id == owner.user.id || peer.id <= 0 || !callViewModel.isAvailableForCall || pendingCallAction != null || chatListViewModel.uiState.value.isOpeningDirect) return@call
                    val origin = currentRoute
                    val listModel = chatListViewModel
                    preparingFriendCall = true
                    settingsScope.launch {
                        try {
                        val token = authFeature.tokenProvider.accessToken() ?: return@launch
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
                            val token = authFeature.tokenProvider.accessToken()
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
                                }

                // Sync room wallpaper when opening a conversation
                LaunchedEffect(roomState.conversationId) {
                    activeWallpaper = if (roomState.conversationId > 0L) {
                        wallpaperPreferences.get(roomState.conversationId)
                    } else {
                        ChatWallpaper.DEFAULT
                    }
                    if (roomState.conversationId > 0L) {
                        notificationManager.cancelConversationNotification(roomState.conversationId)
                    }
                }

                // Auth session setup + push token registration + runtime notification permission
                LaunchedEffect(authState.authenticatedUser?.sessionId) {
                    val authenticated = authState.authenticatedUser
                    val currentSessionId = authenticated?.sessionId
                    if (authenticated == null) {
                        activeSessionId = null
                        currentRoute = SkeletonRoute.CHAT_LIST
                        cachedAccessToken = null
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
                        chatListViewModel.setCurrentUserId(authenticated.user.id)
                        groupMembersViewModel.setCurrentUserId(authenticated.user.id)
                        val token = authFeature.tokenProvider.accessToken()
                        cachedAccessToken = token
                        if (!token.isNullOrBlank()) {
                            chatTransport.connect(toWebSocketUrl(backendBaseUrl), token)
                            chatListViewModel.loadConversations(backendBaseUrl, token)
                            contactsViewModel.loadConnections()
                            settingsScope.launch(Dispatchers.IO) {
                                runCatching { devicePushRegistrar.register(enabled = true) }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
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
                            is ChatServerEvent.MessageCreated -> {
                                val inThisRoom = isAppForeground &&
                                    currentRoute == SkeletonRoute.CHAT_ROOM &&
                                    roomState.conversationId == event.conversationId
                                if (event.senderId != currentUser.id && !inThisRoom) {
                                    val convTitle = listState.conversations
                                        .firstOrNull { it.id == event.conversationId }
                                        ?.title
                                        ?: getString(R.string.notification_conversation_fallback, event.conversationId)
                                    val preview = when (event.type) {
                                        MessageType.IMAGE -> getString(R.string.notification_preview_image)
                                        MessageType.VIDEO -> getString(R.string.notification_preview_video)
                                        MessageType.VOICE -> getString(R.string.notification_preview_voice)
                                        MessageType.AUDIO -> getString(R.string.notification_preview_audio)
                                        MessageType.FILE -> getString(R.string.notification_preview_file)
                                        MessageType.STICKER -> getString(R.string.notification_preview_sticker, event.content.orEmpty())
                                        MessageType.LOCATION -> getString(R.string.notification_preview_location)
                                        else -> event.content ?: getString(R.string.notification_preview_message)
                                    }
                                    notificationManager.showMessageNotification(
                                        conversationId = event.conversationId,
                                        senderName = convTitle,
                                        messagePreview = preview
                                    )
                                }
                            }

                            is ChatServerEvent.Error -> {
                                if (event.requestId == callViewModel.uiState.value.callId) callViewModel.onSignalingFailure(event.message)
                            }
                            is ChatServerEvent.CallSignal -> {
                                if (event.fromUserId != currentUser.id &&
                                    (event.targetUserId == null || event.targetUserId == currentUser.id)
                                ) {
                                    val isGroupSignal = event.signalType.equals(CallSignalTypes.GROUP_JOIN, ignoreCase = true) ||
                                        event.signalType.equals(CallSignalTypes.GROUP_LEAVE, ignoreCase = true) ||
                                        event.callId.startsWith("group-")
                                    if (isGroupSignal) {
                                        groupCallViewModel.onIncomingSignal(
                                            context = applicationContext,
                                            conversationId = event.conversationId,
                                            callId = event.callId,
                                            signalType = event.signalType,
                                            fromUserId = event.fromUserId,
                                            targetUserId = event.targetUserId,
                                            sdpOrCandidate = event.sdpOrCandidate
                                        )
                                        if (event.signalType.equals(CallSignalTypes.GROUP_JOIN, ignoreCase = true) &&
                                            groupCallState.phase == GroupCallPhase.IDLE &&
                                            currentRoute != SkeletonRoute.GROUP_CALL
                                        ) {
                                            val title = listState.conversations
                                                .firstOrNull { it.id == event.conversationId }
                                                ?.title
                                                ?: getString(R.string.notification_group_fallback, event.conversationId)
                                            notificationManager.showIncomingCallNotification(
                                                callId = event.callId,
                                                callerName = title,
                                                conversationId = event.conversationId,
                                                isVideo = true
                                            )
                                        }
                                    } else {
                                        val local=directPreferences.get(currentUser.id,event.conversationId)
                                        val wasIdle = callViewModel.isAvailableForCall
                                        callViewModel.onIncomingSignal(
                                            context = applicationContext,
                                            conversationId = event.conversationId,
                                            callId = event.callId,
                                            signalType = event.signalType,
                                            fromUserId = event.fromUserId,
                                            sdpOrCandidate = event.sdpOrCandidate
                                        )
                                        val nextState = callViewModel.uiState.value
                                        if (wasIdle && nextState.phase == CallPhase.INCOMING_RINGING && local.callAlerts && !local.hidden) {
                                            val callerTitle = listState.conversations
                                                .firstOrNull { it.id == event.conversationId }
                                                ?.title
                                                ?: getString(R.string.notification_user_fallback, event.fromUserId)
                                            if (!isAppForeground) {
                                                notificationManager.showIncomingCallNotification(
                                                    callId = event.callId,
                                                    callerName = callerTitle,
                                                    conversationId = event.conversationId,
                                                    isVideo = nextState.media == CallMedia.VIDEO
                                                )
                                            }
                                            if (currentRoute != SkeletonRoute.CALL) {
                                                previousRouteBeforeCall = currentRoute
                                                currentRoute = SkeletonRoute.CALL
                                            }
                                        }
                                    }
                                }
                            }

                            else -> Unit
                        }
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
                            SkeletonRoute.MEDIA_PICKER,
                            SkeletonRoute.BATCH_MEDIA,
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
                            SkeletonRoute.PROFILE_EDIT,
                            SkeletonRoute.BIO_EDIT, SkeletonRoute.AVATAR_EDIT, SkeletonRoute.MY_QR,
                            SkeletonRoute.APPEARANCE_LANGUAGE -> if (searchImeOpen) searchKeyboard?.hide() else currentRoute = SkeletonRoute.SETTINGS
                            SkeletonRoute.CALL_HISTORY_DETAILS -> currentRoute = SkeletonRoute.CALL_HISTORY
                            SkeletonRoute.CALL_HISTORY,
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
                    MainTabScaffold(mainTab, profileTopBar = {
                        vn.edu.hcmute.androidchat.feature.settings.ui.ProfileTopBar(
                            authState.authenticatedUser?.user?.username.orEmpty(),
                            onSettings = { currentRoute = SkeletonRoute.SETTINGS })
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
                            conversations = listState.visibleConversations + rawListState.conversations.filter {c ->
                                val q=rawListState.searchQuery.trim()
                                if(ownerId==null || c.type!=ConversationType.DIRECT || q.length<2)false else {
                                    val local=directPreferences.get(ownerId,c.id)
                                    (local.hidden || local.deleted) && (c.title.contains(q,true) || local.alias.contains(q,true))
                                }
                            }.map {c->c.copy(title=directPreferences.get(requireNotNull(ownerId),c.id).alias.ifBlank {c.title})},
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
                            avatarBaseUrl = backendBaseUrl,
                            openingChat = listState.isOpeningDirect,
                            chatOpenError = listState.directOpenError,
                            messageResults = listState.searchMessageResults,
                            onMessageClick = openSearchMessage,
                            onSubmitSearch = {
                                contactsViewModel.searchUsers()
                                settingsScope.launch {
                                    val token = authFeature.tokenProvider.accessToken() ?: return@launch
                                    chatListViewModel.searchGlobalMessages(backendBaseUrl, token, contactsState.query)
                                }
                            }
                        )
                        SkeletonRoute.CHAT_LIST -> {
                            ChatListScreen(
                                uiState = listState,
                                onConversationClick = openConversation,
                                onTogglePinClick = { conversation ->
                                    settingsScope.launch {
                                        val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                        cachedAccessToken = token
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
                                        authState.authenticatedUser?.user?.id?.let { otherProfile.open(peerId,it) }
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                            }
                            vn.edu.hcmute.androidchat.feature.settings.ui.OtherUserProfileScreen(otherProfileState,backendBaseUrl,
                                { currentRoute=otherProfileReturnRoute },
                                { if(peerId!=null) authState.authenticatedUser?.user?.id?.let { otherProfile.open(peerId,it) } })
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
                                wallpaper=activeWallpaper,onWallpaper={picked->wallpaperPreferences.set(roomState.conversationId,picked);activeWallpaper=picked},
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
                                val token = authFeature.tokenProvider.accessToken()
                                cachedAccessToken = token
                                if (!token.isNullOrBlank() && roomState.conversationId > 0L) {
                                    chatRoomViewModel.loadInitialHistory(
                                        baseUrl = backendBaseUrl,
                                        accessToken = token,
                                        currentUserId = currentUserId
                                    )
                                }
                            }
                            var playingVoiceMessageId by remember { mutableStateOf<String?>(null) }
                            var playingVoicePositionMs by remember { mutableStateOf(0L) }
                            var playingVoiceDurationMs by remember { mutableStateOf(0L) }
                            var voiceStatusMessage by remember { mutableStateOf<String?>(null) }
                            val noAudioMessage = stringResource(R.string.chat_voice_no_audio)
                            val playFailedMessage = stringResource(R.string.chat_voice_play_failed)
                            LaunchedEffect(playingVoiceMessageId) {
                                if (playingVoiceMessageId == null) {
                                    playingVoicePositionMs = 0L
                                    playingVoiceDurationMs = 0L
                                    return@LaunchedEffect
                                }
                                while (isActive && playingVoiceMessageId != null) {
                                    playingVoicePositionMs = voiceMessagePlayback.currentPositionMs()
                                    val duration = voiceMessagePlayback.totalDurationMs()
                                    if (duration > 0L) {
                                        playingVoiceDurationMs = duration
                                    }
                                    delay(150L)
                                }
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                ChatRoomScreen(
                                    uiState = roomState,
                                    onConversationInfoClick = { if(currentRoute==SkeletonRoute.CHAT_ROOM){searchKeyboard?.hide();currentRoute=SkeletonRoute.CONVERSATION_INFO} },
                                    openSearchOnEntry=openRoomSearch, onSearchEntryConsumed={openRoomSearch=false},
                                    onBackClick = {
                                        voiceViewModel.clear()
                                        voiceMessagePlayback.stop()
                                        playingVoiceMessageId = null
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
                                                val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                                cachedAccessToken = token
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
                                        playingVoiceMessageId = null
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
                                    voiceStatusMessage = voiceStatusMessage,
                                    onPlayVoiceMessage = { message ->
                                        voiceStatusMessage = null
                                        if (playingVoiceMessageId == message.localId) {
                                            voiceMessagePlayback.stop()
                                            playingVoiceMessageId = null
                                        } else {
                                            val mediaId = message.mediaRef ?: extractVoiceMediaId(message.content)
                                            if (mediaId == null) {
                                                voiceStatusMessage = noAudioMessage
                                            } else {
                                                settingsScope.launch {
                                                    val audioFile = downloadVoiceFileIfNeeded(mediaId)
                                                    if (audioFile == null || audioFile.length() <= 0L) {
                                                        voiceStatusMessage = playFailedMessage
                                                    } else {
                                                        runCatching {
                                                            playingVoiceMessageId = message.localId
                                                            playingVoicePositionMs = 0L
                                                            voiceMessagePlayback.play(audioFile.absolutePath) {
                                                                playingVoiceMessageId = null
                                                                playingVoicePositionMs = 0L
                                                                playingVoiceDurationMs = 0L
                                                            }
                                                        }.onFailure {
                                                            playingVoiceMessageId = null
                                                            voiceStatusMessage = playFailedMessage
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    availableConversations = listState.conversations,
                                    wallpaperColorArgb = activeWallpaper.takeUnless { it == ChatWallpaper.DEFAULT }?.backgroundColorHex,
                                    onToggleReaction = { messageId, emoji ->
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
                                            chatRoomViewModel.toggleReaction(backendBaseUrl, token, messageId, emoji)
                                        }
                                    },
                                    onStartReply = chatRoomViewModel::setReplyingTo,
                                    onCancelReply = { chatRoomViewModel.setReplyingTo(null) },
                                    onStartEdit = chatRoomViewModel::startEditing,
                                    onCancelEdit = { chatRoomViewModel.startEditing(null) },
                                    onSubmitEdit = {
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
                                            chatRoomViewModel.submitEdit(backendBaseUrl, token)
                                        }
                                    },
                                    onForwardMessage = { sourceMsgId, targetConvId ->
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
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
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
                                            if (currentlyPinned) {
                                                chatRoomViewModel.unpinMessage(backendBaseUrl, token, messageId)
                                            } else {
                                                chatRoomViewModel.pinMessage(backendBaseUrl, token, messageId)
                                            }
                                        }
                                    },
                                    onRecallMessage = { messageId ->
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
                                            chatRoomViewModel.recallMessage(backendBaseUrl, token, messageId)
                                        }
                                    },
                                    onDeleteMessage = { messageId ->
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
                                            chatRoomViewModel.deleteMessage(backendBaseUrl, token, messageId)
                                        }
                                    },
                                    onRetryMessage = chatRoomViewModel::retryMessage,
                                    onCancelFailedMessage = chatRoomViewModel::cancelFailedMessage,
                                    onSearchQueryChange = { query ->
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
                                            chatRoomViewModel.searchInConversation(backendBaseUrl, token, query)
                                        }
                                    },
                                    onClearSearch = chatRoomViewModel::clearSearch,
                                    onLoadOlderHistory = {
                                        settingsScope.launch {
                                            val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                            cachedAccessToken = token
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
                                                if (roomState.conversationId > 0L) {
                                                    wallpaperPreferences.set(roomState.conversationId, picked)
                                                }
                                                activeWallpaper = picked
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
                                        val token = authFeature.tokenProvider.accessToken() ?: return@launch
                                        cachedAccessToken = token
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
                            var infoEntered by remember(groupId){mutableStateOf(false)}
                            var infoEntryFailed by remember(groupId){mutableStateOf(false)}
                            val owner=authState.authenticatedUser
                            val refreshInfo:()->Unit={
                                infoEntered=false;infoEntryFailed=false
                                settingsScope.launch {
                                    try {
                                    val token=authFeature.tokenProvider.accessToken()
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
                            val scoped=if(infoEntered && infoState.conversationId==groupId)infoState else vn.edu.hcmute.androidchat.feature.groups.viewmodel.GroupMembersUiState(isLoading=!infoEntryFailed,errorMessage=if(infoEntryFailed)"Group information unavailable" else null)
                            vn.edu.hcmute.androidchat.feature.groups.ui.GroupInfoScreen(roomState.conversationTitle,scoped,roomState.messages.filter {it.conversationId==groupId},
                                {currentRoute=SkeletonRoute.CHAT_ROOM},
                                {if(currentRoute==SkeletonRoute.GROUP_INFO){openGroupAdd=false;currentRoute=SkeletonRoute.GROUP_MEMBERS}},
                                {chatRoomViewModel.clearSearch();openRoomSearch=true;currentRoute=SkeletonRoute.CHAT_ROOM},
                                {if(currentRoute==SkeletonRoute.GROUP_INFO && scoped.canManageMembers){openGroupAdd=true;currentRoute=SkeletonRoute.GROUP_MEMBERS}},refreshInfo,
                                avatarUrl=listState.conversations.firstOrNull {it.id==groupId}?.avatarUrl,avatarBaseUrl=backendBaseUrl)
                        }
                        SkeletonRoute.GROUP_MEMBERS -> {
                            val membersState by groupMembersViewModel.uiState.collectAsState()
                            val currentUserId = requireNotNull(authState.authenticatedUser).user.id
                            LaunchedEffect(membersState.hasLeftGroup) {
                                if (membersState.hasLeftGroup) {
                                    val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken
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
                                        val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                        cachedAccessToken = token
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
                                        val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                        cachedAccessToken = token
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
                                        val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                        cachedAccessToken = token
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
                                        val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken ?: return@launch
                                        cachedAccessToken = token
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

                        SkeletonRoute.CALL_HISTORY, SkeletonRoute.CALL_HISTORY_DETAILS -> Unit // restored routes normalize to Chats
                        SkeletonRoute.CONTACTS -> ContactsSearchScreen(
                            viewModel = contactsViewModel,
                            onBackClick = { currentRoute = SkeletonRoute.CHAT_LIST },
                            onFriendClick = openFriendChat,
                            onVoiceCall = { callFriend(it, CallMedia.AUDIO) },
                            onVideoCall = { callFriend(it, CallMedia.VIDEO) },
                            initialSection = ContactsSection.FRIENDS,
                            showBack = false,
                            avatarBaseUrl = backendBaseUrl,
                            openingChat = listState.isOpeningDirect,
                            chatOpenError = listState.directOpenError,
                        )

                        SkeletonRoute.FRIEND_REQUESTS -> ContactsSearchScreen(
                            viewModel = contactsViewModel,
                            initialSection = ContactsSection.REQUESTS,
                            onBackClick = { currentRoute = requestsReturnRoute },
                            avatarBaseUrl = backendBaseUrl
                        )
                        SkeletonRoute.PRIVACY -> vn.edu.hcmute.androidchat.feature.settings.ui.CommunicationPrivacyScreen(
                            profileToolsState,contactsViewModel,backendBaseUrl,profileTools::patch,profileTools::unblock,profileTools::load,
                            {currentRoute=SkeletonRoute.SETTINGS})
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
                                { if(personalInfoState.failed && personalInfoState.saved.isEmpty()) personalInformation.load() else personalInformation.save() },
                                { currentRoute=SkeletonRoute.SETTINGS })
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
                            onQrClick = { currentRoute=SkeletonRoute.MY_QR },
                            onNameClick = { authViewModel.discardProfileDraft(); currentRoute=SkeletonRoute.PROFILE_EDIT },
                            onAppearanceLanguageClick = { currentRoute = SkeletonRoute.APPEARANCE_LANGUAGE },
                            onLogout = {
                                settingsScope.launch(Dispatchers.IO) {
                                    runCatching { devicePushRegistrar.unregister() }
                                }
                                authViewModel.logout()
                            }
                        )
                        SkeletonRoute.PROFILE_EDIT, SkeletonRoute.BIO_EDIT -> vn.edu.hcmute.androidchat.feature.settings.ui.TextProfileEditor(
                            authState,currentRoute==SkeletonRoute.BIO_EDIT,
                            if(currentRoute==SkeletonRoute.BIO_EDIT)authViewModel::onProfileBioChanged else authViewModel::onProfileDisplayNameChanged,
                            authViewModel::saveProfile,{currentRoute=SkeletonRoute.SETTINGS})
                        SkeletonRoute.AVATAR_EDIT -> key(avatarEditorVisit) { vn.edu.hcmute.androidchat.feature.settings.ui.AvatarEditor(
                            authState,profileToolsState.history,backendBaseUrl,authViewModel::uploadAvatar,authViewModel::selectPreviousAvatar,
                            authViewModel::saveProfile,{currentRoute=SkeletonRoute.SETTINGS},profileToolsState.loading,profileToolsState.failed,profileTools::load) }
                        SkeletonRoute.MY_QR -> authState.authenticatedUser?.user?.let { owner ->
                            vn.edu.hcmute.androidchat.feature.settings.ui.MyQrScreen(owner,backendBaseUrl,profileToolsState,
                                {payload ->profileTools.resolve(payload) {target ->
                                    if(target==owner.id)currentRoute=SkeletonRoute.PROFILE_SETTINGS
                                    else {otherProfileReturnRoute=SkeletonRoute.MY_QR;otherProfile.open(target,owner.id);currentRoute=SkeletonRoute.OTHER_USER_PROFILE}
                                }},{currentRoute=SkeletonRoute.SETTINGS})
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
                            MediaPickerScreen(
                                viewModel = mediaViewModel,
                                conversationId = roomState.conversationId,
                                onBackClick = { currentRoute = SkeletonRoute.CHAT_ROOM },
                                onMediaUploaded = { uploaded, selected ->
                                    val nowLabel = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                    chatRoomViewModel.queueOutgoingMediaMessage(
                                        currentUserId = currentUserId,
                                        mediaId = uploaded.mediaId,
                                        fileName = uploaded.fileName.ifBlank { selected.name },
                                        mimeType = uploaded.mimeType,
                                        byteSize = uploaded.byteSize,
                                        createdAtLabel = nowLabel,
                                        isTransportConnected = roomState.connectionState == WsConnectionState.CONNECTED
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
                                onCallEnded = {
                                    currentRoute = previousRouteBeforeCall
                                }
                            )
                        }

                        SkeletonRoute.GROUP_CALL -> {
                            GroupCallScreen(
                                viewModel = groupCallViewModel,
                                onBackClick = {
                                    groupCallViewModel.leaveCall()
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

    private suspend fun downloadToTargetFile(mediaId: Long, target: File): File? = withContext(Dispatchers.IO) {

        val token = authFeature.tokenProvider.accessToken() ?: cachedAccessToken.orEmpty()
        if (token.isBlank()) return@withContext null

        val connection = (URL("${backendBaseUrl.trimEnd('/')}/media/$mediaId/download")
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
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
            target
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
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
