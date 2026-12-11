package ma.ardalkhair.access.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.entities.ProfilPersonnel;
import ma.ardalkhair.access.entities.StatutCompte;

@Entity
@Table(name = "access_account")
public class CompteEntity {
    @Id
    private UUID id;
    @Column(name = "issuer", length = 512, nullable = false)
    private String issuer;
    @Column(name = "keycloak_id", length = 255, nullable = false)
    private String keycloakId;
    @Enumerated(EnumType.STRING)
    @Column(length = 24, nullable = false)
    private Role role;
    @Enumerated(EnumType.STRING)
    @Column(length = 16, nullable = false)
    private StatutCompte statut;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Column(length = 100)
    private String nom;
    @Column(length = 100)
    private String prenom;
    @Column(length = 32)
    private String telephone;
    @Version
    private long version;

    public CompteEntity() {
    }

    public Compte versDomaine() {
        return new Compte(id, new IdentiteKeycloak(issuer, keycloakId), role, statut, createdAt, updatedAt,
                new ProfilPersonnel(nom, prenom, telephone), version);
    }
}
