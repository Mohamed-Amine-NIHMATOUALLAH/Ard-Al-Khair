package ma.ardalkhair.access.repositories;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ma.ardalkhair.access.entities.Compte;
import ma.ardalkhair.access.entities.IdentiteKeycloak;

public interface StockageComptes {
    Optional<Compte> rechercher(IdentiteKeycloak identite);

    Compte insererSiAbsent(Compte compte);

    Compte activerAgriculteurEnAttente(IdentiteKeycloak identite, Instant maintenant, UUID correlationId);
}
