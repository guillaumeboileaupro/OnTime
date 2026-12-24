# OnTime - plan a cases

Etat au 2026-12-24. `main` contient #27, #29 (via #31) et #30. Cible : Android
(dev/CI sous Linux), reseaux SNCF et Lignes d'Azur des Alpes-Maritimes.

## A faire maintenant

- [x] PR #32 (version 0.3.1, widgets) : revue Codex sans constat sur `1a0b78f`,
  merge et publication demandes par Guillaume.
- [x] Widgets verifies par Guillaume sur OPPO avec la 0.3.1 (2026-12-24).
- [x] 0.3.1 installee sur le Fairphone, confirme par Guillaume (2026-12-24).

## Socle

- [x] Restaurer la base GadgetTech et conserver la provenance.
- [x] Archiver le materiel GadgetTech hors build/CI (`archive/gadgettech/`, #15).
- [x] Logo fourni inchange; palette mesuree sur le logo `#DDD9D0` / `#282828`
  et icone adaptative validee par Guillaume (#17).
- [x] Cadrage partage Claude/Codex et skills locaux.
- [x] Issue #1 : extraction du domaine transport (fermee).

## Application (issue #3)

- [x] Android Kotlin/Compose, domaine Kotlin pur teste hors Android (#12).
- [x] APK installe et lance sur OPPO CPH2145 via adb (2026-10-10).
- [x] Accueil en francais : partir dans X min, quitter la maison, train et
  arrivee, etats vide / perime / indisponible expliques (#18).
- [x] Menu burger (Prochain depart, Mes trajets, A propos avec copyright) et
  elements de demonstration retires (#18).

## Donnees transport (issues #2, #4)

- [x] Client API SNCF, cle hors depot, quota partage <= 4820 appels/jour (#16, #18).
- [x] Trains directs depart -> destination avec arrivee, toutes les directions
  d'une gare, recherche par nom, gare la plus proche + marche (#16, #18).
- [x] Appels reels verifies (curl) et parcours observe sur OPPO.
- [x] Lignes d'Azur (bus et tram) sans cle : arrets du GTFS, departs du
  GTFS-RT, verifie sur donnees reelles (Massena -> Gare Thiers, tram L1).
- [ ] Trains supprimes et code 429 observes sur donnees reelles.
- [x] Issue #2 : doublons, TLS, fraicheur et limites documentes
  (`docs/DATA_RELIABILITY.md`).
- [x] Issue #28 : cause identifiee (identifiants de gare SNCF remplaces), trajets
  reassocies par nom exact, verifie sur l'API reelle le 2026-12-24 (#29, #31).
- [x] Issue #28 : departs temps reel observes sur l'accueil de l'OPPO (0.3.0,
  2026-12-24).
- [x] Issue #28 : widgets de nouveau fonctionnels, confirme par Guillaume (0.3.1).
- [x] Issue #26 : train trop juste garde visible jusqu'a son depart (#27, tests).

## Trajets (issue #5)

- [x] Trajet = gare de depart + destination, marche, marge; persistance stricte,
  validation, calcul avec horloge controlee (#13, #18).
- [x] Liste « Trajets enregistres », migration des anciens trajets sans
  effacement silencieux, clavier ferme apres saisie (#18).
- [ ] TalkBack, grande police et mode hors ligne verifies sur appareil.

## Widget (issue #6)

- [x] Premier widget Glance par trajet, configuration a l'ajout (#19).
- [x] Widget refait : compte a rebours natif, tailles 2x2 et 4x2.
- [x] Widgets bloques sur « Limite locale atteinte » (vu sur OPPO en 0.3.0) :
  reponse partagee 30 s, ⏱/⌂ sans nouvel appel, nouvel essai automatique (#32,
  tests unitaires).
- [ ] Origine des appels ayant epuise la limite locale confirmee sur appareil.
- [x] Nouveau widget valide par Guillaume (0.3.1, 2026-12-24).
- [ ] Ajout, redimensionnement, deux instances et ecran eteint observes sur OPPO.

## Rappels (issue #7)

- [x] Creneaux reguliers + rappel ponctuel, alerte 5 min avant, retard/suppression
  geres, replanification au redemarrage, logique testee (#20).
- [x] Notification reelle recue sur OPPO, ecran eteint, confirme par Guillaume (0.3.1).
- [ ] Notification verifiee en Doze prolonge et en economie d'energie.

## CI et distribution (issue #8)

- [x] CI Android verte sur chaque PR : tests, APK nomme par SHA, tests
  instrumentes sur emulateur.
- [x] Installations et mises a jour observees sur OPPO.
- [x] Procedure de release et attribution documentees (`docs/ANDROID_BUILD.md`);
  construction verifiee depuis un clone neuf sans `local.properties`.
- [x] Premiere pre-version publiee : `v0.3.0`, APK sans cle SNCF (2026-12-24).
- [x] Premiere version stable publiee : `v0.3.1`, accueil et widgets verifies sur
  OPPO, accord de Guillaume (2026-12-24).
- [x] PRs #12 a #20 mergees par Guillaume (dans leurs branches empilees).
- [x] PR #22 : ensemble amene dans `main`.

Ne cocher qu'avec preuve et reference de commit/PR. Revue/CI/appareil sont des
criteres distincts. Aucun merge ou publication automatique.
