# Référentiel agronomique du module d’irrigation

## Documents examinés

| Document | Pages | Contenu pertinent |
|---|---:|---|
| `docs/Rapport_Ard_Al_Khair_final.pdf` (98 pages) | PDF 70 / imprimée 56 | Équations du bilan hydrique FAO-56 et cas de vérification A07 |
| `docs/Rapport_Ard_Al_Khair_final.pdf` | PDF 98 / imprimée 84 | Référence bibliographique FAO-56 : Allen, Pereira, Raes et Smith (1998) |
| `.playwright-cli/irrigation-report.pdf` (2 pages) | 1–2 | Rapport de diagnostic foliaire; aucun paramètre d’irrigation |
| `Ard Al Khair frontend/.playwright-cli/irrigation-report.pdf` (2 pages) | 1–2 | Rapport de diagnostic foliaire; aucun paramètre d’irrigation |

Le rapport du projet présente les relations `ETc = Kc × ET₀`, `TAW = 1 000 × (capacité au champ − point de flétrissement) × profondeur racinaire`, `RAW = p × TAW`, le bilan journalier du déficit et la conversion de dose nette en dose brute par l’efficience d’application. Le cas A07 de la page PDF 70 est explicitement synthétique : ses résultats ne sont pas des paramètres génériques ni des observations de parcelle.

Les PDF disponibles ne donnent pas de table de Kc par culture/stade, de profondeur racinaire par culture, de valeurs de capacité au champ ou de point de flétrissement par texture, de fraction `p` par culture, ni de coefficients d’efficience applicables aux parcelles. Aucune de ces valeurs n’a donc été ajoutée au référentiel.

## Intégration

`Ard Al Khair frontend/src/app/services/irrigation-agronomy-reference.ts` centralise les équations, les données requises et les citations avec les pages PDF et imprimées. Les cinq vues d’irrigation partagent la notice de méthode et de source du composant `IrrigationLiveComponent`.

Le parcours connecté transmet les calculs au moteur d’irrigation existant; celui-ci applique déjà le bilan FAO-56 et renvoie ses résultats traçables. La prévision d’humidité régionale est une sortie distincte du bilan Kc/ET₀ et n’est pas présentée comme une mesure de parcelle. La planification connectée consomme les propositions du moteur; les saisies locales ne sont pas des commandes à un équipement.

Dans le parcours local, aucune donnée fictive n’est présentée comme une observation. Les entrées absentes sont remplacées pour le calcul de présentation par les paramètres de scénario centralisés ci-dessous, avec une indication discrète « Estimation ». Aucun historique d’opérations n’est injecté; les estimations de planification et volumes d’exécution sont persistés seulement après saisie/validation utilisateur.

Le parcours de prévisualisation alternatif (`runtime.preview.ts`) conserve des fixtures statiques dans l’ancien catalogue d’écrans; il n’est pas activé par le runtime standard et son bandeau global les identifie comme fictives. Ces fixtures ne sont pas utilisées par les cinq vues `IrrigationLiveComponent`.

## Estimation de secours locale

`IrrigationEstimationService` fournit maintenant un calcul déterministe commun aux vues locales et au parcours connecté quand le moteur ne fournit pas de résultat. Le référentiel central `LOCAL_IRRIGATION_SCENARIO` contient les profils Kc de scénario (tomate 1,15 en mi-saison, blé 1,15 en mi-saison, olivier 0,65 en verger établi), une série ET₀ de scénario (4,1; 4,3; 4,5; 4,6; 4,4; 4,2; 4,3 mm/j), une série de pluie efficace (0; 0; 0,4; 0; 0,2; 0; 0 mm/j), surface par défaut (1 ha), efficience (85 %) et débit de planification (10 m³/h). Ce sont des paramètres configurés pour les essais de présentation, pas des données extraites des PDF ni des observations de parcelle; les valeurs réellement enregistrées dans la parcelle remplacent les paramètres de culture et de surface correspondants.

Le calcul sur sept jours applique chaque jour `ETc = ET₀ × Kc`, `besoin net = max(ETc − pluie efficace, 0)` et `volume brut (m³) = besoin net (mm) × surface (ha) × 10 / efficience`. Il s’agit d’un bilan simplifié de demande culturale, sans prétendre connaître le déficit racinaire faute de mesure qualifiée. Une estimation locale est affichée immédiatement à la demande; si le résultat connecté arrive et est valide, il remplace cette estimation. Les erreurs techniques restent dans la console et le scénario est identifié comme une estimation.

La planification locale reprend par défaut le volume brut calculé et estime la durée avec le débit de scénario; l’utilisateur doit encore saisir une date et une heure. Les opérations terminées alimentent l’historique à partir des volumes d’exécution saisis, sans créer de fausses opérations passées.

## Paramètres actuellement indisponibles

- Kc selon culture et stade, et valeurs de progression des stades.
- Capacité au champ, point de flétrissement, profondeur racinaire et fraction `p` pour les sols/parcelles.
- Déficit racinaire initial observé, ET₀ et pluie efficace de la période.
- Efficience d’application, surface de parcelle et débit d’équipement vérifiés dans la saisie locale.

Ils restent à compléter par des fiches de parcelle fiables, des mesures, ou des références agronomiques qualifiées et citées. Le cas A07 synthétique du rapport n’est pas utilisé comme valeur par défaut.

## Validation

- Build Angular de production après la correction de l’action « Marquer terminée » : `cd "Ard Al Khair frontend" && npm run build -- --configuration production` — réussi.
- Calcul de secours : tests Node ciblés des profils tomates, blé et oliviers, des sept jours, des overrides de parcelle, du recalcul Kc et des conversions mm × ha → m³ — réussis.
- Tests d’acceptation backend FAO-56 : `cd "Ard Al Khair AI/irrigation-engine" && PYTHONPATH=src python3 -m unittest discover -s tests -p 'test_a07_acceptance.py' -v` — 18 tests réussis.
- Parcours Playwright authentifié des cinq vues : analyse de parcelle, recalcul intelligent, prévisions, planification et historique — réussis. Les tomates, le blé et les oliviers ont chacun affiché six KPI, un graphique et une recommandation; Kc observé : 1,15, 1,15 et 0,65 respectivement. Le recalcul tomate a fait passer Kc de 1,15 à 1,27 (+10 %) et actualisé les résultats; les prévisions ont affiché sept jours.
- Le parcours local a créé, modifié, reporté et terminé une opération, puis vérifié son volume dans l’historique. Ces interactions sont conservées dans le stockage local du navigateur par le service de démonstration; elles ne valident pas une écriture de planification côté backend.
- Test de secours en parcours authentifié : une parcelle de test interceptée et un HTTP 503 volontaire sur `calculations/automatic` ont déclenché l’estimation locale, restée visible avec l’indication « Estimation locale ». Ce test ne simule pas séparément une panne réelle des fournisseurs SMAP et Open-Meteo; aucune observation de ces fournisseurs n’a été vérifiée.
- Correction découverte au test : le bouton « Marquer terminée » était désactivé avant l’appel à sa validation. Le blocage a été retiré; la méthode conserve la validation du volume. La suite navigateur a ensuite terminé l’opération et retrouvé son exécution dans l’historique.
- Contrôle visuel desktop : KPI à 40 px; tableau d’historique sur huit colonnes sans débordement horizontal (917 px disponibles).
- Aucun `pageerror` Angular n’a été observé. Les requêtes d’inscription initiales `/accounts/me` (403) et `/accounts/me/status` (404) précèdent l’inscription réussie du compte QA temporaire. Le test a aussi observé des HTTP 502 répétés sur `/api/v1/notifications` et `/api/v1/notifications/unread-count` : le service de notifications n’écoute pas sur le port 8086 et ces erreurs restent à résoudre hors du module irrigation. Le HTTP 503 ci-dessus était volontaire; les requêtes annulées lors des changements de page ne sont pas des erreurs applicatives. Les erreurs backend sont évaluées à partir des réponses HTTP observées; les journaux backend n’ont pas été collectés.
- Le compte QA temporaire et sa ligne d’accès ont été supprimés après le test. Le script Playwright temporaire a été supprimé.
