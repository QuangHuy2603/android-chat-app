package vn.edu.hcmute.androidchat.feature.media.call

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import vn.edu.hcmute.androidchat.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import vn.edu.hcmute.androidchat.core.session.RealtimeConnectionStore
import vn.edu.hcmute.androidchat.feature.chat.data.ChatServerEvent
import vn.edu.hcmute.androidchat.feature.chat.model.WsConnectionState

object CallSessionRuntime {
    private var activeCallId: String? = null
    private var finish: (() -> Unit)? = null
    private var foreground: ((Boolean) -> Unit)? = null
    private var appContext: Context? = null
    @Volatile var retainedDirect: CallViewModel? = null
        private set
    @Volatile var retainedGroup: GroupCallViewModel? = null
        private set
    @Volatile private var appForeground = true
    var ownerSessionId: String? = null
        private set
    fun attachSession(sessionId: String) { ownerSessionId = sessionId }
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private var eventsJob: Job? = null
    private var connectionJob: Job? = null

    fun retain(owner: CallViewModel) { retainedDirect = owner; observeTransport() }
    fun retain(owner: GroupCallViewModel) { retainedGroup = owner; observeTransport() }

    @Synchronized fun acquire(context: Context, callId: String, video: Boolean,
        onEnd: () -> Unit, onForeground: (Boolean) -> Unit): Boolean {
        if (!appForeground || (activeCallId != null && activeCallId != callId)) return false
        activeCallId = callId
        finish = onEnd
        foreground = onForeground
        appContext = context.applicationContext
        RealtimeConnectionStore.keepForCall(true)
        return runCatching {
            ContextCompat.startForegroundService(context, Intent(context, CallForegroundService::class.java)
                .putExtra("video", video).putExtra("callId", callId))
            true
        }.getOrElse {
            activeCallId = null; finish = null; foreground = null; appContext = null
            eventsJob?.cancel(); connectionJob?.cancel()
            RealtimeConnectionStore.keepForCall(false)
            false
        }
    }

    @Synchronized fun release(callId: String?) {
        if (callId != activeCallId) return
        val context = appContext
        activeCallId = null; finish = null; foreground = null; appContext = null
        retainedDirect = null; retainedGroup = null
        eventsJob?.cancel(); connectionJob?.cancel()
        RealtimeConnectionStore.keepForCall(false)
        context?.stopService(Intent(context, CallForegroundService::class.java))
    }

    fun setAppForeground(visible: Boolean) {
        appForeground = visible
        vn.edu.hcmute.androidchat.core.session.RealtimeConnectionStore.setAppForeground(visible)
        foreground?.invoke(visible)
    }
    fun endCurrent() { finish?.invoke() }
    fun owns(callId: String?): Boolean = callId != null && activeCallId == callId && (retainedDirect != null || retainedGroup != null)
    fun currentCallId(): String? = activeCallId

    private fun observeTransport() {
        val transport = RealtimeConnectionStore.current() ?: return
        eventsJob?.cancel(); connectionJob?.cancel()
        eventsJob = scope.launch {
            transport.events.collect { event ->
                when (event) {
                    is ChatServerEvent.CallSignal -> if (owns(event.callId)) {
                        retainedGroup?.onIncomingSignal(appContext, event.conversationId, event.callId,
                            event.signalType, event.fromUserId, event.targetUserId, event.sdpOrCandidate, event.negotiationId)
                        retainedDirect?.onIncomingSignal(appContext, event.conversationId, event.callId,
                            event.signalType, event.fromUserId, event.sdpOrCandidate, event.negotiationId)
                    }
                    is ChatServerEvent.CallSessionChanged -> {
                        val snapshot = runCatching { CallSessionSnapshot.parse(event.snapshotJson) }.getOrNull()
                        if (snapshot != null && owns(snapshot.callId)) {
                            retainedGroup?.onSessionSnapshot(appContext, snapshot)
                            retainedDirect?.onSessionSnapshot(appContext, snapshot)
                        }
                    }
                    is ChatServerEvent.Error -> if (event.requestId == activeCallId) endCurrent()
                    else -> Unit
                }
            }
        }
        connectionJob = scope.launch {
            transport.connectionState.collect { state ->
                if (state == WsConnectionState.CONNECTED) {
                    retainedGroup?.onTransportRestored(); retainedDirect?.onTransportRestored()
                } else { retainedGroup?.onTransportLost(); retainedDirect?.onTransportLost() }
            }
        }
    }
}

class CallForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_END) {
            CallSessionRuntime.endCurrent()
            stopSelf()
            return START_NOT_STICKY
        }
        if (CallSessionRuntime.currentCallId() == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notification = notification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val microphone = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
                val camera = if (intent?.getBooleanExtra("video", false) == true && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0
                startForeground(NOTIFICATION_ID, notification, microphone or camera)
            } else startForeground(NOTIFICATION_ID, notification)
        } catch (_: Exception) {
            CallSessionRuntime.endCurrent()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (CallSessionRuntime.currentCallId() != null) CallSessionRuntime.endCurrent()
        super.onDestroy()
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.stable_call_ongoing), NotificationManager.IMPORTANCE_LOW))
        }
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: Intent()
        launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("extra_call_id", CallSessionRuntime.currentCallId())
        val content = PendingIntent.getActivity(this, 9001, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val end = PendingIntent.getService(this, 9002, Intent(this, CallForegroundService::class.java).setAction(ACTION_END),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(getString(R.string.stable_call_ongoing))
            .setContentText(getString(R.string.stable_call_background_audio))
            .setContentIntent(content).setOngoing(true).setCategory(NotificationCompat.CATEGORY_CALL)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, getString(R.string.stable_call_end), end).build()
    }

    companion object {
        private const val CHANNEL = "ongoing_calls"
        private const val NOTIFICATION_ID = 9000
        private const val ACTION_END = "vn.edu.hcmute.androidchat.END_CALL"
    }
}
