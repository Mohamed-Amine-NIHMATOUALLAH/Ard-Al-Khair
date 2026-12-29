package ma.ardalkhair.irrigation.services;

import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service de calcul d'estimation FAO (Penman-Monteith) pour l'irrigation
 * Utilisé lorsque les données SMAP ne sont pas suffisantes (< 512 jours)
 * Mode ESTIMATIF - Confiance MOYENNE
 */
@Service
public class IrrigationEstimationService {
    private final ObjectMapper mapper;

    public IrrigationEstimationService(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * Vérifie si les conditions nécessaires pour le mode ESTIMATIF sont remplies
     */
    public boolean canEstimate(Map<String, Object> agronomy, List<Map<String, Object>> weather) {
        // Données agronomiques minimales requises
        boolean hasAgronomy = agronomy.get("crop_type") != null
                && agronomy.get("growth_stage") != null
                && agronomy.get("area_ha") != null
                && agronomy.get("irrigation_efficiency") != null;

        // Données météo minimales requises (température au minimum)
        boolean hasWeather = weather != null && !weather.isEmpty()
                && weather.stream().anyMatch(w -> w.get("temperature_c") != null);

        return hasAgronomy && hasWeather;
    }

    /**
     * Calcule une estimation basée sur FAO Penman-Monteith simplifié
     */
    public Map<String, Object> calculateFaoEstimation(
            Map<String, Object> context,
            Map<String, Object> agronomy,
            List<Map<String, Object>> weather,
            Map<String, Object> localMeasurement) {

        Instant calculationAt = Instant.parse((String) context.get("calculation_at"));
        LocalDate today = calculationAt.atZone(ZoneOffset.UTC).toLocalDate();

        // Extraire les paramètres agronomiques
        String cropType = (String) agronomy.get("crop_type");
        String growthStage = (String) agronomy.get("growth_stage");
        Double areaHa = getDouble(agronomy, "area_ha");
        Double cropCoefficient = getDouble(agronomy, "crop_coefficient");
        Double irrigationEfficiency = getDouble(agronomy, "irrigation_efficiency");
        Double fieldCapacity = getDouble(agronomy, "field_capacity_m3_m3");
        Double wiltingPoint = getDouble(agronomy, "permanent_wilting_point_m3_m3");

        // Coefficient Kc par défaut si non fourni
        if (cropCoefficient == null) {
            cropCoefficient = getDefaultKc(cropType, growthStage);
        }

        // Efficience par défaut si non fournie
        if (irrigationEfficiency == null || irrigationEfficiency <= 0) {
            irrigationEfficiency = 0.75; // 75% par défaut
        }

        // Calculer les prévisions journalières sur 7 jours
        ArrayNode forecast7d = mapper.createArrayNode();
        List<String> assumptions = new java.util.ArrayList<>();
        double totalWaterNeedMm = 0.0;

        for (int day = 0; day < 7; day++) {
            LocalDate forecastDate = today.plusDays(day);
            Map<String, Object> dailyForecast = calculateDailyForecast(
                    forecastDate, weather, cropCoefficient, calculationAt);

            ObjectNode dayNode = mapper.createObjectNode();
            dayNode.put("date", forecastDate.toString());
            dayNode.put("etc_mm", (Double) dailyForecast.get("etc_mm"));
            dayNode.put("precipitation_mm", (Double) dailyForecast.get("precipitation_mm"));
            dayNode.put("water_need_mm", (Double) dailyForecast.get("water_need_mm"));
            dayNode.put("confidence", "MEDIUM");

            forecast7d.add(dayNode);
            totalWaterNeedMm += (Double) dailyForecast.get("water_need_mm");
        }

        // Calcul du volume total nécessaire
        double volumeM3 = 0.0;
        if (areaHa != null && areaHa > 0) {
            volumeM3 = (totalWaterNeedMm / 1000.0) * (areaHa * 10000.0) / irrigationEfficiency;
        }

        // Construction des hypothèses
        if (cropCoefficient != null) {
            assumptions.add("Kc = " + String.format("%.2f", cropCoefficient) + " basé sur " + 
                          (agronomy.get("crop_coefficient") != null ? "données parcelle" : "valeur par défaut " + cropType + " / " + growthStage));
        }
        if (irrigationEfficiency != null) {
            assumptions.add("Efficience irrigation = " + String.format("%.0f", irrigationEfficiency * 100) + "%" +
                          (agronomy.get("irrigation_efficiency") != null ? "" : " (valeur par défaut)"));
        }
        assumptions.add("Pluie efficace estimée à 80%");
        
        if (localMeasurement == null) {
            assumptions.add("Pas de mesure locale d'humidité du sol");
        }
        
        if (fieldCapacity == null || wiltingPoint == null) {
            assumptions.add("Paramètres hydriques du sol non renseignés");
        }

        // Recommandations pour améliorer la précision
        List<String> recommendations = new java.util.ArrayList<>();
        if (localMeasurement == null) {
            recommendations.add("Installer un capteur d'humidité du sol pour passer en mode RÉEL");
        }
        recommendations.add("Compléter l'historique SMAP régional (512 jours requis) pour TimesFM");
        if (fieldCapacity == null || wiltingPoint == null) {
            recommendations.add("Renseigner la capacité au champ et le point de flétrissement du sol");
        }

        // Construction de la réponse
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", "ESTIMATIVE");
        result.put("confidence", "MEDIUM");
        result.put("methodology", "FAO Penman-Monteith simplified");
        
        // Construction de la recommandation
        Map<String, Object> recommendation = new LinkedHashMap<>();
        recommendation.put("decision", totalWaterNeedMm > 5.0 ? "IRRIGATE_NOW" : "NO_IRRIGATION");
        recommendation.put("irrigation_recommended", totalWaterNeedMm > 5.0);
        recommendation.put("net_dose_mm", Math.round(totalWaterNeedMm * 100.0) / 100.0);
        recommendation.put("water_volume_m3", Math.round(volumeM3 * 10.0) / 10.0);
        recommendation.put("human_confirmation_required", true);
        recommendation.put("explanation_fr", assumptions);
        
        result.put("recommendation", recommendation);
        result.put("forecast_7d", forecast7d);
        result.put("assumptions", assumptions);
        result.put("recommendations", recommendations);
        result.put("calculated_at", calculationAt.toString());

        return result;
    }

    /**
     * Calcul journalier de l'ETc et du besoin hydrique
     */
    private Map<String, Object> calculateDailyForecast(
            LocalDate date, 
            List<Map<String, Object>> weather,
            Double kc,
            Instant calculationAt) {

        // Filtrer les données météo pour ce jour
        List<Map<String, Object>> dayWeather = weather.stream()
                .filter(w -> {
                    String validAt = (String) w.get("valid_at");
                    if (validAt == null) return false;
                    LocalDate weatherDate = Instant.parse(validAt).atZone(ZoneOffset.UTC).toLocalDate();
                    return weatherDate.equals(date);
                })
                .toList();

        double et0Daily = 0.0;
        double precipitationDaily = 0.0;
        int countEt0 = 0;
        int countPrecip = 0;

        // Agréger les données horaires
        for (Map<String, Object> hourData : dayWeather) {
            Double et0Hour = getDouble(hourData, "reference_evapotranspiration_mm");
            if (et0Hour != null && et0Hour >= 0) {
                et0Daily += et0Hour;
                countEt0++;
            }

            Double precipHour = getDouble(hourData, "precipitation_mm");
            if (precipHour != null && precipHour >= 0) {
                precipitationDaily += precipHour;
                countPrecip++;
            }
        }

        // Si ET0 non disponible, utiliser une estimation basique (Hargreaves simplifiée)
        if (countEt0 == 0 || et0Daily == 0) {
            et0Daily = estimateET0FromTemperature(dayWeather);
        }

        // Calcul ETc = ET0 * Kc
        double etc = et0Daily * (kc != null ? kc : 1.0);

        // Pluie efficace (80% de la précipitation)
        double effectiveRain = precipitationDaily * 0.8;

        // Besoin net en eau
        double waterNeed = Math.max(0, etc - effectiveRain);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("etc_mm", Math.round(etc * 100.0) / 100.0);
        result.put("precipitation_mm", Math.round(precipitationDaily * 100.0) / 100.0);
        result.put("water_need_mm", Math.round(waterNeed * 100.0) / 100.0);

        return result;
    }

    /**
     * Estimation basique de ET0 basée sur la température (méthode Hargreaves simplifiée)
     */
    private double estimateET0FromTemperature(List<Map<String, Object>> dayWeather) {
        if (dayWeather.isEmpty()) return 4.0; // Valeur par défaut raisonnable

        double sumTemp = 0.0;
        int count = 0;

        for (Map<String, Object> hourData : dayWeather) {
            Double temp = getDouble(hourData, "temperature_c");
            if (temp != null) {
                sumTemp += temp;
                count++;
            }
        }

        if (count == 0) return 4.0;

        double avgTemp = sumTemp / count;
        // Formule simplifiée : ET0 ≈ 0.0023 * Ra * (Tavg + 17.8)
        // Pour une estimation rapide sans Ra: ET0 ≈ Tavg * 0.17 (très simplifié)
        return Math.max(1.0, avgTemp * 0.17);
    }

    /**
     * Obtient un coefficient Kc par défaut selon le type de culture et le stade
     */
    private Double getDefaultKc(String cropType, String growthStage) {
        if (cropType == null) return 1.0;

        // Valeurs typiques FAO-56
        return switch (cropType.toLowerCase()) {
            case "tomate", "tomato" -> switch (growthStage != null ? growthStage.toLowerCase() : "") {
                case "initial" -> 0.6;
                case "developpement", "development" -> 0.9;
                case "mi_saison", "mid_season" -> 1.15;
                case "fin_saison", "late_season" -> 0.8;
                default -> 0.9; // Moyenne
            };
            case "mais", "corn", "maize" -> switch (growthStage != null ? growthStage.toLowerCase() : "") {
                case "initial" -> 0.3;
                case "developpement", "development" -> 0.8;
                case "mi_saison", "mid_season" -> 1.2;
                case "fin_saison", "late_season" -> 0.6;
                default -> 0.8;
            };
            case "ble", "wheat" -> switch (growthStage != null ? growthStage.toLowerCase() : "") {
                case "initial" -> 0.3;
                case "developpement", "development" -> 0.7;
                case "mi_saison", "mid_season" -> 1.15;
                case "fin_saison", "late_season" -> 0.4;
                default -> 0.75;
            };
            case "olivier", "olive" -> 0.65; // Pérenne
            case "agrumes", "citrus" -> 0.70; // Pérenne
            default -> 1.0; // Valeur neutre par défaut
        };
    }

    /**
     * Extrait un double depuis une Map, retourne null si non disponible
     */
    private Double getDouble(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return null;
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return null;
    }
}
