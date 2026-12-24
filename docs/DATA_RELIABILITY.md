# Fiabilite des horaires (issue #2)

| Exigence | Etat | Preuve |
|---|---|---|
| Instants complets, calcul UTC, affichage Europe/Paris | Fait | `DateTimeParserTest` (offset, `Z`, minuit, calendrier, heure d'ete); heures Navitia locales resolues avec `context.timezone`, test du changement d'heure d'automne (`SncfTripParsingTest`) |
| Reponses validees, erreurs propagees, aucune donnee de demo presentee comme reelle | Fait | Parseurs : corps malforme -> erreur (`SncfDepartureParserTest`, `SncfTripParsingTest`); fixtures de demo supprimees (#18) |
| Distinguer temps reel, theorique, vide, erreur, perime, annule | Fait | `Quality.Realtime/Scheduled`, `Status.Empty/Error/Stale`, `cancelled` exclu de la selection (`DepartureSelectorTest`); source et heure de collecte (`fetchedAt`, « Verifie a ») |
| Pas de doublon | Fait | Dedoublonnage par course (`vehicle_journey`), test dedie |
| Aucun horaire extrapole ou service fictif | Fait | `DepartureSelectorTest` (« never invents a service »), rappels : `RemindersTest` |
| TLS actif, aucun secret dans sources/logs/artefacts | Fait | HTTPS uniquement, aucune `TrustManager`/`HostnameVerifier` personnalisee, trafic en clair interdit (targetSdk 36); cle dans `local.properties` ignore, APK de CI sans cle; client TLS 1.3 GadgetTech archive hors build |
| Cache avec fraicheur visible | Fait | Cache memoire par trajet partage appli/widget; « Verifie a HH:mm »; au-dela de 3 min les donnees sont « pas a jour » |
| Limites documentees | Fait | Ci-dessous |

## Limites connues

- Temps reel garanti par la SNCF seulement pour TGV et Intercites; un TER sans
  estimation est affiche « Horaire prevu (sans temps reel) ».
- Suppressions SNCF : la SNCF retire le train de la reponse temps reel au lieu
  de le marquer (observe le 2026-10-10 : trains 6168, 881142 et 6180 presents
  dans l'horaire prevu, absents du temps reel et du tableau des departs). L'appli
  compare donc `/journeys` temps reel et horaire prevu (`base_schedule`, mis en
  cache 10 min) : un train prevu absent du temps reel, dans la periode couverte,
  est affiche « supprime ». Les trains sont compares par `trip_short_name`
  (depuis le 2026-12-24, `headsign` n'est plus un numero). Retard = depart reel - `base_departure_date_time`;
  cause lue dans les `disruptions` liees a la section.
- Lignes d'Azur : courses `CANCELED` et arrets `SKIPPED` (depart ou arrivee)
  affiches supprimes; le flux ne publie pas l'horaire prevu, donc pas de retard
  chiffre pour le bus et le tram.
- Code 429 (quota) non observe; le quota est garanti cote appli (<= 4820/jour).
- Cache en memoire uniquement : apres arret de l'appli, il faut le reseau.
- Lignes d'Azur non integre (issue #4).
