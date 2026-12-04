package vn.edu.hcmute.androidchat.core.session

import androidx.lifecycle.ViewModel
import vn.edu.hcmute.androidchat.feature.chat.data.OkHttpChatWebSocketClient

class ChatConnectionViewModel : ViewModel() {
    val transport = RealtimeConnectionStore.acquire()

    override fun onCleared() {
        RealtimeConnectionStore.release(transport)
    }
}
