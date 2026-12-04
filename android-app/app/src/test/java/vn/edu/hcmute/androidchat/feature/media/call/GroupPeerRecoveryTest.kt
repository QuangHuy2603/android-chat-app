package vn.edu.hcmute.androidchat.feature.media.call

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class GroupPeerRecoveryTest {
    @Test fun higherIdRequestsNewOfferWithMatchingEpochFromLowerId() {
        val rebuilt = mutableListOf<Pair<Long, String?>>()
        var request: Pair<Long, String>? = null
        val receiver = GroupPeerRecovery({ 20 }, { peer, epoch -> rebuilt += peer to epoch },
            { peer, epoch -> request = peer to epoch })
        receiver.restart(setOf(10))
        assertEquals(listOf(10L to null), rebuilt)
        val (target, epoch) = requireNotNull(request)
        assertEquals(10L, target)
        val offers = mutableListOf<Pair<Long, String?>>()
        val offerer = GroupPeerRecovery({ 10 }, { peer, id -> offers += peer to id }, { _, _ -> fail() })
        assertTrue(offerer.onRequest(20, epoch))
        assertEquals(listOf(20L to epoch), offers)
        assertFalse(receiver.acceptOffer(10, UUID.randomUUID().toString()))
        assertTrue(receiver.acceptOffer(10, epoch))
        assertFalse(offerer.onRequest(20, epoch))
        assertEquals(1, offers.size)
    }

    @Test fun lowerIdRebuildsAsOffererAndRejectsInvalidRecoveryRequests() {
        val offers = mutableListOf<Pair<Long, String?>>()
        val recovery = GroupPeerRecovery({ 10 }, { peer, epoch -> offers += peer to epoch }, { _, _ -> fail() })
        recovery.restart(setOf(20))
        assertEquals(20L, offers.single().first)
        UUID.fromString(offers.single().second)
        assertFalse(recovery.onRequest(5, UUID.randomUUID().toString()))
        assertFalse(recovery.onRequest(10, UUID.randomUUID().toString()))
        assertFalse(recovery.onRequest(20, "invalid"))
        assertEquals(1, offers.size)
    }
}
