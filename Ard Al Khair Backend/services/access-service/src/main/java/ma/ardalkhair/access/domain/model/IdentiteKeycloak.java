package ma.ardalkhair.access.domain.model;

public record IdentiteKeycloak(String issuer, String subject) {
    public IdentiteKeycloak {
        if (issuer == null || issuer.isBlank() || issuer.length() > 512
                || subject == null || subject.isBlank() || subject.length() > 255) {
            throw new IllegalArgumentException("Identité Keycloak invalide");
        }
    }
}
