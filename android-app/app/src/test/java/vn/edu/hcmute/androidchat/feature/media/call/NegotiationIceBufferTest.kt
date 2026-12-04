package vn.edu.hcmute.androidchat.feature.media.call

import org.junit.Assert.*
import org.junit.Test

class NegotiationIceBufferTest {
    @Test fun earlyIceIsDeliveredOnlyToItsOwnNegotiation() {
        val buffer = NegotiationIceBuffer()
        buffer.add("old", "old-candidate")
        buffer.add("current", "candidate-1")
        buffer.add("current", "candidate-2")
        assertEquals(listOf("candidate-1", "candidate-2"), buffer.take("current"))
        assertTrue(buffer.take("old").isEmpty())
    }

    @Test fun untrustedEarlyCandidatesCannotGrowWithoutBound() {
        val buffer = NegotiationIceBuffer()
        repeat(1000) { buffer.add("current", "candidate-$it") }
        assertEquals(64, buffer.take("current").size)
    }
}
