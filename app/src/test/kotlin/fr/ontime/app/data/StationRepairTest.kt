package fr.ontime.app.data

import fr.ontime.app.data.sncf.NearbyStation
import fr.ontime.app.data.sncf.StationSearchResult
import fr.ontime.domain.ProfileCommandResult
import fr.ontime.domain.ProfileChange
import fr.ontime.domain.ProfileDraft
import fr.ontime.domain.ProfileRepository
import fr.ontime.domain.ProfileSnapshot
import fr.ontime.domain.TravelProfile
import fr.ontime.domain.toProfile
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StationRepairTest {
    private val old = TravelProfile("t", "stop_area:SNCF:1", "stop_area:SNCF:2", 10, 2)
    private val renamed = old.copy(stopId = "stop_area:SNC:A:", destinationId = "stop_area:SNC:B:")
    private val clock = Clock.fixed(Instant.parse("2026-12-24T13:00:00Z"), ZoneOffset.UTC)

    private class Repository(var trip: TravelProfile) : ProfileRepository {
        override fun snapshot() = ProfileSnapshot.Data(listOf(trip), trip.id)
        override fun create(draft: ProfileDraft) = error("never creates")
        override fun update(id: String, draft: ProfileDraft): ProfileChange =
            draft.toProfile(id).also { if (it is ProfileChange.Success) trip = it.profile }
        override fun delete(id: String) = ProfileCommandResult.NotFound
        override fun select(id: String) = ProfileCommandResult.NotFound
    }

    private class Labels(private val label: String?) : TripLabelStore {
        override fun get(profileId: String) = label
        override fun put(profileId: String, label: String) = Unit
        override fun remove(profileId: String) = Unit
    }

    private val stations = listOf(
        NearbyStation("stop_area:SNC:X:", "Cagnes-sur-Mer (Cagnes-sur-Mer)"),
        NearbyStation("stop_area:SNC:A:", "Cros de Cagnes (Cagnes-sur-Mer)"),
        NearbyStation("stop_area:SNC:B:", "Nice-Ville (Nice)"),
    )

    @Test
    fun `relinks renamed stations by exact name and keeps the settings`() {
        val repository = Repository(old)
        val repair = StationRepair(repository, Labels("Cros de Cagnes → Nice Ville"), { StationSearchResult.Found(stations) }, clock)
        assertEquals(renamed, repair.repair(old))
        assertEquals(renamed, repository.trip)
    }

    @Test
    fun `another surface reuses the relinked trip without searching`() {
        val repair = StationRepair(Repository(renamed), Labels(null), { error("no search") }, clock)
        assertEquals(renamed, repair.repair(old))
    }

    @Test
    fun `never guesses an absent or ambiguous station and does not search again at once`() {
        val twin = stations + NearbyStation("stop_area:SNC:C:", "Nice-Ville (Ailleurs)")
        for (answer in listOf(stations.dropLast(1), twin)) {
            var searches = 0
            val repository = Repository(old)
            val repair = StationRepair(repository, Labels("Cros de Cagnes → Nice-Ville"), { searches++; StationSearchResult.Found(answer) }, clock)
            assertNull(repair.repair(old))
            assertNull(repair.repair(old))
            assertEquals(2, searches)
            assertEquals(old, repository.trip)
        }
    }

    @Test
    fun `a failed search is retried and an edit made meanwhile is kept`() {
        val repository = Repository(old)
        var answer: StationSearchResult = StationSearchResult.Error
        val edited = old.copy(walkingMinutes = 20)
        var onSearch = {}
        val repair = StationRepair(repository, Labels("Cros de Cagnes → Nice-Ville"), { onSearch(); answer }, clock)
        assertNull(repair.repair(old))
        answer = StationSearchResult.Found(stations)
        onSearch = { repository.trip = edited }
        assertNull(repair.repair(old))
        assertEquals(edited, repository.trip)
        onSearch = {}
        assertEquals(renamed.copy(walkingMinutes = 20), repair.repair(edited))
    }
}
