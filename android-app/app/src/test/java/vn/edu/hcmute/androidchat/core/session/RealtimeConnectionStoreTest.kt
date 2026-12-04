package vn.edu.hcmute.androidchat.core.session

import org.junit.Assert.*
import org.junit.Test

class RealtimeConnectionStoreTest {
    @Test fun ongoingCallKeepsItsSocketOwnerWhenActivityIsDestroyed() {
        val firstActivity = RealtimeConnectionStore.acquire()
        RealtimeConnectionStore.keepForCall(true)
        RealtimeConnectionStore.release(firstActivity)
        assertSame(firstActivity, RealtimeConnectionStore.current())
        val recreatedActivity = RealtimeConnectionStore.acquire()
        assertSame(firstActivity, recreatedActivity)
        RealtimeConnectionStore.release(recreatedActivity)
        RealtimeConnectionStore.keepForCall(false)
        assertNull(RealtimeConnectionStore.current())
    }

    @Test fun activityOnlyConnectionIsReleasedAfterItsLastOwner() {
        val first = RealtimeConnectionStore.acquire()
        val second = RealtimeConnectionStore.acquire()
        assertSame(first, second)
        RealtimeConnectionStore.release(first)
        assertSame(second, RealtimeConnectionStore.current())
        RealtimeConnectionStore.release(second)
        assertNull(RealtimeConnectionStore.current())
    }
}
