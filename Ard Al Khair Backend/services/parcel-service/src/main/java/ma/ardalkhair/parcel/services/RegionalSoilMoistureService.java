package ma.ardalkhair.parcel.services;

import ma.ardalkhair.parcel.entities.RegionalSoilMoistureEntity;
import ma.ardalkhair.parcel.repositories.RegionalSoilMoistureRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RegionalSoilMoistureService {
    private final RegionalSoilMoistureRepository repository;
    private final ParcelService parcels;

    public RegionalSoilMoistureService(RegionalSoilMoistureRepository repository, ParcelService parcels) {
        this.repository = repository;
        this.parcels = parcels;
    }

    public Map<String, Object> status(String owner, UUID parcelId, Instant calculationAt) {
        var parcel = parcels.consulter(owner, parcelId);
        if (parcel.getLatitude() == null || parcel.getLongitude() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Renseignez les coordonnées de la parcelle.");
        }
        double latitude = parcel.getLatitude().doubleValue();
        double longitude = parcel.getLongitude().doubleValue();
        List<RegionalSoilMoistureEntity> history =
                repository.findQualifiedOperationalHistory(latitude, longitude, calculationAt);
        List<Map<String, Object>> rows = history.stream().map(row -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("observation_date", row.getObservationDate());
            result.put("available_at", row.getAvailableAt());
            result.put("soil_moisture_rootzone_m3_m3", row.getRootzoneMoisture());
            result.put("soil_moisture_surface_m3_m3", row.getSurfaceMoisture());
            result.put("unit", row.getUnit());
            result.put("source", row.getSource());
            result.put("measurement_scope", row.getMeasurementScope());
            result.put("quality", row.getQuality());
            result.put("provenance", row.getProvenance());
            result.put("cell_id", row.getCellId());
            result.put("granule_id", row.getGranuleId());
            result.put("spatial_resolution_m", row.getSpatialResolutionM());
            result.put("latitude", row.getLatitude());
            result.put("longitude", row.getLongitude());
            result.put("synthetic", row.isSynthetic());
            return result;
        }).toList();

        boolean consecutive = true;
        if (rows.size() > 1) {
            for (int i = 1; i < rows.size(); i++) {
                Instant older = (Instant) rows.get(i - 1).get("observation_date");
                Instant newer = (Instant) rows.get(i).get("observation_date");
                if (ChronoUnit.DAYS.between(older, newer) != 1) {
                    consecutive = false;
                    break;
                }
            }
        }
        return Map.of(
                "requiredDays", 512,
                "qualifiedOperationalRows", rows.size(),
                "consecutive", consecutive,
                "ready", rows.size() == 512 && consecutive,
                "history", rows
        );
    }

    public long countQualifiedOperationalRows() {
        return repository.countQualifiedOperationalRows();
    }
}
