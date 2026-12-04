package vn.edu.hcmute.androidchat.feature.contacts.sync

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PhoneLookupPacer(
    private val nowMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    private val waitMillis: suspend (Long) -> Unit = { delay(it) }
) {
    private val mutex = Mutex()
    private var windowStarted: Long? = null
    private var requests = 0

    suspend fun acquire() = mutex.withLock {
        val now = nowMillis()
        val started = windowStarted
        if (started == null || now - started >= WINDOW_MS) {
            windowStarted = now
            requests = 0
        }
        if (requests >= REQUESTS_PER_WINDOW) {
            waitMillis((WINDOW_MS - (now - (windowStarted ?: now))).coerceAtLeast(1))
            windowStarted = nowMillis()
            requests = 0
        }
        requests++
    }

    suspend fun rateLimited(retryAfterSeconds: Long?) = mutex.withLock {
        waitMillis((retryAfterSeconds ?: 60).coerceIn(1, 3600) * 1000)
        windowStarted = nowMillis()
        requests = 0
    }

    private companion object {
        const val WINDOW_MS = 60_000L
        const val REQUESTS_PER_WINDOW = 50
    }
}
