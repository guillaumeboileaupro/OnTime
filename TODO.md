# OnTime - plan a cases

## Charge restante - 24 decembre 2026

Estimation de finalisation du perimetre actuel : **1-2 h de travail actif**, hors temps d'attente et recette materielle. Ne pas ajouter de nouvelles fonctionnalites.

- Verifier et terminer les correctifs de la PR #27 (main) puis de la PR #29 (dependante de #27) concernant les departs SNCF et les echecs de mise a jour.
- Qualifier les horaires et le widget sur le candidat retenu ; distinguer CI/emulateur et observation sur telephone reel.
- Verifier la distribution et les notes de version ; attendre l'accord du proprietaire avant fusion ou release.

Les cases historiques ci-dessous ne sont pas modifiees. L'estimation est provisoire et ne constitue pas une preuve de recette.

Etat au 2026-10-10. PRs empilees non mergees : #12 -> #13 -> #15 -> #16 -> #17
-> #18 -> #19 -> #20. Cible : Android (dev/CI sous Linux), reseaux SNCF et
Lignes d'Azur des Alpes-Maritimes.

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
  reassocies par nom exact, verifie sur l'API reelle le 2026-12-24 (#29).
- [ ] Issue #28 : retour des departs observe sur OPPO, appli et deux widgets.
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
- [ ] Nouveau widget valide par Guillaume.
- [ ] Ajout, redimensionnement, deux instances et ecran eteint observes sur OPPO.

## Rappels (issue #7)

- [x] Creneaux reguliers + rappel ponctuel, alerte 5 min avant, retard/suppression
  geres, replanification au redemarrage, logique testee (#20).
- [ ] Notification reelle observee sur OPPO : ecran eteint, Doze, economie d'energie.

## CI et distribution (issue #8)

- [x] CI Android verte sur chaque PR : tests, APK nomme par SHA, tests
  instrumentes sur emulateur.
- [x] Installations et mises a jour observees sur OPPO.
- [x] Procedure de release et attribution documentees (`docs/ANDROID_BUILD.md`);
  construction verifiee depuis un clone neuf sans `local.properties`.
- [ ] Premiere release, avec accord de Guillaume.
- [x] PRs #12 a #20 mergees par Guillaume (dans leurs branches empilees).
- [ ] PR #22 : amener l'ensemble dans `main`.

Ne cocher qu'avec preuve et reference de commit/PR. Revue/CI/appareil sont des
criteres distincts. Aucun merge ou publication automatique.
