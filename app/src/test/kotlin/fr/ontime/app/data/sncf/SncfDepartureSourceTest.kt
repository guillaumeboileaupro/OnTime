package fr.ontime.app.data.sncf

import fr.ontime.domain.RequestBudget
import fr.ontime.domain.Status
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class SncfDepartureSourceTest {
    private val fixture = requireNotNull(javaClass.getResource("/sncf/departures.json")).readText()
    private val start = Instant.parse("2026-10-10T09:55:00Z")

    private class MutableClock(var now: Instant) : Clock() {
        override fun instant() = now
        override fun getZone() = ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId) = this
    }

    @Test
    fun `serves the cached answer while the budget refuses a new call`() {
        var calls = 0
        val clock = MutableClock(start)
        val source = SncfDepartureSource({ calls++; SncfResponse.Body(fixture) }, RequestBudget(burst = 1), clock)

        val first = source.fetch("stop_area:DEMO:SA:1")
        clock.now = start.plusSeconds(5)
        val second = source.fetch("stop_area:DEMO:SA:1")

        assertEquals(1, calls)
        assertEquals(Status.Available, second.status)
        assertEquals(first.departures, second.departures)
        assertEquals(start, second.departures.first().fetchedAt)
    }

    @Test
    fun `reports stale without cache and error on provider failures`() {
        val clock = MutableClock(start)
        val budget = RequestBudget(burst = 1)
        budget.tryAcquire(start)
        assertEquals(Status.Stale, SncfDepartureSource({ error("no call") }, budget, clock).fetch("a").status)

        listOf(SncfResponse.Unauthorized, SncfResponse.QuotaExceeded, SncfResponse.Failed, SncfResponse.Body("{}"))
            .forEach { response ->
                val source = SncfDepartureSource({ response }, RequestBudget(), clock)
                assertEquals(Status.Error, source.fetch("a").status, response.toString())
            }
    }

    @Test
    fun `reports empty when the provider publishes no departure`() {
        val body = """{"context":{"timezone":"Europe/Paris"},"departures":[]}"""
        val source = SncfDepartureSource({ SncfResponse.Body(body) }, RequestBudget(), MutableClock(start))
        assertEquals(Status.Empty, source.fetch("a").status)
    }

    @Test
    fun `HTTP errors and timeout retain their causes without network access`() {
        val client = SncfClient("fixture")
        fun response(code: Int, error: String? = null): SncfResponse {
            val fake = object : java.net.HttpURLConnection(java.net.URL("https://example.invalid")) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getResponseCode(): Int {
                    if (code == 0) throw java.net.SocketTimeoutException()
                    return code
                }
                override fun getInputStream() = fixture.byteInputStream()
                override fun getErrorStream() = error?.byteInputStream()
            }
            return client.readResponse(fake)
        }
        assertEquals(SncfResponse.Body(fixture), response(200))
        assertEquals(SncfResponse.Unauthorized, response(401))
        assertEquals(SncfResponse.Unauthorized, response(403))
        assertEquals(SncfResponse.QuotaExceeded, response(429))
        assertEquals(SncfResponse.Server, response(503))
        assertEquals(SncfResponse.Offline, response(0))
        assertEquals(SncfResponse.UnknownStop, response(404, """{"error":{"id":"unknown_object","message":"not valid"}}"""))
        assertEquals(SncfResponse.Failed, response(404, """{"error":{"id":"date_out_of_bounds"}}"""))
        assertEquals(SncfResponse.Failed, response(404))
    }

    @Test
    fun `a train that left during the outage cannot reappear`() {
        val clock = MutableClock(Instant.parse("2026-10-10T10:28:00Z"))
        var answer: SncfResponse = trips
        val source = SncfDepartureSource({ answer }, RequestBudget(), clock)
        assertEquals(Status.Available, source.fetchTrip("a", "b").status)
        clock.now = clock.now.plusSeconds(61)
        answer = SncfResponse.Offline
        assertEquals(Status.Stale, source.fetchTrip("a", "b").status)
    }

    private val trips = SncfResponse.Body(requireNotNull(javaClass.getResource("/sncf/journeys.json")).readText())

    @Test
    fun `trip failures stay distinct and a successful retry clears the warning`() {
        for ((failure, reason) in listOf(
            SncfResponse.Unauthorized to Trouble.ACCESS,
            SncfResponse.QuotaExceeded to Trouble.QUOTA,
            SncfResponse.Offline to Trouble.NETWORK,
            SncfResponse.Server to Trouble.SERVER,
            SncfResponse.Failed to Trouble.REQUEST,
            SncfResponse.UnknownStop to Trouble.STATION,
            SncfResponse.Body("oops") to Trouble.INVALID,
            SncfResponse.Body("""{"context":{"timezone":"Europe/Paris"},"journeys":{}}""") to Trouble.INVALID,
        )) {
            var response: SncfResponse = failure
            val clock = MutableClock(start)
            val source = SncfDepartureSource({ response }, RequestBudget(), clock)
            assertEquals(reason, source.fetchTrip("a", "b").trouble)
            response = trips
            val ok = source.fetchTrip("a", "b")
            assertEquals(Status.Available, ok.status)
            assertEquals(null, ok.trouble)
            response = failure
            clock.now = start.plusSeconds(60)
            val cached = source.fetchTrip("a", "b")
            assertEquals(reason, cached.trouble)
            assertEquals(start, cached.departures.single().fetchedAt)
            assertEquals(Status.Error, source.fetchTrip("b", "a").status)
            clock.now = start.plusSeconds(181)
            assertEquals(Status.Stale, source.fetchTrip("a", "b").status)
        }
    }

    @Test
    fun `schedule fallback respects quota and does not invent cancellations`() {
        val api = SncfApi { if ("base_schedule" in it) trips else SncfResponse.Server }
        val source = SncfDepartureSource(api, RequestBudget(burst = 2), MutableClock(start))
        val fallback = source.fetchTrip("a", "b")
        assertEquals(true, fallback.theoretical)
        assertEquals(false, fallback.departures.single().cancelled)
        assertEquals(Trouble.LOCAL, source.fetchTrip("a", "b").trouble)
    }

    @Test
    fun `an outage refreshes a timetable too old for the theoretical fallback`() {
        val clock = MutableClock(start)
        var realtime: SncfResponse = trips
        val source = SncfDepartureSource({ if ("base_schedule" in it) trips else realtime }, RequestBudget(), clock)
        source.fetchTrip("a", "b")
        realtime = SncfResponse.Server
        clock.now = start.plusSeconds(240)
        val fallback = source.fetchTrip("a", "b")
        assertEquals(true, fallback.theoretical)
        assertEquals(clock.now, fallback.departures.single().fetchedAt)
    }

    @Test
    fun `no direct train is an empty answer and not an invalid one`() {
        val body = """{"error":{"id":"no_solution","message":"no solution"},"context":{"timezone":"Europe/Paris"}}"""
        val answer = SncfDepartureSource({ SncfResponse.Body(body) }, RequestBudget(), MutableClock(start)).fetchTrip("a", "b")
        assertEquals(Status.Empty, answer.status)
        assertEquals(null, answer.trouble)
        val other = SncfResponse.Body(body.replace("no_solution", "internal_error"))
        assertEquals(Trouble.INVALID, SncfDepartureSource({ other }, RequestBudget(), MutableClock(start)).fetchTrip("a", "b").trouble)
    }

    @Test
    fun `surfaces refreshing together share one answer but never a failure`() {
        var calls = 0
        var answer: SncfResponse = SncfResponse.Offline
        val clock = MutableClock(start)
        val source = SncfDepartureSource({ calls++; answer }, RequestBudget(), clock)
        repeat(2) { source.fetchTrip("a", "b") }
        assertEquals(2, calls)
        answer = trips
        repeat(5) { assertEquals(Status.Available, source.fetchTrip("a", "b").status) }
        assertEquals(4, calls) // real time + timetable, once
        clock.now = start.plusSeconds(31)
        source.fetchTrip("a", "b")
        assertEquals(5, calls)
    }

    @Test
    fun `empty successful trip clears the previous cache`() {
        var response: SncfResponse = trips
        val clock = MutableClock(start)
        val source = SncfDepartureSource({ response }, RequestBudget(), clock)
        source.fetchTrip("a", "b")
        clock.now = start.plusSeconds(31)
        response = SncfResponse.Body("""{"context":{"timezone":"Europe/Paris"},"journeys":[]}""")
        assertEquals(Status.Empty, source.fetchTrip("a", "b").status)
        clock.now = start.plusSeconds(62)
        response = SncfResponse.Offline
        assertEquals(emptyList(), source.fetchTrip("a", "b").departures)
    }
}
