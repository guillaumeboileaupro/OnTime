package fr.ontime.app.data

import fr.ontime.app.data.sncf.NearbyStation
import fr.ontime.app.data.sncf.StationSearchResult
import fr.ontime.app.shortName
import fr.ontime.domain.ProfileChange
import fr.ontime.domain.ProfileDraft
import fr.ontime.domain.ProfileRepository
import fr.ontime.domain.ProfileSnapshot
import fr.ontime.domain.TravelProfile
import java.text.Normalizer
import java.time.Clock
import java.time.Duration
import java.time.Instant

/**
 * Relinks a saved trip after the SNCF replaced its stop area identifiers (issue
 * #28: `stop_area:SNCF:<UIC>` became `stop_area:SNC:...`). Both stations are
 * searched by their saved names, and the trip only changes when each name
 * matches exactly one station: a station is never guessed.
 */
class StationRepair(
    private val repository: ProfileRepository,
    private val labels: TripLabelStore,
    private val search: (String) -> StationSearchResult,
    private val clock: Clock,
) {
    private val unresolved = mutableMapOf<TravelProfile, Instant>()

    /** The relinked trip, or null when it could not be repaired. */
    @Synchronized
    fun repair(trip: TravelProfile): TravelProfile? {
        val saved = saved(trip.id) ?: return null
        // Already relinked by another surface, or edited since [trip] was read.
        if (saved.stopId != trip.stopId || saved.destinationId != trip.destinationId) return saved
        val now = clock.instant()
        if (unresolved[saved]?.let { now < it + RETRY_AFTER } == true) return null

        val names = labels.get(saved.id)?.split(SEPARATOR)?.takeIf { it.size == 2 } ?: return null
        val origin = search(names[0]) as? StationSearchResult.Found ?: return null
        val destination = search(names[1]) as? StationSearchResult.Found ?: return null
        val from = origin.stations.matching(names[0])
        val to = destination.stations.matching(names[1])
        if (from == null || to == null || (from == saved.stopId && to == saved.destinationId)) {
            unresolved[saved] = now
            return null
        }
        // The searches take time: never overwrite an edit made meanwhile.
        if (saved(saved.id) != saved) return null
        val draft = ProfileDraft(from, to, saved.walkingMinutes, saved.marginMinutes)
        return (repository.update(saved.id, draft) as? ProfileChange.Success)?.profile
    }

    private fun saved(id: String) =
        (repository.snapshot() as? ProfileSnapshot.Data)?.profiles?.firstOrNull { it.id == id }

    private fun List<NearbyStation>.matching(name: String): String? =
        filter { comparable(it.name) == comparable(name) }.map { it.stopAreaId }.distinct().singleOrNull()

    /** "Nice Ville" and "Nice-Ville (Nice)" are the same station name. */
    private fun comparable(name: String) =
        Normalizer.normalize(shortName(name), Normalizer.Form.NFD).lowercase().filter { it.isLetterOrDigit() }

    private companion object {
        const val SEPARATOR = " → "
        val RETRY_AFTER: Duration = Duration.ofMinutes(10)
    }
}
