package ma.ardalkhair.access.domain.model;

import java.time.Duration;
import java.time.Instant;

public final class AuthentificationRecente {
    private static final Duration DELAI = Duration.ofMinutes(5);

    private AuthentificationRecente() {
    }

    public static boolean estValide(Instant authentifieLe, Instant maintenant) {
        return authentifieLe != null && !authentifieLe.isAfter(maintenant)
                && !authentifieLe.isBefore(maintenant.minus(DELAI));
    }
}
