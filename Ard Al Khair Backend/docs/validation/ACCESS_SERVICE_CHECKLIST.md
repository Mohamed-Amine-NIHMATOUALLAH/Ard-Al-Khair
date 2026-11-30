# Checklist Access Service V1

| Contrôle | Statut |
|---|---|
| Correction du lanceur natif et tests stdout, stderr, exit code, arguments et secrets en PowerShell 7 | PASS |
| Analyse syntaxique des scripts PowerShell 5.1 | PASS |
| Exécution des scripts en PowerShell 5.1 depuis Codex | BLOQUE |
| Reprise réelle du téléchargement Mailpit et de la validation Windows | NON EXECUTE |
| Source email attestée, ancien JWT refusé et authentification récente hors Docker | PASS |
| SQL V7, unicité, rejeu et audit sur moteur embarqué | PASS |
| Confirmation concurrente sur PostgreSQL 17 et Keycloak | BLOQUE |
| Réconciliation automatique hors parcours et callback Angular | NON EXECUTE |
| Consultations administratives et catalogue de droits | PASS |
| Mutations, invitations, rôles modifiables et sessions | NON EXECUTE |
| Garde locale et bootstrap V1 à V6 validés précédemment sur moteur embarqué | PASS |
| Disponibilité réelle du dernier administrateur, JWT MFA réels et permissions du compte de service | BLOQUE |
| Surefire et JAR hors Docker | PASS |
| Maven clean verify complet sous Windows | NON EXECUTE |
| Fusion Surefire et Failsafe sur la pile réelle | NON EXECUTE |
| Seuil global JaCoCo 80 % | FAIL |
| Intégration Angular | NON EXECUTE |

Voir le [rapport de validation](ACCESS_SERVICE_FINAL_VALIDATION.md).
