package ma.ardalkhair.irrigation.services;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IrrigationWeatherAssemblyTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void mapsHourlyUtcForecastWithExplicitRunAndCanonicalUnits() throws Exception {
        var response = mapper.readTree("""
                {
                  "source":"Open-Meteo Single Runs / ECMWF IFS",
                  "model":"ecmwf_ifs",
                  "issueAt":"2026-12-18T18:00:00Z",
                  "retrievedAt":"2026-12-18T18:04:00Z",
                  "data":{"hourly":{
                    "time":["2026-12-18T18:00","2026-12-18T19:00","2026-12-21T18:00","2026-12-21T19:00"],
                    "temperature_2m":[20,21,22,23],
                    "relative_humidity_2m":[50,51,52,53],
                    "wind_speed_10m":[2,3,4,5],
                    "shortwave_radiation":[100,200,300,400],
                    "precipitation":[0,1,2,3],
                    "et0_fao_evapotranspiration":[0.1,0.2,0.3,0.4]
                  }}
                }
                """);

        List<Map<String, Object>> rows = IrrigationDataAssemblyService.assembleWeather(
                response, Instant.parse("2026-12-18T18:05:00Z"));

        assertEquals(2, rows.size());
        assertEquals("2026-12-18T18:00:00Z", rows.get(0).get("issue_at"));
        assertEquals("2026-12-18T19:00:00Z", rows.get(0).get("valid_at"));
        assertEquals("fresh", rows.get(0).get("quality"));
        assertEquals(21.0, rows.get(0).get("temperature_c"));
        assertEquals(51.0, rows.get(0).get("relative_humidity_pct"));
        assertEquals(3.0, rows.get(0).get("wind_speed_m_s"));
        assertEquals(0.72, (Double) rows.get(0).get("solar_radiation_mj_m2"), 1e-9);
        assertEquals(1.0, rows.get(0).get("precipitation_mm"));
        assertEquals(0.2, rows.get(0).get("reference_evapotranspiration_mm"));
    }

    @Test
    void rejectsWeatherResponseWithoutExplicitIssueAndReceiptTimes() throws Exception {
        var response = mapper.readTree("""
                {"data":{"hourly":{"time":["2026-12-18T19:00"]}}}
                """);

        assertThrows(IllegalArgumentException.class, () ->
                IrrigationDataAssemblyService.assembleWeather(
                        response, Instant.parse("2026-12-18T18:05:00Z")));
    }

    @Test
    void marksWeatherReceivedAfterCalculationAsStale() throws Exception {
        var response = mapper.readTree("""
                {
                  "issueAt":"2026-12-18T18:00:00Z",
                  "retrievedAt":"2026-12-18T18:06:00Z",
                  "data":{"hourly":{"time":["2026-12-18T19:00"]}}
                }
                """);

        List<Map<String, Object>> rows = IrrigationDataAssemblyService.assembleWeather(
                response, Instant.parse("2026-12-18T18:05:00Z"));

        assertEquals(1, rows.size());
        assertEquals("stale", rows.get(0).get("quality"));
        assertEquals("2026-12-18T18:06:00Z", rows.get(0).get("received_at"));
    }
}
