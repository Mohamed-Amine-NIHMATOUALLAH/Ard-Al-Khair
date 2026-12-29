package ma.ardalkhair.parcel.restcontrollers;

import ma.ardalkhair.parcel.dtos.request.CreateParcelRequest;
import ma.ardalkhair.parcel.dtos.request.UpdateParcelAgronomyRequest;
import ma.ardalkhair.parcel.dtos.response.ParcelResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ParcelAgronomyIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.12");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void devraitMettreAJourCaracteristiquesAgronomiques() throws Exception {
        // Créer parcelle
        var createReq = new CreateParcelRequest("Parcelle Blé", new BigDecimal("3.5"), "Marrakech", 
                new BigDecimal("31.63"), new BigDecimal("-7.98"));
        var createResult = mvc.perform(post("/api/v1/parcels")
            .with(jwt())
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(createReq)))
            .andExpect(status().isCreated())
            .andReturn();
        
        var created = mapper.readValue(createResult.getResponse().getContentAsString(), ParcelResponse.class);
        
        // Mettre à jour agronomie
        var agroReq = new UpdateParcelAgronomyRequest(
            "wheat", "mid", "clay_loam",
            new BigDecimal("0.35"), new BigDecimal("0.18"),
            new BigDecimal("1.2"), new BigDecimal("0.55"), new BigDecimal("1.15"),
            "drip", new BigDecimal("0.90"), new BigDecimal("25.5"),
            "{\"allowedHours\": [6,7,8,18,19,20]}"
        );
        
        mvc.perform(patch("/api/v1/parcels/" + created.id() + "/agronomy")
            .with(jwt())
            .contentType(MediaType.APPLICATION_JSON)
            .content(mapper.writeValueAsString(agroReq)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cropType").value("wheat"))
            .andExpect(jsonPath("$.soilType").value("clay_loam"))
            .andExpect(jsonPath("$.irrigationMethod").value("drip"))
            .andExpect(jsonPath("$.agronomicDataComplete").value(true));
        
        // Vérifier GET
        mvc.perform(get("/api/v1/parcels/" + created.id()).with(jwt()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cropType").value("wheat"))
            .andExpect(jsonPath("$.agronomicDataComplete").value(true));
    }

    @Test
    void peutEnregistrerUneCultureAvantDeCompleterLesMesures() throws Exception {
        var created = mvc.perform(post("/api/v1/parcels")
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new CreateParcelRequest(
                        "Parcelle progressive", new BigDecimal("1.5"), "Meknes", null, null))))
                .andExpect(status().isCreated())
                .andReturn();
        var parcel = mapper.readValue(created.getResponse().getContentAsString(), ParcelResponse.class);
        var partial = new UpdateParcelAgronomyRequest(
                "olivier", null, "limon", null, null, null, null, null, null, null, null, null);

        mvc.perform(patch("/api/v1/parcels/" + parcel.id() + "/agronomy")
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(partial)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cropType").value("olivier"))
                .andExpect(jsonPath("$.soilType").value("limon"))
                .andExpect(jsonPath("$.agronomicDataComplete").value(false));
    }

    @Test
    void devraitRefuserUnPointDeFletrissementSuperieurALaCapaciteAuChamp() throws Exception {
        var created = mvc.perform(post("/api/v1/parcels")
                .with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(new CreateParcelRequest(
                        "Parcelle invalide", new BigDecimal("1.0"), "Marrakech",
                        new BigDecimal("31.63"), new BigDecimal("-7.98")))))
                .andExpect(status().isCreated())
                .andReturn();
        var parcel = mapper.readValue(created.getResponse().getContentAsString(), ParcelResponse.class);
        var invalid = new UpdateParcelAgronomyRequest(
                "wheat", "mid", "clay_loam", new BigDecimal("0.18"), new BigDecimal("0.35"),
                new BigDecimal("1.2"), new BigDecimal("0.55"), new BigDecimal("1.15"),
                "drip", new BigDecimal("0.90"), new BigDecimal("25.5"), null);

        mvc.perform(patch("/api/v1/parcels/" + parcel.id() + "/agronomy")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest());
    }
}
