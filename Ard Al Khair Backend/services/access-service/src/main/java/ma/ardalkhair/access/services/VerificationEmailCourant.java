package ma.ardalkhair.access.services;

public interface VerificationEmailCourant {
    boolean confirme(String jeton, String sujet, String email);
}
