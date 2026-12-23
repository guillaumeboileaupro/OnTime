package fr.ontime.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import fr.ontime.app.data.sncf.SncfSnapshot
import fr.ontime.app.data.sncf.Trouble
import fr.ontime.domain.Departure
import fr.ontime.domain.Mode
import fr.ontime.domain.Quality
import fr.ontime.domain.Selection
import fr.ontime.domain.Status
import fr.ontime.domain.TravelProfile
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clock = Clock.fixed(Instant.parse("2026-10-09T06:30:00Z"), ZoneOffset.UTC)
    private val trip = TravelProfile("trip", "stop_area:TEST:1", "stop_area:TEST:2", 7, 2)
    private val departure = Departure(
        provider = "test",
        journeyId = "journey:TEST:1",
        stopId = trip.stopId,
        lineId = "line:TEST:1",
        directionId = "route:TEST:1",
        destination = "Ville d'essai",
        mode = Mode.Train,
        departureAt = Instant.parse("2026-10-09T06:42:00Z"),
        fetchedAt = clock.instant(),
        quality = Quality.Realtime,
        cancelled = false,
        arrivalAt = Instant.parse("2026-10-09T07:09:00Z"),
    )

    @Test
    fun distinguishesQuotaFromNetworkAndClearsWarningOnRecovery() {
        var current by mutableStateOf(
            HomeState.Ready(
                Selection(Status.Error), clock.instant(),
                degraded = SncfSnapshot(Status.Error, trouble = Trouble.QUOTA),
            ),
        )
        composeRule.setContent { OnTimeTheme { HomeScreen(current, trip, null, clock, {}, {}) } }
        composeRule.onNodeWithText("Quota SNCF atteint").assertIsDisplayed()
        composeRule.onNodeWithText("Tentative à 08:30").assertExists()
        current = HomeState.Ready(Selection(Status.Available, departure), clock.instant())
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Quota SNCF atteint").assertDoesNotExist()
        composeRule.onNodeWithText("Vérifié à 08:30").assertExists()
    }

    @Test
    fun showsWhenToLeaveInPlainFrench() {
        composeRule.setContent {
            OnTimeTheme {
                HomeScreen(
                    HomeState.Ready(Selection(Status.Available, departure), clock.instant()),
                    trip, "Gare d'essai → Ville d'essai", clock, {}, {},
                )
            }
        }
        composeRule.onNodeWithText("Gare d'essai → Ville d'essai").assertIsDisplayed()
        composeRule.onNodeWithText("3 min").assertIsDisplayed()
        composeRule.onNodeWithText("Quittez la maison à 08:33").assertIsDisplayed()
        composeRule.onNodeWithText("Train de 08:42, arrivée 09:09").assertIsDisplayed()
        composeRule.onNodeWithText("Direction Ville d'essai").assertIsDisplayed()
        composeRule.onNodeWithText("SNCF", substring = true).assertIsDisplayed()
    }

    @Test
    fun keepsATooTightTrainVisibleWithoutCallingItCancelled() {
        // Issue 26: the 08:35 train leaves before 7+2 min would get us there, yet it still runs.
        val tight = departure.copy(journeyId = "journey:TEST:0", departureAt = Instant.parse("2026-10-09T06:35:00Z"))
        composeRule.setContent {
            OnTimeTheme {
                HomeScreen(
                    HomeState.Ready(Selection(Status.Available, departure), clock.instant(), tight = listOf(tight)),
                    trip, null, clock, {}, {},
                )
            }
        }
        composeRule.onNodeWithText("Train de 08:35 : trop juste", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("supprimé", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Train de 08:42, arrivée 09:09").assertIsDisplayed()
    }

    @Test
    fun explainsEveryOtherStateWithoutTechnicalWords() {
        var state by mutableStateOf<HomeState>(HomeState.NoTrip)
        composeRule.setContent { OnTimeTheme { HomeScreen(state, trip.takeIf { state is HomeState.Ready }, null, clock, {}, {}) } }
        listOf(
            HomeState.NoTrip to "Aucun trajet",
            HomeState.NoKey to "Horaires indisponibles",
            HomeState.Ready(Selection(Status.Empty), clock.instant()) to "Aucun train à prendre",
            HomeState.Ready(Selection(Status.Stale), clock.instant()) to "Horaires pas à jour",
            HomeState.Ready(Selection(Status.Error), clock.instant()) to "Horaires indisponibles",
        ).forEach { (next, title) ->
            state = next
            composeRule.waitForIdle()
            composeRule.onNodeWithText(title).assertIsDisplayed()
        }
    }

    @Test
    fun staysReadableWithDoubleFontSizeAndAccessibleTargets() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                OnTimeTheme {
                    androidx.compose.foundation.layout.Column(
                        androidx.compose.ui.Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    ) {
                        HomeScreen(
                            HomeState.Ready(Selection(Status.Available, departure), clock.instant()),
                            trip, "Gare d'essai → Ville d'essai", clock, {}, {},
                        )
                    }
                }
            }
        }
        composeRule.onNode(hasText("Partir dans") and isHeading()).assertExists()
        composeRule.onNodeWithText("3 min").assertIsDisplayed()
        composeRule.onNode(hasClickAction() and hasText("Actualiser", substring = true))
            .assertHeightIsAtLeast(48.dp)
    }
}
