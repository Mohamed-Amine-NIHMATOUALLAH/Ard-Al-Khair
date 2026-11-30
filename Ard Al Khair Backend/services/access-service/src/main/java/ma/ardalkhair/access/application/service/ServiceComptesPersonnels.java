package ma.ardalkhair.access.application.service;

import java.time.Clock;
import java.util.UUID;

import ma.ardalkhair.access.application.port.in.AccesCompteRefuse;
import ma.ardalkhair.access.application.port.in.CompteIntrouvable;
import ma.ardalkhair.access.application.port.in.ComptesPersonnels;
import ma.ardalkhair.access.application.port.out.StockageComptes;
import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public final class ServiceComptesPersonnels implements ComptesPersonnels {
    private final StockageComptes comptes;
    private final Clock horloge;

    public ServiceComptesPersonnels(StockageComptes comptes, Clock horloge) {
        this.comptes = comptes;
        this.horloge = horloge;
    }

    @Override
    public Compte inscrireAgriculteur(IdentiteKeycloak identite) {
        return inscrireAgriculteur(identite, false);
    }

    @Override
    public Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean emailVerifie) {
        var candidat = Compte.inscriptionAgriculteur(UUID.randomUUID(), identite, horloge.instant());
        var compte = comptes.insererSiAbsent(candidat);
        if (emailVerifie && compte.peutEtreActiveApresVerificationEmail()) {
            return comptes.activerAgriculteurEnAttente(identite, horloge.instant(), UUID.randomUUID());
        }
        return compte;
    }

    @Override
    public Compte consulterStatut(IdentiteKeycloak identite) {
        return comptes.rechercher(identite).orElseThrow(CompteIntrouvable::new);
    }

    @Override
    public Compte consulterProfilActif(IdentiteKeycloak identite) {
        var compte = comptes.rechercher(identite).filter(Compte::estActif);
        return compte.orElseThrow(AccesCompteRefuse::new);
    }
}
