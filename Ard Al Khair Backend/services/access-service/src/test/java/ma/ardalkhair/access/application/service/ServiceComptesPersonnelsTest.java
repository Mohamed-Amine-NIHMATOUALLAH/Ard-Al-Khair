package ma.ardalkhair.access.application.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.exceptions.CompteIntrouvable;
import ma.ardalkhair.access.repositories.StockageComptes;
import ma.ardalkhair.access.services.impl.ServiceComptesPersonnels;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.ProfilPersonnel;
import ma.ardalkhair.access.entities.StatutCompte;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceComptesPersonnelsTest {
    private final Instant maintenant = Instant.parse("2026-11-29T10:00:00Z");
    private final IdentiteKeycloak identite = new IdentiteKeycloak("https://identity.example.test", "subject");
    private final Map<IdentiteKeycloak, Compte> comptes = new HashMap<>();
    private final ServiceComptesPersonnels service = new ServiceComptesPersonnels(new StockageComptes() {
        @Override
        public Optional<Compte> rechercher(IdentiteKeycloak sujet) {
            return Optional.ofNullable(comptes.get(sujet));
        }

        @Override
        public Compte insererSiAbsent(Compte compte) {
            return comptes.computeIfAbsent(compte.identite(), key -> compte);
        }

        @Override
        public Compte activerAgriculteurEnAttente(IdentiteKeycloak sujet, Instant date, java.util.UUID correlationId) {
            return comptes.computeIfPresent(sujet, (key, compte) -> compte.peutEtreActiveApresVerificationEmail()
                    ? compte.changerStatut(StatutCompte.ACTIF, date) : compte);
        }
    }, Clock.fixed(maintenant, ZoneOffset.UTC));

    @Test
    void inscriptionRepeteeConserveLeCompteEtSonEtat() {
        var initial = service.inscrireAgriculteur(identite);
        var actif = initial.changerStatut(StatutCompte.ACTIF, maintenant);
        comptes.put(identite, actif);
        assertThat(service.inscrireAgriculteur(identite)).isEqualTo(actif);
        assertThat(service.consulterProfilActif(identite)).isEqualTo(actif);
    }

    @Test
    void activationConserveLeProfilSaisiALInscription() {
        var profil = new ProfilPersonnel("El Amrani", "Samira", null);
        service.inscrireAgriculteur(identite, false, profil);
        service.inscrireAgriculteur(identite, true, ProfilPersonnel.VIDE);

        assertThat(service.consulterProfilActif(identite).profil()).isEqualTo(profil);
    }

    @Test
    void seulLeCompteActifPeutLireSonProfil() {
        var attente = service.inscrireAgriculteur(identite);
        assertThat(service.consulterStatut(identite).statut()).isEqualTo(StatutCompte.EN_ATTENTE);
        assertThatThrownBy(() -> service.consulterProfilActif(identite)).isInstanceOf(AccesCompteRefuse.class);
        var actif = attente.changerStatut(StatutCompte.ACTIF, maintenant);
        var bloque = actif.changerStatut(StatutCompte.BLOQUE, maintenant);
        comptes.put(identite, bloque);
        assertThatThrownBy(() -> service.consulterProfilActif(identite)).isInstanceOf(AccesCompteRefuse.class);
        comptes.put(identite, bloque.changerStatut(StatutCompte.DESACTIVE, maintenant));
        assertThatThrownBy(() -> service.consulterProfilActif(identite)).isInstanceOf(AccesCompteRefuse.class);
    }

    @Test
    void verificationEmailActiveSansReactivation() {
        assertThat(service.inscrireAgriculteur(identite, false).statut()).isEqualTo(StatutCompte.EN_ATTENTE);
        var actif = service.inscrireAgriculteur(identite, true);
        assertThat(actif.statut()).isEqualTo(StatutCompte.ACTIF);
        assertThat(service.inscrireAgriculteur(identite, true)).isEqualTo(actif);
        var bloque = actif.changerStatut(StatutCompte.BLOQUE, maintenant);
        comptes.put(identite, bloque);
        assertThat(service.inscrireAgriculteur(identite, true)).isEqualTo(bloque);
        var desactive = bloque.changerStatut(StatutCompte.DESACTIVE, maintenant);
        comptes.put(identite, desactive);
        assertThat(service.inscrireAgriculteur(identite, true)).isEqualTo(desactive);
    }

    @Test
    void emetteursDistinctsFormentDesIdentitesDistinctes() {
        service.inscrireAgriculteur(identite);
        var autre = new IdentiteKeycloak("https://other.example.test", identite.subject());
        assertThatThrownBy(() -> service.consulterStatut(autre)).isInstanceOf(CompteIntrouvable.class);
        assertThatThrownBy(() -> service.consulterProfilActif(autre)).isInstanceOf(AccesCompteRefuse.class);
    }
}
