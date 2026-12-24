package fr.ontime.app.widget

import fr.ontime.app.data.sncf.SncfSnapshot
import fr.ontime.app.data.sncf.TripUpdate
import fr.ontime.app.data.sncf.Trouble
import fr.ontime.domain.Selection
import fr.ontime.domain.Status
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class RetryDelayTest {
    private fun update(status: Status, trouble: Trouble? = null) = TripUpdate(
        Selection(status, null), emptyList(), Instant.EPOCH, degraded = trouble?.let { SncfSnapshot(status, trouble = it) },
    )

    @Test
    fun `only failures that time can fix are retried`() {
        assertEquals(Duration.ofMinutes(2), retryDelay(update(Status.Stale, Trouble.LOCAL)))
        assertEquals(Duration.ofMinutes(5), retryDelay(update(Status.Error, Trouble.NETWORK)))
        assertEquals(Duration.ofMinutes(5), retryDelay(update(Status.Error)))
        for (final in listOf(Trouble.ACCESS, Trouble.QUOTA, Trouble.STATION)) assertEquals(null, retryDelay(update(Status.Error, final)))
        assertEquals(null, retryDelay(update(Status.Empty)))
    }
}
