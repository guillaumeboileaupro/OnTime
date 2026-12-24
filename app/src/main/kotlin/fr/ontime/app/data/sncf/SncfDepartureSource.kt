package fr.ontime.app.data.sncf

import fr.ontime.domain.Departure
import fr.ontime.domain.RequestBudget
import fr.ontime.domain.Status
import java.time.Clock
import java.time.Duration
import java.time.Instant

enum class Trouble(val label: String) {
    ACCESS("Accès SNCF refusé"),
    QUOTA("Quota SNCF atteint"),
    LOCAL("Limite locale atteinte"),
    NETWORK("Connexion impossible ou délai dépassé"),
    SERVER("Service SNCF indisponible"),
    REQUEST("Requête SNCF refusée"),
    INVALID("Réponse SNCF invalide"),
    STATION("Gare introuvable, modifiez le trajet"),
}

data class SncfSnapshot(
    val status: Status,
    val departures: List<Departure> = emptyList(),
    val trouble: Trouble? = null,
    val lastSuccess: Instant? = null,
    val theoretical: Boolean = false,
)

internal val MAX_DATA_AGE: Duration = Duration.ofMinutes(3)

/**
 * Fetches departures through the shared [budget]. When the budget refuses a
 * call, the last successful answer for that stop is returned unchanged so its
 * `fetchedAt` lets the selector report it as stale; no departure is invented.
 */
class SncfDepartureSource(
    private val api: SncfApi,
    private val budget: RequestBudget,
    private val clock: Clock,
) {
    private val cache = mutableMapOf<String, List<Departure>>()

    /** Next departures at a stop area, all lines and directions. */
    fun fetch(stopAreaId: String): SncfSnapshot = load(stopAreaId) { api, now ->
        val response = api.get(
            "/stop_areas/${encodeSegment(stopAreaId)}/departures?count=10&data_freshness=realtime&disable_geojson=true",
        )
        (response as? SncfResponse.Body)?.let { parseSncfDepartures(it.json, now) }
    }

    /**
     * Next direct trains from [originId] to [destinationId], with arrival times,
     * delays and cancellations. The timetable used to spot removed trains is
     * reused for [TIMETABLE_REUSE] to spare the daily quota, and an answer younger
     * than [SHARED_ANSWER] serves the home screen, widgets and reminders alike.
     */
    @Synchronized
    fun fetchTrip(originId: String, destinationId: String): SncfSnapshot {
        val key = "$originId>$destinationId"
        val now = clock.instant()
        successes[key]?.let { last ->
            if (Duration.between(last, now) in Duration.ZERO..SHARED_ANSWER) return available(cache[key].orEmpty())
        }
        if (!budget.tryAcquire(now)) return degraded(key, now, Trouble.LOCAL)
        val response = journeys(api, originId, destinationId, "realtime", REALTIME_COUNT)
        val realtime = (response as? SncfResponse.Body)?.let { parseSncfTrains(it.json, originId, now) }
        if (realtime == null) {
            val cause = when (response) {
                SncfResponse.Unauthorized -> Trouble.ACCESS
                SncfResponse.QuotaExceeded -> Trouble.QUOTA
                SncfResponse.Offline -> Trouble.NETWORK
                SncfResponse.Server -> Trouble.SERVER
                SncfResponse.UnknownStop -> Trouble.STATION
                SncfResponse.Failed -> Trouble.REQUEST
                is SncfResponse.Body -> Trouble.INVALID
            }
            val cached = degraded(key, now, cause)
            if (cached.departures.isNotEmpty() || cause !in listOf(Trouble.SERVER, Trouble.INVALID)) return cached
            // Only use a fresh, budgeted schedule. Never infer cancellations from a failed request.
            val schedule = timetable(api, originId, destinationId, now, MAX_DATA_AGE).orEmpty()
                .map { it.departure }
                .filter { it.departureAt > now && Duration.between(it.fetchedAt, now) in Duration.ZERO..MAX_DATA_AGE }
            return if (schedule.isEmpty()) cached else cached.copy(
                status = Status.Available, departures = schedule, theoretical = true,
            )
        }
        val schedule = if (realtime.isEmpty()) null else timetable(api, originId, destinationId, now)
        val result = if (schedule == null) realtime.map { it.departure } else mergeCancellations(realtime, schedule)
        cache[key] = result
        successes[key] = now
        return available(result)
    }

    private val successes = mutableMapOf<String, Instant>()

    private fun degraded(key: String, now: Instant, trouble: Trouble): SncfSnapshot {
        val last = successes[key]
        val future = cache[key].orEmpty().filter {
            !it.cancelled && it.departureAt > now && Duration.between(it.fetchedAt, now) in Duration.ZERO..MAX_DATA_AGE
        }
        val status = when {
            future.isNotEmpty() -> Status.Available
            trouble == Trouble.LOCAL || last != null -> Status.Stale
            else -> Status.Error
        }
        return SncfSnapshot(status, future, trouble, last)
    }

    private val timetables = mutableMapOf<String, Pair<java.time.Instant, List<SncfTrain>>>()

    private fun timetable(
        api: SncfApi,
        originId: String,
        destinationId: String,
        now: Instant,
        reuse: Duration = TIMETABLE_REUSE,
    ): List<SncfTrain>? {
        val key = "$originId>$destinationId"
        timetables[key]?.takeIf { Duration.between(it.first, now) <= reuse }?.let { return it.second }
        if (!budget.tryAcquire(now)) return timetables[key]?.second
        val trains = (journeys(api, originId, destinationId, "base_schedule", TIMETABLE_COUNT) as? SncfResponse.Body)
            ?.let { parseSncfTrains(it.json, originId, now) } ?: return null
        timetables[key] = now to trains
        return trains
    }

    private fun journeys(api: SncfApi, originId: String, destinationId: String, freshness: String, count: Int): SncfResponse =
        api.get(
                "/journeys?from=${encodeSegment(originId)}&to=${encodeSegment(destinationId)}" +
                    "&max_nb_transfers=0&count=$count&data_freshness=$freshness&disable_geojson=true",
        )

    @Synchronized
    private fun load(key: String, request: (SncfApi, java.time.Instant) -> List<Departure>?): SncfSnapshot {
        if (!budget.tryAcquire(clock.instant())) {
            return cache[key]?.let(::available) ?: SncfSnapshot(Status.Stale)
        }
        val departures = request(api, clock.instant()) ?: return SncfSnapshot(Status.Error)
        cache[key] = departures
        return available(departures)
    }

    private companion object {
        const val REALTIME_COUNT = 6
        const val TIMETABLE_COUNT = 10
        val SHARED_ANSWER: Duration = Duration.ofSeconds(30)
        val TIMETABLE_REUSE: java.time.Duration = java.time.Duration.ofMinutes(10)
    }

    private fun available(departures: List<Departure>) =
        SncfSnapshot(if (departures.isEmpty()) Status.Empty else Status.Available, departures)
}
