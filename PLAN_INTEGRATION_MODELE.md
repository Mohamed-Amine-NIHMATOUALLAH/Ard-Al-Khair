# Plan d'Intégration Autonome du Modèle d'Irrigation TimesFM

## État vérifié le 19 décembre 2026

Le parcours authentifié a créé deux parcelles **techniques de test** et soumis leurs prévisions. La demande de Berkane a traversé RabbitMQ jusqu’au moteur reconstruit et renvoyé une abstention scientifique visible dans Angular, conservée dans l’historique après actualisation. La demande distincte de Meknès est aussi `COMPLETED` avec résultat `ABSTAINED` dans PostgreSQL et visible dans Angular. Un nouveau calcul de Berkane du 19 décembre confirme l’abstention corrigée, limitée aux raisons concernant la prévision et persistante après actualisation. Le build Angular de production, les 10 tests ciblés Irrigation Java et les 14 tests API Python passent.

Le contrat de données est désormais séparé par portée : série SMAP régionale, mesure racinaire locale facultative pour la recommandation, météo, agronomie et irrigations réellement exécutées. `FORECAST` ne requiert que la série régionale qualifiée; son message d’abstention ne doit pas invoquer les champs réservés à la recommandation. Le Gateway a été remis avec l’authentification active et le conteneur moteur pointe vers le service RabbitMQ de Compose.

**Blocage scientifique inchangé :** il n’existe ni série quotidienne SMAP qualifiée de 512 jours pour une parcelle, ni méthode A06 approuvée pour convertir SPL4SMGP.008 3-horaire en jours, ni collecteur V3 présent dans ce dépôt. Les deux parcelles de test ne doivent jamais être présentées comme une inférence réelle. Les exploitations visibles ailleurs dans l’application utilisent encore des données de démonstration et ne sont pas associées par `farm_id` aux parcelles enregistrées.

Le texte daté du 18 décembre ci-dessous reste l’archive des observations antérieures à la remise en route du Gateway et de Keycloak.

## Mise à jour opérationnelle — 18 décembre 2026

Correctifs vérifiés dans cette reprise:

- Le client Open-Meteo utilise l’API Single Runs et épingle ECMWF IFS avec un `run` UTC explicite; les données météo sont horaires et `issueAt`, `retrievedAt` et `valid_at` restent distincts.
- L’assembleur convertit les unités Open-Meteo selon le contrat et ne déclenche pas météo/capteur pour l’opération `FORECAST`, dont l’entrée TimesFM est la série régionale seule.
- La requête SMAP sélectionne les 512 observations les plus récentes puis les ordonne chronologiquement.
- Le moteur peut exécuter TimesFM en mode opérationnel uniquement après qualification A08 de l’historique; sinon il retourne une abstention conforme au schéma.
- L’interface de parcelle signale les champs agronomiques incomplets et coordonnées invalides.
- Vérifications: 38 tests Maven Java 21 réussis sur Parcel/Irrigation avec Testcontainers; 29 tests Python ciblés réussis; build Angular réussi; réponse Single Runs observée en réel. Les détails et limites figurent dans `docs/REPRISE_DEVELOPPEMENT.md`.

**Aucune prédiction réelle n’a été exécutée.** Le rapport local compte zéro série SMAP journalière qualifiée sur 512 et date du 7 décembre. Le produit SPL4SMGP.008 est 3-horaire et le dépôt ne contient pas le pipeline V3 référencé ni de contrat journalier A06 approuvé. Le jeton Earthdata manque. Lors du test réel, le cycle Open-Meteo demandé n’était pas disponible et le cycle précédent dépassait la limite de fraîcheur de six heures. Le conteneur moteur a ses poids vérifiés, mais les services complets n’ont pas pu être reconstruits: la VM Colima ne résout pas `quay.io`/Docker CloudFront. Angular local répond HTTP 200; le service Parcel hôte est `DOWN` et Keycloak/Gateway ne sont pas disponibles. Le realm importé n’a aucun compte de test.

**Prochaine étape non contournable:** fournir le contrat scientifique de conversion journalière A06 et l’accès Earthdata autorisé, puis relancer Compose après correction DNS. Les tests navigateur, les deux parcelles et l’inférence réelle restent bloqués par ces prérequis.

## État réel au 18 décembre 2026

- ✅ Schéma parcelle V6, migration SMAP V7, endpoint PATCH agronomie et formulaire Angular.
- ✅ Validation des coordonnées, autorisation propriétaire et persistance PostgreSQL vérifiées par les tests ciblés.
- ✅ Assemblage A07 automatique ajouté entre Parcel, Sensor, Météo, Exécutions et Irrigation.
- ✅ Aucun import JSON Angular pour lancer le calcul.
- ⚠️ Le moteur reste `operational_inputs_ready=false`: aucune série SMAP opérationnelle de 512 jours qualifiée. Le cycle météo demandé n’était pas disponible et le précédent était périmé; les timestamps sont explicitement propagés.
- ⚠️ Test E2E authentifié non réalisé: Angular est actif, mais Keycloak/Gateway sont indisponibles et aucun utilisateur agriculteur de test n’est configuré.

**Date:** 18 décembre 2026  
**Objectif:** Rendre le modèle TimesFM complètement autonome sans imports manuels de JSON

---

> **Archive — contenu historique ci-dessous.** Le plan initial a été supersédé par l’état opérationnel ci-dessus et `docs/REPRISE_DEVELOPPEMENT.md`. Ne pas exécuter les esquisses d’API, collecteurs ou simulateurs proposées dans cette archive. En particulier, `FORECAST` ne demande que l’historique régional qualifié; météo et mesure locale concernent les opérations de recommandation et ne remplacent jamais SMAP. La fenêtre de 512 jours est le contrat A06 du projet, pas une exigence universelle de TimesFM. Les migrations V6/V7 et le formulaire agronomique sont déjà implémentés; la table V7 n’est cependant pas alimentée par une collecte SMAP validée.

## 🔍 Audit initial (archive — supersédé)

### Données Obligatoires pour TimesFM

Le modèle `timesfm_adapter.py` requiert **strictement** :

1. **512 jours d'observations de moisture du sol** (CONTEXT_DAYS = 512)
   - Format: observations quotidiennes consécutives
   - Unité: m3/m3 (volumétrique)
   - Scope: `regional` (échelle SMAP ~9km)
   - Qualité: `qualified`
   - Source: SMAP L4 ou équivalent
   - Champs obligatoires par observation:
     ```python
     {
       "observation_date": "2026-12-18T00:00:00Z",  # UTC minuit
       "available_at": "2026-12-18T12:00:00Z",
       "soil_moisture_rootzone_m3_m3": 0.25,  # [0, 1]
       "unit": "m3/m3",
       "source": "NASA_SMAP_L4.v7",
       "measurement_scope": "regional",
       "quality": "qualified",
       "provenance": "...",
       "cell_id": "...",
       "granule_id": "...",
       "spatial_resolution_m": 9000.0,
       "latitude": 33.5,
       "longitude": -7.6
     }
     ```

2. **Une mesure locale de moisture du sol** (parcelle)
   - Scope: `parcel`
   - Doit être récente (< 168 heures)
   - Champs obligatoires:
     ```python
     {
       "observation_date": "2026-12-18T10:00:00Z",
       "available_at": "2026-12-18T10:30:00Z",
       "soil_moisture_rootzone_m3_m3": 0.22,
       "unit": "m3/m3",
       "measurement_scope": "parcel",
       "parcel_id": "uuid",
       "quality": "qualified",
       "source": "IoT_Sensor_X",
       "provenance": "..."
     }
     ```

3. **Données météo Open-Meteo**
   - Prévisions ET/precipitation
   - Fraîcheur: < 6 heures

4. **Caractéristiques agronomiques de la parcelle**
   ```python
   {
     "crop_type": "wheat",
     "growth_stage": "flowering",
     "soil_type": "clay_loam",
     "field_capacity_m3_m3": 0.35,
     "permanent_wilting_point_m3_m3": 0.15,
     "root_depth_m": 0.60,
     "depletion_fraction": 0.55,
     "crop_coefficient": 1.15,
     "area_ha": 10.5,
     "irrigation_method": "drip",
     "irrigation_efficiency": 0.90,
     "flow_rate_m3_h": 25.0,
     "irrigation_constraints": {...}
   }
   ```

5. **Historique d'irrigation vérifié**
   - Apports réellement effectués
   - Format: liste des irrigations passées

### État des Entités Backend

#### Table `parcel` (V1 - Actuelle)
```sql
- id, owner_subject, name, area_hectares
- location_name, latitude, longitude
- created_at, updated_at, version
```
**Manque:** type_culture, type_sol, stade_croissance, capacité_champ, point_flétrissement, etc.

#### Table `agricultural_plot` (V2 - Alternative?)
```sql
- id, farm_id, code, hectares
```
**+ soil_analysis (V2):** texture, drainage, pH, composition, etc.

**Problème:** Deux schémas incompatibles coexistent !

#### Services Existants
- **parcel-service:** Gère `ParcelleEntity` (table `parcel`)
- **sensor-service:** Capteurs IoT avec `MesureEntity`
- **irrigation-service:** Orchestration des calculs
- **irrigation-engine (AI):** Moteur Python TimesFM

### Données Manquantes Critiques

1. **❌ 512 jours d'historique SMAP régional**
   - Actuellement: Aucun stockage
   - Solution: Intégrer NASA SMAP L4 API OU simulateur

2. **⚠️ Caractéristiques agronomiques des parcelles**
   - Actuellement: Partiellement dans `soil_analysis` mais pas pour toutes les parcelles
   - Solution: Étendre `parcel` avec colonnes agronomiques

3. **⚠️ Mesure locale récente de moisture**
   - Actuellement: `MesureEntity` dans sensor-service
   - Solution: Vérifier compatibilité format et qualifier

4. **⚠️ Données météo Open-Meteo**
   - Actuellement: Probablement un service existant
   - Solution: Vérifier et qualifier le format

---

## 📐 Plan initial proposé (archive — actions réalisées ou bloquées)

### Étape 1: Harmonisation du Schéma Parcelle

**Objectif:** Une seule source de vérité pour les parcelles avec toutes les caractéristiques nécessaires

**Actions:**
1. Créer migration `V6__parcel_agronomic_fields.sql` ajoutant:
   ```sql
   ALTER TABLE parcel ADD COLUMN crop_type VARCHAR(64);
   ALTER TABLE parcel ADD COLUMN growth_stage VARCHAR(32);
   ALTER TABLE parcel ADD COLUMN soil_type VARCHAR(32);
   ALTER TABLE parcel ADD COLUMN field_capacity_m3_m3 NUMERIC(5,3) CHECK (field_capacity_m3_m3 BETWEEN 0 AND 1);
   ALTER TABLE parcel ADD COLUMN permanent_wilting_point_m3_m3 NUMERIC(5,3) CHECK (permanent_wilting_point_m3_m3 BETWEEN 0 AND 1);
   ALTER TABLE parcel ADD COLUMN root_depth_m NUMERIC(4,2) CHECK (root_depth_m > 0);
   ALTER TABLE parcel ADD COLUMN depletion_fraction NUMERIC(3,2) CHECK (depletion_fraction BETWEEN 0 AND 1);
   ALTER TABLE parcel ADD COLUMN crop_coefficient NUMERIC(3,2) CHECK (crop_coefficient > 0);
   ALTER TABLE parcel ADD COLUMN irrigation_method VARCHAR(32);
   ALTER TABLE parcel ADD COLUMN irrigation_efficiency NUMERIC(3,2) CHECK (irrigation_efficiency BETWEEN 0 AND 1);
   ALTER TABLE parcel ADD COLUMN flow_rate_m3_h NUMERIC(8,2) CHECK (flow_rate_m3_h > 0);
   ```

2. Mettre à jour `ParcelleEntity.java` avec les nouveaux champs

3. Créer DTO `ParcelAgronomicUpdate` pour l'édition

4. Ajouter endpoint PATCH `/api/v1/parcels/{id}/agronomy`

### Étape 2: Stockage Historique SMAP Régional

**Objectif:** Stocker 512+ jours d'observations SMAP par parcelle (ou par cellule régionale)

**Actions:**
1. Créer table `regional_soil_moisture_history`:
   ```sql
   CREATE TABLE regional_soil_moisture_history (
       id UUID PRIMARY KEY,
       cell_id VARCHAR(64) NOT NULL,
       latitude NUMERIC(9,6) NOT NULL,
       longitude NUMERIC(9,6) NOT NULL,
       observation_date TIMESTAMPTZ NOT NULL,
       available_at TIMESTAMPTZ NOT NULL,
       soil_moisture_rootzone_m3_m3 NUMERIC(5,3) NOT NULL CHECK (soil_moisture_rootzone_m3_m3 BETWEEN 0 AND 1),
       soil_moisture_surface_m3_m3 NUMERIC(5,3),
       unit VARCHAR(16) NOT NULL DEFAULT 'm3/m3',
       source VARCHAR(128) NOT NULL,
       measurement_scope VARCHAR(16) NOT NULL DEFAULT 'regional',
       quality VARCHAR(16) NOT NULL,
       provenance TEXT,
       granule_id VARCHAR(128),
       spatial_resolution_m NUMERIC NOT NULL,
       created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
       UNIQUE(cell_id, observation_date)
   );
   CREATE INDEX ON regional_soil_moisture_history(cell_id, observation_date DESC);
   CREATE INDEX ON regional_soil_moisture_history(latitude, longitude, observation_date DESC);
   ```

2. Créer microservice `regional-data-service` OU étendre `sensor-service`

3. Implémenter récupération SMAP:
   - API NASA EarthData: https://n5eil01u.ecs.nsidc.org/SMAP/
   - OU simulateur avec données synthétiques réalistes marquées `synthetic: true`

4. Job planifié quotidien pour mise à jour

### Étape 3: Qualification des Mesures Locales

**Objectif:** Transformer les mesures IoT en format qualifié A08

**Actions:**
1. Créer service `SensorDataQualificationService`:
   ```java
   public QualifiedLocalMeasurement qualify(UUID parcelId, UUID capteurId) {
       // 1. Récupérer dernière mesure < 168h
       // 2. Valider format
       // 3. Marquer quality="qualified" si OK
       // 4. Retourner format A08
   }
   ```

2. Endpoint GET `/api/v1/sensors/{parcelId}/qualified-moisture`

### Étape 4: Service d'Assemblage de Données

**Objectif:** Assembler automatiquement toutes les données pour TimesFM

**Actions:**
1. Créer `IrrigationDataAssemblyService` dans irrigation-service:
   ```java
   public A08CalculationInput assembleForParcel(UUID parcelId, Instant calculationAt) {
       // 1. Récupérer caractéristiques parcelle
       // 2. Récupérer 512 jours SMAP régional (par coordonnées)
       // 3. Récupérer mesure locale qualifiée
       // 4. Récupérer météo Open-Meteo
       // 5. Récupérer historique irrigation
       // 6. Valider complétude
       // 7. Retourner payload complet OU liste des données manquantes
   }
   ```

2. Validation stricte avec messages clairs:
   ```json
   {
     "ready": false,
     "missing_data": [
       {
         "field": "regional_history",
         "reason": "Only 120/512 days available",
         "action_url": "/admin/data-sources/smap"
       },
       {
         "field": "parcel.crop_type",
         "reason": "Crop type not specified",
         "action_url": "/parcels/{id}/edit"
       }
     ]
   }
   ```

### Étape 5: Intégration Frontend

**Objectif:** Interface complète sans import JSON manuel

**Actions:**
1. Composant `ParcelAgronomyFormComponent`:
   - Formulaire complet des caractéristiques
   - Valeurs par défaut selon type de culture
   - Validation côté client

2. Composant `IrrigationDataStatusComponent`:
   - Affiche complétude des données
   - Liens vers formulaires de complétion
   - Indicateurs visuels (checkmarks, warnings)

3. Workflow `IrrigationCalculationWizard`:
   ```
   Step 1: Sélection parcelle
   Step 2: Vérification données (auto)
   Step 3: Complétion manquantes (si nécessaire)
   Step 4: Lancement calcul
   Step 5: Résultats
   ```

4. Suppression de tout import JSON manuel

### Étape 6: Tests et Validation

**Objectif:** Vérifier le workflow complet

**Actions:**
1. Test avec parcelle complète (données simulées)
2. Test avec parcelle incomplète (vérifier messages)
3. Test modification caractéristiques
4. Test deux parcelles différentes
5. Test e2e via navigateur

---

## 🚨 Décisions Critiques à Prendre

### 1. Source des Données SMAP Régionales

**Option A: NASA SMAP L4 Réel (Recommandé pour production)**
- ✅ Données réelles validées
- ✅ Couverture mondiale
- ❌ Complexité API/téléchargement
- ❌ Dépendance externe

**Option B: Simulateur Synthétique (Recommandé pour développement)**
- ✅ Disponibilité immédiate
- ✅ Contrôle total
- ✅ Pas de dépendance externe
- ❌ Données synthétiques (doivent être marquées)
- ❌ Pas utilisable en production

**Proposition:** Implémenter les DEUX avec flag `synthetic: true` pour le simulateur

### 2. Harmonisation des Tables Parcelle

**Option A: Migrer vers `agricultural_plot` + `soil_analysis`**
- ✅ Schéma plus riche
- ❌ Refactoring majeur
- ❌ Casse compatibilité

**Option B: Étendre `parcel` existante (Recommandé)**
- ✅ Compatibilité préservée
- ✅ Migration incrémentale
- ❌ Schéma moins normalisé

**Proposition:** Option B avec migration V6

### 3. Gestion des Données Manquantes

**Approche Stricte (Recommandée):**
- Refuser calcul si données manquantes
- Afficher liste précise avec actions
- Forcer complétion manuelle

**Approche Permissive:**
- Utiliser valeurs par défaut
- Calculer quand même
- Risque: résultats inexacts

**Proposition:** Approche stricte avec exceptions documentées

---

## 📅 Ordre d'Implémentation

1. ✅ **Étape 1** (1h): Migration V6 + Entity + DTO
2. ✅ **Étape 2** (2h): Table SMAP + Service récupération + Simulateur
3. ✅ **Étape 3** (30min): Qualification mesures locales
4. ✅ **Étape 4** (1h30): Service assemblage complet
5. ✅ **Étape 5** (2h): Frontend (formulaires + wizard)
6. ✅ **Étape 6** (1h): Tests complets

**Total estimé:** 8 heures de développement pur

---

## 🎯 Critères de Succès

- [ ] Une parcelle peut être créée avec toutes ses caractéristiques agronomiques
- [ ] Le système indique précisément les données manquantes
- [ ] Le calcul d'irrigation récupère automatiquement:
  - [ ] 512 jours SMAP régional
  - [ ] Mesure locale qualifiée
  - [ ] Caractéristiques agronomiques
  - [ ] Données météo
  - [ ] Historique irrigation
- [ ] Plus aucun import manuel de JSON
- [ ] Deux parcelles avec caractéristiques différentes donnent des résultats différents
- [ ] Le workflow complet fonctionne depuis le navigateur
- [ ] Les données synthétiques sont clairement identifiées
