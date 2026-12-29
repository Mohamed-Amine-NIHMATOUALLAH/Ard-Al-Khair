package ma.ardalkhair.access.services.impl;

import java.time.Clock;
import java.util.UUID;

import ma.ardalkhair.access.exceptions.AccesCompteRefuse;
import ma.ardalkhair.access.exceptions.CompteIntrouvable;
import ma.ardalkhair.access.services.ComptesPersonnels;
import ma.ardalkhair.access.repositories.StockageComptes;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.ProfilPersonnel;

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
    public Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean activationAutorisee) {
        return inscrireAgriculteur(identite, activationAutorisee, ProfilPersonnel.VIDE);
    }

    @Override
    public Compte inscrireAgriculteur(IdentiteKeycloak identite, boolean activationAutorisee, ProfilPersonnel profil) {
        var candidat = Compte.inscriptionAgriculteur(UUID.randomUUID(), identite, horloge.instant(), profil);
        var compte = comptes.insererSiAbsent(candidat);
        if (activationAutorisee && compte.peutEtreActiveApresVerificationEmail()) {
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
