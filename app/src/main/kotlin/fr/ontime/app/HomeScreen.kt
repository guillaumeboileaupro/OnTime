package fr.ontime.app

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import fr.ontime.domain.Departure
import fr.ontime.domain.HomeDepartureCalculator
import fr.ontime.domain.Mode
import fr.ontime.app.data.sncf.SncfSnapshot
import fr.ontime.domain.Quality
import fr.ontime.domain.Selection
import fr.ontime.domain.Status
import fr.ontime.domain.TravelProfile
import fr.ontime.domain.reminderAt
import androidx.compose.material3.Button
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Europe/Paris"))

sealed interface HomeState {
    data object NoKey : HomeState
    data object NoTrip : HomeState
    data object Loading : HomeState
    data class Ready(
        val selection: Selection,
        val checkedAt: Instant,
        /** Cancelled departures before the recommended one, to warn about. */
        val cancelled: List<Departure> = emptyList(),
        /** Departures still leaving but too soon to make it from home (catchable if already on the way). */
        val tight: List<Departure> = emptyList(),
        val degraded: SncfSnapshot? = null,
    ) : HomeState
}

@Composable
fun HomeScreen(
    state: HomeState,
    trip: TravelProfile?,
    tripLabel: String?,
    clock: Clock,
    onOpenTrips: () -> Unit,
    onRefresh: () -> Unit,
    reminderNote: String? = null,
    onRemind: ((Departure) -> Unit)? = null,
    options: DisplayOptions = DisplayOptions(),
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (trip != null) {
            Text(tripLabel ?: "Trajet enregistré", style = MaterialTheme.typography.titleMedium)
        }
        Column(
            modifier = Modifier.fillMaxWidth().border(2.dp, Ink).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (state) {
                HomeState.NoKey -> StateCard(
                    "Horaires indisponibles",
                    "Cette version ne contient pas de clé SNCF : les horaires ne peuvent pas être récupérés.",
                )
                HomeState.NoTrip -> StateCard(
                    "Aucun trajet",
                    "Choisissez votre gare et votre direction pour savoir quand partir de chez vous.",
                )
                HomeState.Loading -> StateCard("Recherche des horaires…", "Interrogation de la SNCF en cours.")
                is HomeState.Ready -> {
                    state.cancelled.forEach { CancelledLine(it) }
                    state.tight.filterNot { it.departureAt.isBefore(clock.instant()) }.forEach { TightLine(it) }
                    val warning = state.degraded
                    if (warning != null && state.selection.departure == null) {
                        StateCard("Horaires non confirmés", warning.notice())
                    } else {
                        warning?.let { Text(it.notice(), style = MaterialTheme.typography.titleMedium) }
                        SelectionContent(state.selection, requireNotNull(trip), clock, options, warning != null)
                    }
                }
            }
        }
        val next = (state as? HomeState.Ready)?.selection?.departure
        if ((state as? HomeState.Ready)?.degraded == null && next != null && trip != null && onRemind != null) {
            val remindAt = trip.reminderAt(next)
            if (remindAt.isAfter(clock.instant())) {
                Button(onClick = { onRemind(next) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Me prévenir à ${TimeFormat.format(remindAt)}", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        reminderNote?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        if (state is HomeState.Ready) {
            val label = if (state.degraded != null || state.selection.status in listOf(Status.Error, Status.Stale)) "Tentative à" else "Vérifié à"
            Text("$label ${TimeFormat.format(state.checkedAt)}", style = MaterialTheme.typography.labelMedium)
            OutlinedButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Actualiser", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (state == HomeState.NoTrip) {
            OutlinedButton(onClick = onOpenTrips, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Créer mon trajet", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SelectionContent(selection: Selection, trip: TravelProfile, clock: Clock, options: DisplayOptions, degraded: Boolean) {
    when (selection.status) {
        Status.Available -> DepartureCard(requireNotNull(selection.departure), trip, clock, options, degraded)
        Status.Empty -> StateCard(
            "Aucun train à prendre",
            "Aucun train direct atteignable n'est annoncé pour ce trajet avec " +
                "${walkAndMargin(trip)}.",
        )
        Status.Stale -> StateCard(
            "Horaires pas à jour",
            "Les derniers horaires reçus sont trop anciens : aucun départ n'est proposé pour éviter une erreur.",
        )
        Status.Error -> StateCard(
            "Horaires indisponibles",
            "Impossible de confirmer les horaires. Réessayez plus tard.",
        )
    }
}

@Composable
private fun DepartureCard(departure: Departure, trip: TravelProfile, clock: Clock, options: DisplayOptions, degraded: Boolean) {
    val leave = HomeDepartureCalculator(clock).calculate(departure.departureAt, trip)
    // Same choice as the widget: countdown, leave time, or the departure time when both are off.
    val (heading, figure) = when {
        options.countdown -> "Partir dans" to "${leave.timeUntilLeave.toMinutes()} min"
        options.leaveTime -> "Quittez la maison à" to TimeFormat.format(leave.leaveAt)
        else -> "Prochain départ" to TimeFormat.format(departure.departureAt)
    }
    Text(heading, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    Text(figure, style = MaterialTheme.typography.displayLarge)
    if (options.countdown && options.leaveTime) {
        Text("Quittez la maison à ${TimeFormat.format(leave.leaveAt)}", style = MaterialTheme.typography.titleMedium)
    }
    Text(
        buildAnnotatedString {
            append("${modeLabel(departure.mode)} de ")
            // Late: timetabled time struck through, then the corrected time.
            departure.scheduledAt?.takeIf { departure.delayMinutes != null }?.let {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(TimeFormat.format(it)) }
                append(" ")
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(TimeFormat.format(departure.departureAt)) }
            departure.arrivalAt?.let { append(", arrivée ${TimeFormat.format(it)}") }
        },
        style = MaterialTheme.typography.bodyLarge,
    )
    departure.delayMinutes?.let { delay ->
        Text("En retard de ${formatDelay(delay)}", style = MaterialTheme.typography.titleMedium)
    }
    departure.disruption?.let { Text("Cause : $it", style = MaterialTheme.typography.bodyMedium) }
    Text("Direction ${shortName(departure.destination)}", style = MaterialTheme.typography.bodyMedium)
    Text(
        "${sourceLabel(departure.provider)} · ${if (degraded) "Non confirmé" else qualityLabel(departure.quality)} · ${walkAndMargin(trip)}",
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun CancelledLine(departure: Departure) {
    Text(
        "⚠ ${modeLabel(departure.mode)} de ${TimeFormat.format(departure.departureAt)} supprimé" +
            (departure.disruption?.let { " ($it)" } ?: ""),
        style = MaterialTheme.typography.titleMedium,
    )
}

/** A train that still runs but cannot be reached from home in time: never presented as cancelled. */
@Composable
private fun TightLine(departure: Departure) {
    Text(
        "⚡ ${modeLabel(departure.mode)} de ${TimeFormat.format(departure.departureAt)} : trop juste depuis chez vous, " +
            "encore possible si vous êtes déjà en route",
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun StateCard(title: String, detail: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
    Text(detail, style = MaterialTheme.typography.bodyLarge)
}

private fun walkAndMargin(trip: TravelProfile) =
    "${trip.walkingMinutes} min de marche + ${trip.marginMinutes} min de marge"

/** Drops the trailing "(Commune)" the SNCF API appends to stop and destination names. */
internal fun shortName(name: String): String = name.replace(Regex("""\s*\([^()]*\)\s*$"""), "").ifBlank { name }

/** "10 min" or "3 h 40": readable delay. */
internal fun formatDelay(minutes: Long): String =
    if (minutes < 60) "$minutes min" else "${minutes / 60} h ${"%02d".format(minutes % 60)}"

internal fun modeLabel(mode: Mode) = when (mode) {
    Mode.Train -> "Train"
    Mode.Rer -> "RER"
    Mode.Metro -> "Métro"
    Mode.Tram -> "Tram"
    Mode.Bus -> "Bus"
}

private fun sourceLabel(provider: String) = if (provider == "lignes-azur") "Lignes d'Azur" else "SNCF"

private fun qualityLabel(quality: Quality) = when (quality) {
    Quality.Realtime -> "Horaire en temps réel"
    Quality.Scheduled -> "Horaire prévu (sans temps réel)"
    Quality.Estimated -> "Horaire estimé"
}

internal fun SncfSnapshot.notice(): String {
    val label = requireNotNull(trouble).label
    val time = departures.firstOrNull()?.fetchedAt ?: lastSuccess ?: return label
    val source = when {
        theoretical -> "Théorique"
        departures.isNotEmpty() -> "Cache"
        else -> "Dernier succès"
    }
    return "$label · $source ${TimeFormat.format(time)}"
}
