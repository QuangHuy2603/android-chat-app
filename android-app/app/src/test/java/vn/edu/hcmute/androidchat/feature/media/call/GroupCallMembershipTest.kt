package vn.edu.hcmute.androidchat.feature.media.call

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.*
import org.junit.Test

class GroupCallMembershipTest {
    @Test fun leaveWaitsForPendingJoinAndDoesNotAbandonItOnCancellation() = runTest {
        val membership = GroupCallMembership()
        val reply = CompletableDeferred<Unit>()
        var current = true
        var active = false
        val operations = mutableListOf<String>()
        val api = object : UnusedApi() {
            override suspend fun joinGroup(callId: String): CallSessionSnapshot {
                operations += "join-start"
                reply.await(); active = true
                operations += "join-done"
                return group(4)
            }
            override suspend fun leaveGroup(callId: String): CallSessionSnapshot {
                active = false; operations += "leave"
                return group(5)
            }
        }
        val join = launch { membership.join(api, "group-call") { current } }
        runCurrent()
        current = false; join.cancel()
        val leave = launch { membership.leave(api, "group-call") }
        runCurrent(); leave.cancel()
        assertEquals(listOf("join-start"), operations)
        reply.complete(Unit); runCurrent()
        join.join(); leave.join()
        assertFalse(active)
        assertEquals(listOf("join-start", "join-done", "leave", "leave"), operations)
    }

    @Test fun cancelledJoinRetriesCleanupBeforeAllowingAnotherJoin() = runTest {
        val membership = GroupCallMembership()
        val reply = CompletableDeferred<Unit>()
        var current = true
        var active = false
        var leaves = 0
        val operations = mutableListOf<String>()
        val api = object : UnusedApi() {
            override suspend fun joinGroup(callId: String): CallSessionSnapshot {
                operations += "join"
                reply.await(); active = true
                return group(4)
            }
            override suspend fun leaveGroup(callId: String): CallSessionSnapshot {
                if (++leaves == 1) throw java.io.IOException("temporary")
                operations += "cleanup"; active = false
                return group(5)
            }
        }
        val old = launch { membership.join(api, "group-call") { current } }
        runCurrent(); current = false; old.cancel()
        val newer = launch { membership.join(api, "group-call") { true } }
        reply.complete(Unit)
        advanceUntilIdle()
        old.join(); newer.join()
        assertEquals(listOf("join", "cleanup", "join"), operations)
        assertEquals(2, leaves)
        assertTrue(active)
        assertNull(membership.join(api, "group-call") { false })
        assertEquals(3, operations.size)
    }


    private fun group(revision: Long) = CallSessionSnapshot("group-call", 10, null, 55, CallMedia.VIDEO,
        "GROUP", "ACTIVE", setOf(10, 20), setOf(10, 20), revision, null)

    private open class UnusedApi : CallSessionApi {
        override suspend fun invite(conversationId: Long, calleeId: Long, media: CallMedia): CallSessionSnapshot = error("Not called")
        override suspend fun inviteGroup(conversationId: Long, participants: Set<Long>, media: CallMedia): CallSessionSnapshot = error("Not called")
        override suspend fun answer(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun decline(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun end(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun joinGroup(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun leaveGroup(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun declineGroup(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun get(callId: String): CallSessionSnapshot = error("Not called")
        override suspend fun active(conversationId: Long?): List<CallSessionSnapshot> = error("Not called")
    }
}
