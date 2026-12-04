package vn.edu.hcmute.androidchat.core.session

import vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatWebSocketClient

internal object RealtimeConnectionStore {
    private var connection: OkHttpChatWebSocketClient? = null
    private var owners = 0
    private var callActive = false
    private var appForeground = true

    @Synchronized fun acquire(): OkHttpChatWebSocketClient {
        owners++
        return (connection ?: OkHttpChatWebSocketClient().also { connection = it }).also {
            it.setSessionActive(appForeground || callActive)
        }
    }

    @Synchronized fun release(value: OkHttpChatWebSocketClient) {
        if (connection !== value) return
        owners = (owners - 1).coerceAtLeast(0)
        closeIfUnused()
    }

    @Synchronized fun keepForCall(active: Boolean) {
        callActive = active
        connection?.setSessionActive(appForeground || callActive)
        closeIfUnused()
    }
    @Synchronized fun setAppForeground(visible: Boolean) {
        appForeground = visible
        connection?.setSessionActive(appForeground || callActive)
    }
    @Synchronized fun current() = connection

    private fun closeIfUnused() {
        if (owners == 0 && !callActive) { connection?.disconnect(); connection = null }
    }
}
