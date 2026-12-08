package ma.ardalkhair.parcel;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ParcelApiIT {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17.12");

    @Autowired MockMvc mvc;

    @Test
    void protegeLeCrudParProprietaireEtControleLesVersions() throws Exception {
        String body = """
                {"nom":"Oliviers Nord","superficieHectares":2.5,"localisation":"Meknès","latitude":33.89,"longitude":-5.55}
                """;
        String created = mvc.perform(post("/api/v1/parcels").with(jwt().jwt(token -> token.subject("farmer-1")
                        .claim("aud", List.of("ard-parcel-service"))))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(0)).andReturn()
                .getResponse().getContentAsString();
        String id = created.replaceFirst("(?s).*\"id\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        mvc.perform(get("/api/v1/parcels").with(jwt().jwt(token -> token.subject("farmer-1"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].nom").value("Oliviers Nord"));
        mvc.perform(get("/api/v1/parcels/{id}", id).with(jwt().jwt(token -> token.subject("farmer-2"))))
                .andExpect(status().isNotFound());

        String update = """
                {"nom":"Oliviers Sud","superficieHectares":3.0,"localisation":"Fès","latitude":null,"longitude":null,"version":0}
                """;
        mvc.perform(put("/api/v1/parcels/{id}", id).with(jwt().jwt(token -> token.subject("farmer-1")))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.nom").value("Oliviers Sud"));
        mvc.perform(put("/api/v1/parcels/{id}", id).with(jwt().jwt(token -> token.subject("farmer-1")))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/v1/parcels/{id}", id).with(jwt().jwt(token -> token.subject("farmer-2"))))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/parcels/{id}", id).with(jwt().jwt(token -> token.subject("farmer-1"))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/parcels/{id}", id).with(jwt().jwt(token -> token.subject("farmer-1"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejetteUnCoupleDeCoordonneesIncompletEtLesRequetesAnonymes() throws Exception {
        String incomplete = """
                {"nom":"Parcelle","superficieHectares":1,"localisation":"Rabat","latitude":34.0,"longitude":null}
                """;
        mvc.perform(post("/api/v1/parcels").with(jwt().jwt(token -> token.subject("farmer-1")))
                        .contentType(MediaType.APPLICATION_JSON).content(incomplete))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/parcels")).andExpect(status().isUnauthorized());
    }
}
