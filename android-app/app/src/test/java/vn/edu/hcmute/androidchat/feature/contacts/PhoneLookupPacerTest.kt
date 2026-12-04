package vn.edu.hcmute.androidchat.feature.contacts

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import vn.edu.hcmute.androidchat.feature.contacts.sync.PhoneLookupPacer

class PhoneLookupPacerTest {
    @Test fun largeSyncWaitsForNextWindowWithoutDroppingNumbers() = runBlocking {
        var now = 0L
        val waits = mutableListOf<Long>()
        val pacer = PhoneLookupPacer({ now }, { waits += it; now += it })
        repeat(123) { pacer.acquire() }
        assertEquals(listOf(60_000L, 60_000L), waits)
    }

    @Test fun serverRetryAfterResetsBudgetAndCanResume() = runBlocking {
        var now = 0L
        val waits = mutableListOf<Long>()
        val pacer = PhoneLookupPacer({ now }, { waits += it; now += it })
        repeat(50) { pacer.acquire() }
        pacer.rateLimited(12)
        pacer.acquire()
        assertEquals(listOf(12_000L), waits)
    }
}
