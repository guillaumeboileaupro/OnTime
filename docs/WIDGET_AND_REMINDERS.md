# Widget et rappels

## Widget (issue #6)

Widget Glance `TripWidget`, un trajet enregistre par instance (choisi a l'ajout
par `TripWidgetConfigureActivity`, reconfigurable). Il affiche l'heure de
quitter la maison, le train et l'arrivee pour les trois prochains trains directs
atteignables, l'heure de verification et un bouton d'actualisation. Pas de
compte a rebours : Android n'actualise pas un widget a la minute en arriere-plan
(`updatePeriodMillis` = 30 min, minimum systeme), d'ou des heures absolues.
Actualisation aussi a la demande et quand un trajet change dans l'appli.
Appli et widgets partagent un seul client SNCF, budget de quota et cache.

Trois widgets : 2x2, 4x2 et tableau des departs 4x3 (badge TRAIN / TRAM L1 /
BUS 12, depart -> arrivee, retard « +N », heure de quitter la maison).
Configuration facultative : sans choix, le widget suit le trajet de l'accueil.
Parametres (menu) : compte a rebours, heure de depart de chez soi, trains
supprimes (desactive par defaut sur le widget; l'accueil les signale toujours).
Un train trop juste depuis chez soi (issue #26) reste visible jusqu'a son depart :
ligne « ⚡ juste » dans le tableau 4x3, ligne « ⚡ HH:mm trop juste » en 4x2/2x2
quand la place le permet, et en titre si plus aucun train n'est atteignable. Le
widget se rafraichit juste apres ce depart. Les rappels l'ignorent.

Quota : une reponse SNCF de moins de 30 s est partagee entre accueil, widgets et
rappels; ⏱ et ⌂ redessinent sans nouvel appel tant que la session du widget est
active. Un widget en echec reessaie seul apres 2 min (limite locale) ou 5 min
(reseau, serveur), telephone eveille; pas pour un acces refuse, un quota SNCF
atteint ou une gare introuvable.

## Rappels (issue #7)

- Choix de Guillaume : creneaux reguliers par trajet (jours + plage horaire de
  depart) et rappel ponctuel « Me prevenir » sur l'accueil; alerte 5 min avant
  l'heure de quitter la maison.
- Planification sans boucle reseau : 30 min avant l'ouverture du creneau, une
  requete choisit le premier train direct dont l'heure de depart de la maison
  tombe dans la plage; a l'heure de l'alerte, une requete confirme : retard ->
  alerte decalee, train disparu -> train suivant annonce comme remplacement,
  pas de reseau -> alerte « horaire non confirme ». Aucun train invente.
- Un emplacement d'alarme par trajet et par type : replanifier ne cree jamais
  de doublon; une notification par trajet remplace la precedente.
- Replanification au redemarrage, mise a jour, changement d'heure ou de fuseau,
  changement de l'autorisation d'alarmes exactes (`ReminderRescheduler`,
  recepteur exporte limite a ces evenements; les alarmes passent par un
  recepteur prive).
- Alarmes exactes si Android les autorise, sinon approximatives et annoncees.
  Permission de notification demandee a l'activation.
- Rappel manque (telephone eteint) dont le train est parti : abandonne sans
  notification trompeuse.
- Logique pure testee avec horloge controlee (`RemindersTest`) : planification,
  changement d'heure, choix dans la plage, retard, suppression, absence de donnees.
- Non observe a ce stade : Doze, economie d'energie OPPO, redemarrage reel.
