package ma.ardalkhair.irrigation.services;

import ma.ardalkhair.irrigation.clients.HttpParcelAuthorizationClient;
import ma.ardalkhair.irrigation.clients.HttpSensorDataClient;
import ma.ardalkhair.irrigation.entities.IrrigationExecution;
import ma.ardalkhair.irrigation.repositories.IrrigationExecutionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.oauth2.jwt.Jwt;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IrrigationAutomaticAssemblyTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void keepsRegionalHistorySeparateFromLocalMeasurementAndCarriesOnlyProvidedContract() throws Exception {
        UUID parcelId = UUID.randomUUID();
        Jwt jwt = mock(Jwt.class);
        when(jwt.getSubject()).thenReturn("farmer");
        HttpParcelAuthorizationClient parcels = mock(HttpParcelAuthorizationClient.class);
        HttpSensorDataClient sensors = mock(HttpSensorDataClient.class);
        IrrigationExecutionRepository executions = mock(IrrigationExecutionRepository.class);
        when(parcels.getOwned(parcelId, jwt)).thenReturn(mapper.readTree("""
                {"latitude":33.5,"longitude":-7.6,"superficieHectares":2.0,"cropType":"wheat"}
                """));
        when(parcels.getRegionalSoilMoisture(eq(parcelId), any(Instant.class), eq(jwt)))
                .thenReturn(mapper.readTree("""
                {"history":[{"observation_date":"2026-12-17T00:00:00Z",
                  "available_at":"2026-12-17T12:00:00Z","soil_moisture_rootzone_m3_m3":0.25,
                  "unit":"m3/m3","source":"SPL4SMGP.008","quality":"qualified"}],
                 "contract":{"compatibility_status":"verified","development_contract_id":"A06"}}
                """));
        when(sensors.getLatestQualifiedMoisture(eq(parcelId), any(Instant.class), eq(jwt)))
                .thenReturn(mapper.readTree("""
                {"mesureeLe":"2026-12-18T00:00:00Z","creeLe":"2026-12-18T00:01:00Z",
                 "valeur":0.22,"capteurId":"sensor-1"}
                """));
        UUID executionId = UUID.randomUUID();
        var execution = new IrrigationExecution(executionId, "farmer", parcelId, null,
                Instant.parse("2026-12-17T10:00:00Z"), BigDecimal.valueOf(6),
                BigDecimal.valueOf(7), BigDecimal.valueOf(14), BigDecimal.valueOf(30),
                "drip", null, Instant.parse("2026-12-17T11:00:00Z"));
        when(executions.findByOwnerSubjectAndParcelId(eq("farmer"), eq(parcelId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(execution)));

        var result = new IrrigationDataAssemblyService(parcels, sensors, executions, 
                mock(IrrigationEstimationService.class), mapper)
                .assemble(parcelId, jwt, true);

        List<?> regional = (List<?>) result.calculationRequest().get("soil_moisture");
        assertEquals(1, regional.size());
        assertEquals("regional", ((Map<?, ?>) regional.get(0)).get("measurement_scope"));
        assertNotNull(result.fieldRootzoneMeasurement());
        assertEquals("parcel", result.fieldRootzoneMeasurement().get("measurement_scope"));
        assertEquals(parcelId.toString(), result.fieldRootzoneMeasurement().get("parcel_id"));
        assertEquals("A06", result.regionalHistoryContract().get("development_contract_id"));
        var history = (List<?>) result.calculationRequest().get("irrigation_history");
        assertFalse(history.isEmpty());
        var recorded = (Map<?, ?>) history.get(0);
        assertEquals("2026-12-17", recorded.get("date"));
        assertEquals("2026-12-17T11:00:00Z", recorded.get("available_at"));
        assertEquals("COMPLETED", recorded.get("status"));
        assertEquals(executionId.toString(), recorded.get("completion_event"));
        assertEquals(parcelId.toString(), recorded.get("parcel_id"));
        assertEquals(6.0, recorded.get("net_mm"));

        clearInvocations(sensors);
        var forecast = new IrrigationDataAssemblyService(parcels, sensors, executions, 
                mock(IrrigationEstimationService.class), mapper)
                .assemble(parcelId, jwt, false);
        assertNull(forecast.fieldRootzoneMeasurement());
        verifyNoInteractions(sensors);
    }
}
