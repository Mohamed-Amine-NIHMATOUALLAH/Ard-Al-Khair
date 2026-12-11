package ma.ardalkhair.access.exceptions;

public final class ErreurKeycloakTechnique extends RuntimeException {
    private final String code;
    public ErreurKeycloakTechnique(String code, String message, Throwable cause) {
        super(message, cause); this.code = code;
    }
    public String code() { return code; }
}
