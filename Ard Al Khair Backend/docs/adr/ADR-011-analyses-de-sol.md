# ADR 011 — Analyses de sol par parcelle

Le module parcel-service porte les règles du sol et sa migration PostgreSQL. Une analyse est une révision rattachée à une parcelle. Sa date de mesure, sa provenance et son enregistrement sont distincts. L’humidité observée reste une série temporelle du domaine des capteurs.

Le couple parcelle/révision est unique. Les codes de parcelle sont uniques à l’intérieur de l’exploitation. Une mesure inconnue est représentée par SQL NULL. Les unités et les bornes figurent dans le contrat proposé et dans les tests. Les références aux exploitations restent externes à cette base.

Le domaine et la migration sont implémentés et testés. Le contrat HTTP reste proposé. L’identité de l’exploitation et les permissions d’accès doivent être définies avant son exposition. Le modèle d’irrigation garde ses entrées actuelles.

[Contrat proposé](../../contracts/openapi/parcel-soil-v1.draft.json) · [Validation](../../../docs/fullstack-audit/TEST_REPORT.md)