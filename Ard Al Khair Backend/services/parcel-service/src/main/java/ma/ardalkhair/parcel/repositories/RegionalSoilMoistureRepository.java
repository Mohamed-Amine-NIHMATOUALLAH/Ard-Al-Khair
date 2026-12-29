package ma.ardalkhair.parcel.repositories;

import ma.ardalkhair.parcel.entities.RegionalSoilMoistureEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RegionalSoilMoistureRepository extends JpaRepository<RegionalSoilMoistureEntity, UUID> {
    @Query(value = """
            SELECT selected.* FROM (
                SELECT r.* FROM regional_soil_moisture_history r
                JOIN (
                SELECT r2.cell_id
                FROM regional_soil_moisture_history r2
                WHERE r2.quality = 'qualified' AND r2.measurement_scope = 'regional'
                  AND r2.synthetic = false
                GROUP BY r2.cell_id
                ORDER BY AVG((r2.latitude - :latitude) * (r2.latitude - :latitude)
                           + (r2.longitude - :longitude) * (r2.longitude - :longitude))
                LIMIT 1
                ) nearest ON nearest.cell_id = r.cell_id
                WHERE r.quality = 'qualified' AND r.measurement_scope = 'regional'
                  AND r.synthetic = false AND r.available_at <= :calculationAt
                ORDER BY r.observation_date DESC
                LIMIT 512
            ) selected
            ORDER BY selected.observation_date ASC
            """, nativeQuery = true)
    List<RegionalSoilMoistureEntity> findQualifiedOperationalHistory(
            @Param("latitude") double latitude,
            @Param("longitude") double longitude,
            @Param("calculationAt") java.time.Instant calculationAt);

    @Query(value = """
            SELECT COUNT(*) FROM regional_soil_moisture_history r
            WHERE r.quality = 'qualified' AND r.synthetic = false
            """, nativeQuery = true)
    long countQualifiedOperationalRows();
}
