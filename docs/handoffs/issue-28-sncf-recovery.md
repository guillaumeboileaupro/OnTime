# Handoff - issue 28, retour des horaires SNCF

- Role : implementation; revue independante a faire.
- Branche `fix/issue-28-sncf-recovery`, PR #29, empilee sur #27. SHA exact dans la PR.
- Cause : la SNCF a remplace ses identifiants de gare. Les trajets enregistres
  recevaient HTTP 404 `unknown_object`, affiche comme une panne de connexion.
- Corrections : `StationRepair` (reassociation par nom exact, jamais devinee);
  `no_solution` lu comme absence de train; numero de train lu dans
  `trip_short_name`; repli theorique rafraichi au-dela de 3 min (retour Codex P2).
- Tests locaux : `:core-domain:test :app:testDebugUnitTest :app:assembleDebug
  :app:compileDebugAndroidTestKotlin`, OK.
- API reelle, 2026-12-24 : anciens identifiants -> erreur, reassociation, puis
  6 departs temps reel Cros de Cagnes -> Nice-Ville. Execute sur JVM, pas sur telephone.
- Non verifie : telephone OPPO, widgets reels, mise a jour par-dessus l'installation.
- Version 0.3.0 (`versionCode` 3). APK public sans cle SNCF.
- Limite : un trajet sans nom enregistre ou au nom ambigu doit etre modifie a la main.
- Suite : revue, recette sur appareil, puis merge de #27 et #29 par Guillaume.
