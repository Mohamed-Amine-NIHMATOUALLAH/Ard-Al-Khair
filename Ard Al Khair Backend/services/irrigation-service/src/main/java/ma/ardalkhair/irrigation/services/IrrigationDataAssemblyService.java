package ma.ardalkhair.irrigation.services;

import ma.ardalkhair.irrigation.clients.HttpParcelAuthorizationClient;
import ma.ardalkhair.irrigation.clients.HttpSensorDataClient;
import ma.ardalkhair.irrigation.entities.IrrigationExecution;
import ma.ardalkhair.irrigation.repositories.IrrigationExecutionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.core.type.TypeReference;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class IrrigationDataAssemblyService {
    private final HttpParcelAuthorizationClient parcels;
    private final HttpSensorDataClient sensors;
    private final IrrigationExecutionRepository executions;
    private final IrrigationEstimationService estimationService;
    private final ObjectMapper mapper;

    public IrrigationDataAssemblyService(HttpParcelAuthorizationClient parcels,
                                         HttpSensorDataClient sensors,
                                         IrrigationExecutionRepository executions,
                                         IrrigationEstimationService estimationService,
                                         ObjectMapper mapper) {
        this.parcels = parcels;
        this.sensors = sensors;
        this.executions = executions;
        this.estimationService = estimationService;
        this.mapper = mapper;
    }

    public record AssembledInput(Map<String, Object> calculationRequest,
                                 Map<String, Object> regionalHistoryContract,
                                 Map<String, Object> fieldRootzoneMeasurement) { }

    /**
     * Vérifie si les données SMAP sont suffisantes pour TimesFM (512 jours requis)
     */
    public boolean hasSufficientSmapData(Map<String, Object> calculationRequest) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> soilMoisture = 
            (List<Map<String, Object>>) calculationRequest.get("soil_moisture");
        return soilMoisture != null && soilMoisture.size() == 512;
    }

    /**
     * Génère une estimation FAO si les données SMAP sont insuffisantes
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> generateFaoEstimation(Map<String, Object> calculationRequest, 
                                                      Map<String, Object> localMeasurement) {
        Map<String, Object> context = (Map<String, Object>) calculationRequest.get("context");
        Map<String, Object> agronomy = (Map<String, Object>) calculationRequest.get("agronomy");
        List<Map<String, Object>> weather = (List<Map<String, Object>>) calculationRequest.get("weather");

        // Vérifier si on peut générer une estimation
        if (!estimationService.canEstimate(agronomy, weather)) {
            return null; // Impossible d'estimer, retourner null
        }

        // Générer l'estimation FAO
        return estimationService.calculateFaoEstimation(context, agronomy, weather, localMeasurement);
    }

    public AssembledInput assemble(UUID parcelId, Jwt jwt, boolean includeRecommendationInputs) {
        Instant sourceCutoffAt = Instant.now();
        JsonNode parcel = parcels.getOwned(parcelId, jwt);
        double latitude = parcel.path("latitude").asDouble(Double.NaN);
        double longitude = parcel.path("longitude").asDouble(Double.NaN);

        Map<String, Object> agronomy = new LinkedHashMap<>();
        agronomy.put("area_ha", parcel.path("superficieHectares").isNumber()
                ? parcel.path("superficieHectares").decimalValue().doubleValue() : null);
        agronomy.put("crop_type", parcel.path("cropType").isTextual() ? parcel.path("cropType").textValue() : null);
        agronomy.put("growth_stage", parcel.path("growthStage").isTextual() ? parcel.path("growthStage").textValue() : null);
        agronomy.put("soil_type", parcel.path("soilType").isTextual() ? parcel.path("soilType").textValue() : null);
        putNumber(agronomy, "field_capacity_m3_m3", parcel, "fieldCapacityM3M3");
        putNumber(agronomy, "permanent_wilting_point_m3_m3", parcel, "permanentWiltingPointM3M3");
        putNumber(agronomy, "root_depth_m", parcel, "rootDepthM");
        putNumber(agronomy, "depletion_fraction", parcel, "depletionFraction");
        putNumber(agronomy, "crop_coefficient", parcel, "cropCoefficient");
        agronomy.put("irrigation_method", parcel.path("irrigationMethod").isTextual()
                ? parcel.path("irrigationMethod").textValue() : null);
        putNumber(agronomy, "irrigation_efficiency", parcel, "irrigationEfficiency");
        putNumber(agronomy, "flow_rate_m3_h", parcel, "flowRateM3H");
        String constraints = parcel.path("irrigationConstraintsJson").isTextual()
                ? parcel.path("irrigationConstraintsJson").textValue() : null;
        if (constraints != null && !constraints.isBlank()) {
            try {
                agronomy.put("irrigation_constraints", mapper.readTree(constraints));
            } catch (RuntimeException ignored) {
                agronomy.put("irrigation_constraints", Map.of());
            }
        } else {
            agronomy.put("irrigation_constraints", Map.of());
        }

        JsonNode regional = parcels.getRegionalSoilMoisture(parcelId, sourceCutoffAt, jwt);
        List<Map<String, Object>> soil = new ArrayList<>();
        if (regional != null && regional.path("history").isArray()) {
            for (JsonNode row : regional.path("history")) {
                Map<String, Object> observation = new LinkedHashMap<>();
                observation.put("observation_date", row.path("observation_date").asText());
                observation.put("available_at", row.path("available_at").asText());
                observation.put("soil_moisture_rootzone_m3_m3",
                        row.path("soil_moisture_rootzone_m3_m3").isNumber()
                                ? row.path("soil_moisture_rootzone_m3_m3").decimalValue().doubleValue() : null);
                observation.put("unit", row.path("unit").asText());
                observation.put("source", row.path("source").asText());
                observation.put("measurement_scope", "regional");
                observation.put("quality", row.path("quality").asText());
                observation.put("provenance", row.path("provenance").asText());
                observation.put("cell_id", row.path("cell_id").asText());
                observation.put("granule_id", row.path("granule_id").isTextual()
                        ? row.path("granule_id").textValue() : null);
                observation.put("spatial_resolution_m", row.path("spatial_resolution_m").isNumber()
                        ? row.path("spatial_resolution_m").decimalValue().doubleValue() : null);
                observation.put("latitude", row.path("latitude").isNumber()
                        ? row.path("latitude").decimalValue().doubleValue() : null);
                observation.put("longitude", row.path("longitude").isNumber()
                        ? row.path("longitude").decimalValue().doubleValue() : null);
                soil.add(observation);
            }
        }
        JsonNode local = includeRecommendationInputs
                ? sensors.getLatestQualifiedMoisture(parcelId, sourceCutoffAt, jwt) : null;
        Map<String, Object> localObservation = null;
        if (local != null) {
            Map<String, Object> observation = new LinkedHashMap<>();
            observation.put("observation_date", local.path("mesureeLe").asText());
            observation.put("available_at", local.path("creeLe").isTextual()
                    ? local.path("creeLe").textValue() : local.path("mesureeLe").asText());
            observation.put("soil_moisture_rootzone_m3_m3", local.path("valeur").decimalValue().doubleValue());
            observation.put("unit", "m3/m3");
            observation.put("source", "sensor:" + local.path("capteurId").asText());
            observation.put("measurement_scope", "parcel");
            observation.put("parcel_id", parcelId.toString());
            observation.put("quality", "qualified");
            observation.put("provenance", "Sensor service measurement");
            localObservation = observation;
        }

        List<Map<String, Object>> irrigationHistory = executions
                .findByOwnerSubjectAndParcelId(jwt.getSubject(), parcelId, PageRequest.of(0, 100))
                .stream()
                .map(IrrigationDataAssemblyService::executionRecord)
                .toList();
        JsonNode weatherResponse = includeRecommendationInputs ? parcels.getWeather(parcelId, jwt) : null;
        Instant calculationAt = Instant.now();
        List<Map<String, Object>> weather = includeRecommendationInputs
                ? assembleWeather(weatherResponse, calculationAt) : List.of();

        LocalDate today = calculationAt.atZone(ZoneOffset.UTC).toLocalDate();
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("request_id", UUID.randomUUID().toString());
        context.put("parcel_id", parcelId.toString());
        context.put("farm_id", "unassigned");
        context.put("crop_id", parcel.path("cropType").isTextual()
                ? parcel.path("cropType").textValue() : "unassigned");
        context.put("latitude", latitude);
        context.put("longitude", longitude);
        context.put("timezone", "Africa/Casablanca");
        context.put("calculation_at", calculationAt.toString());
        context.put("analysis_period_start", today.toString());
        context.put("analysis_period_end", today.plusDays(3).toString());
        context.put("mode", "operational");

        Map<String, Object> calculation = new LinkedHashMap<>();
        calculation.put("schema_version", "a07.v1");
        calculation.put("context", context);
        calculation.put("agronomy", agronomy);
        calculation.put("soil_moisture", soil);
        calculation.put("weather", weather);
        calculation.put("irrigation_history", irrigationHistory);
        Map<String, Object> contract = null;
        if (regional != null && regional.path("contract").isObject()) {
            contract = mapper.convertValue(regional.path("contract"), new TypeReference<Map<String, Object>>() {});
        }
        return new AssembledInput(calculation, contract, localObservation);
    }

    private static void putNumber(Map<String, Object> target, String targetField,
                                  JsonNode source, String sourceField) {
        target.put(targetField, source.path(sourceField).isNumber()
                ? source.path(sourceField).decimalValue().doubleValue() : null);
    }

    private static Map<String, Object> executionRecord(IrrigationExecution execution) {
        Map<String, Object> record = new LinkedHashMap<>();
        record.put("date", execution.getExecutedAt().atZone(ZoneOffset.UTC).toLocalDate().toString());
        record.put("available_at", execution.getCreatedAt().toString());
        record.put("status", "COMPLETED");
        record.put("completion_event", execution.getId().toString());
        record.put("parcel_id", execution.getParcelId().toString());
        record.put("net_mm", execution.getNetDoseMm().doubleValue());
        record.put("source", "verified_execution");
        return record;
    }

    static List<Map<String, Object>> assembleWeather(JsonNode response, Instant calculationAt) {
        if (response == null) return List.of();
        JsonNode data = response.path("data");
        JsonNode hourly = data.path("hourly");
        JsonNode times = hourly.path("time");
        if (!times.isArray()) return List.of();
        JsonNode temperatures = hourly.path("temperature_2m");
        JsonNode humidity = hourly.path("relative_humidity_2m");
        JsonNode wind = hourly.path("wind_speed_10m");
        JsonNode radiation = hourly.path("shortwave_radiation");
        JsonNode precipitation = hourly.path("precipitation");
        JsonNode et0 = hourly.path("et0_fao_evapotranspiration");
        Instant issueAt = parseInstant(response.path("issueAt"));
        Instant received = parseInstant(response.path("retrievedAt"));
        if (issueAt == null || received == null) {
            throw new IllegalArgumentException("La météo Open-Meteo doit inclure son cycle et son heure de réception.");
        }
        boolean fresh = issueAt != null && !issueAt.isAfter(received)
                && !received.isAfter(calculationAt)
                && Duration.between(issueAt, calculationAt).compareTo(Duration.ofHours(6)) <= 0;
        String source = response.path("source").asText("Open-Meteo");
        String model = response.path("model").asText("unknown");
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < times.size(); i++) {
            Instant validAt = parseWeatherTime(times.get(i).asText());
            if (validAt == null || validAt.isBefore(calculationAt)
                    || validAt.isAfter(calculationAt.plus(Duration.ofHours(72)))) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("kind", "forecast");
            row.put("issue_at", issueAt == null ? null : issueAt.toString());
            row.put("valid_at", validAt.toString());
            row.put("received_at", received.toString());
            row.put("source", source);
            row.put("temperature_c", numberAt(temperatures, i, 1));
            row.put("relative_humidity_pct", numberAt(humidity, i, 1));
            row.put("wind_speed_m_s", numberAt(wind, i, 1));
            Double radiationWm2 = numberAt(radiation, i, 1);
            row.put("solar_radiation_mj_m2", radiationWm2 == null ? null : radiationWm2 * 0.0036);
            row.put("precipitation_mm", numberAt(precipitation, i, 1));
            row.put("reference_evapotranspiration_mm", numberAt(et0, i, 1));
            row.put("quality", fresh ? "fresh" : "stale");
            row.put("provenance", "Open-Meteo Single Runs; model=" + model
                    + "; run=" + (issueAt == null ? "unknown" : issueAt));
            rows.add(row);
        }
        return rows;
    }

    private static Double numberAt(JsonNode values, int index, double multiplier) {
        return values.isArray() && index < values.size() && values.get(index).isNumber()
                ? values.get(index).decimalValue().doubleValue() * multiplier : null;
    }

    private static Instant parseInstant(JsonNode value) {
        if (value == null || !value.isTextual()) return null;
        try {
            return Instant.parse(value.asText());
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Horodatage météo ISO-8601 invalide.", exception);
        }
    }

    private static Instant parseWeatherTime(String value) {
        try {
            return value.endsWith("Z") || value.matches(".*[+-]\\d{2}:\\d{2}$")
                    ? Instant.parse(value)
                    : LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Heure de validité météo invalide.", exception);
        }
    }
}
