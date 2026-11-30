# Protection du dernier administrateur

## Protection locale livrée

Flyway V5 crée une ligne de garde unique modifiée dans chaque transaction qui change l’ensemble des administrateurs ACTIF. PostgreSQL sérialise les écritures sur cette ligne. Le trigger rejette le retrait du dernier administrateur local par modification de rôle, statut ou suppression, avec SQLSTATE 23514 et le code LAST_ACTIVE_ADMIN_PROTECTED. Le test LastLocalAdministratorIT démarrera deux transactions concurrentes sur deux comptes dans un conteneur isolé.

Cette contrainte protège le statut et le rôle en base. La confirmation de l’identité Keycloak utilisable, les mutations administratives et la réponse HTTP 409 de ce parcours restent à implémenter. Une intervention externe dans Keycloak ou une opération SQL d’administration contournant la table peut invalider l’état opérationnel. Prévoir une vérification distante et une réconciliation. Une transaction PostgreSQL ne verrouille pas le fournisseur d’identité.

## Périmètre restant

**NON EXECUTE.** L’invariant V1 approuvé repose sur un administrateur actif, doté des droits indispensables et d’une identité Keycloak utilisable. Un verrou transactionnel pris avant chaque changement qui affecte cet ensemble doit sérialiser le contrôle et la mutation. Pour les opérations distribuées, réserver la mutation tant que l’état Keycloak pertinent est inconnu et réconcilier les résultats ambigus. Les mutations sensibles d’un administrateur sur lui-même restent exclues des API ordinaires selon la proposition.

Scénarios requis après approbation. Protection quand une seule identité opérationnelle subsiste, deux mutations simultanées, perte de droits, perte d’identité et défaillance entre SQL et Keycloak. Le code de conflit proposé est `LAST_ACTIVE_ADMIN_PROTECTED` avec HTTP 409. La procédure de récupération devra vérifier l’identité ciblée hors bande et être auditée.
