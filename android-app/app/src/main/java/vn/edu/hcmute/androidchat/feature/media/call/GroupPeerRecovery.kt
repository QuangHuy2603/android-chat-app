package vn.edu.hcmute.androidchat.feature.media.call

import java.util.UUID

/** The lower ID remains offerer, even when the higher ID initiates recovery. */
internal class GroupPeerRecovery(
    private val localId: () -> Long,
    private val rebuild: (Long, String?) -> Unit,
    private val requestOffer: (Long, String) -> Unit
) {
    private val expectedOffers = mutableMapOf<Long, String>()
    private val handledRequests = linkedSetOf<Pair<Long, String>>()

    fun restart(peers: Set<Long>) {
        expectedOffers.clear()
        peers.sorted().forEach { peer ->
            val epoch = UUID.randomUUID().toString()
            if (localId() < peer) rebuild(peer, epoch)
            else if (localId() > peer) {
                expectedOffers[peer] = epoch
                rebuild(peer, null)
                requestOffer(peer, epoch)
            }
        }
    }

    fun onRequest(peer: Long, epoch: String): Boolean {
        if (peer <= localId() || runCatching { UUID.fromString(epoch) }.isFailure) return false
        if (!handledRequests.add(peer to epoch)) return false
        while (handledRequests.size > 256) handledRequests.remove(handledRequests.first())
        rebuild(peer, epoch)
        return true
    }

    fun acceptOffer(peer: Long, epoch: String): Boolean {
        val expected = expectedOffers[peer]
        if (expected != null && expected != epoch) return false
        expectedOffers.remove(peer)
        return true
    }

    fun forget(peer: Long) { expectedOffers.remove(peer) }
    fun clear() { expectedOffers.clear(); handledRequests.clear() }
}
