package ma.ardalkhair.access.application.port.in;

public interface VerificationEmailCourant {
    boolean confirme(String jeton, String sujet, String email);
}
