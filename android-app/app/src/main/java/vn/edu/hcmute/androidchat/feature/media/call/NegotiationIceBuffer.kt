package vn.edu.hcmute.androidchat.feature.media.call

internal class NegotiationIceBuffer {
    private val candidates = mutableListOf<Pair<String, String>>()

    @Synchronized fun add(negotiationId: String, candidate: String) {
        if (candidates.size < 64) candidates.add(negotiationId to candidate)
    }

    @Synchronized fun take(negotiationId: String): List<String> {
        val matching = candidates.filter { it.first == negotiationId }.map { it.second }
        candidates.clear()
        return matching
    }

    @Synchronized fun clear() { candidates.clear() }
}
