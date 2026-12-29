package ma.ardalkhair.access.presentation.controller;

import org.junit.jupiter.api.Test;
import ma.ardalkhair.access.restcontrollers.ModificationProfilController;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModificationProfilControllerTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void accepteUnChampPersonnelSansExigerLesAutres() {
        var demande = json.readValue("""
                {"version":1,"nom":"Nom de test"}
                """, ModificationProfilController.Demande.class);
        assertThat(demande.version()).isEqualTo(1L);
        assertThat(demande.nom()).isEqualTo("Nom de test");
        assertThat(demande.prenom()).isNull();
    }

    @Test
    void rejetteUnChampProtegeAuLieuDeLIgnorer() {
        assertThatThrownBy(() -> json.readValue("""
                {"version":1,"nom":"Nom de test","role":"ADMINISTRATEUR"}
                """, ModificationProfilController.Demande.class))
                .hasStackTraceContaining("Champ non autorisé");
    }
}
