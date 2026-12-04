package vn.edu.hcmute.androidchat.feature.media.call

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Serialize remote mutations; a cancelled UI job cannot abandon an in-flight join. */
internal class GroupCallMembership {
    private val mutex = Mutex()

    suspend fun join(api: CallSessionApi, callId: String, isCurrent: () -> Boolean): CallSessionSnapshot? =
        withContext(NonCancellable) {
            mutex.withLock {
                if (!isCurrent()) return@withLock null
                try {
                    val joined = api.joinGroup(callId)
                    if (isCurrent()) joined else {
                        cleanup(api, callId)
                        null
                    }
                } catch (failure: Exception) {
                    if (isCurrent()) throw failure
                    cleanup(api, callId)
                    null
                }
            }
        }

    suspend fun leave(api: CallSessionApi, callId: String) = withContext(NonCancellable) {
        mutex.withLock { api.leaveGroup(callId) }
    }

    private suspend fun cleanup(api: CallSessionApi, callId: String) {
        repeat(3) { attempt ->
            try { api.leaveGroup(callId); return }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { if (attempt < 2) delay(500L shl attempt) }
        }
    }
}
