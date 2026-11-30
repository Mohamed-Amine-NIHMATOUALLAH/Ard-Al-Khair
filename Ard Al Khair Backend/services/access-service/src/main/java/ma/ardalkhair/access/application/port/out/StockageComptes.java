package ma.ardalkhair.access.application.port.out;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import ma.ardalkhair.access.domain.model.Compte;
import ma.ardalkhair.access.domain.model.IdentiteKeycloak;

public interface StockageComptes {
    Optional<Compte> rechercher(IdentiteKeycloak identite);

    Compte insererSiAbsent(Compte compte);

    Compte activerAgriculteurEnAttente(IdentiteKeycloak identite, Instant maintenant, UUID correlationId);
}
