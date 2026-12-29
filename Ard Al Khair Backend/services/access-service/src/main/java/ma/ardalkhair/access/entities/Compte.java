package ma.ardalkhair.access.entities;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Compte(UUID id, IdentiteKeycloak identite, Role role, StatutCompte statut,
                     Instant creeLe, Instant modifieLe, ProfilPersonnel profil, long version) {
    public Compte(UUID id, IdentiteKeycloak identite, Role role, StatutCompte statut,
                  Instant creeLe, Instant modifieLe) {
        this(id, identite, role, statut, creeLe, modifieLe, ProfilPersonnel.VIDE, 0);
    }
    public Compte {
        Objects.requireNonNull(id);
        Objects.requireNonNull(identite);
        Objects.requireNonNull(role);
        Objects.requireNonNull(statut);
        Objects.requireNonNull(creeLe);
        Objects.requireNonNull(modifieLe);
        Objects.requireNonNull(profil);
        if (version < 0) {
            throw new IllegalArgumentException("Version négative");
        }
        if (modifieLe.isBefore(creeLe)) {
            throw new IllegalArgumentException("Date de modification antérieure à la création");
        }
    }

    public static Compte inscriptionAgriculteur(UUID id, IdentiteKeycloak identite, Instant maintenant) {
        return inscriptionAgriculteur(id, identite, maintenant, ProfilPersonnel.VIDE);
    }

    public static Compte inscriptionAgriculteur(UUID id, IdentiteKeycloak identite, Instant maintenant, ProfilPersonnel profil) {
        return new Compte(id, identite, Role.AGRICULTEUR, StatutCompte.EN_ATTENTE, maintenant, maintenant, profil, 0);
    }

    public boolean estActif() {
        return statut == StatutCompte.ACTIF;
    }

    public boolean peutEtreActiveApresVerificationEmail() {
        return role == Role.AGRICULTEUR && statut == StatutCompte.EN_ATTENTE;
    }

    public Compte changerStatut(StatutCompte cible, Instant maintenant) {
        if (!statut.permetTransitionVers(cible)) {
            throw new TransitionCompteInvalide(statut, cible);
        }
        if (maintenant.isBefore(modifieLe)) {
            throw new IllegalArgumentException("Date de modification régressive");
        }
        return new Compte(id, identite, role, cible, creeLe, maintenant, profil, version);
    }
}
