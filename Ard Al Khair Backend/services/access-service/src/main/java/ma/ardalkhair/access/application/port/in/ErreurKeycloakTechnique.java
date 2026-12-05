package ma.ardalkhair.access.application.port.in;

public final class ErreurKeycloakTechnique extends RuntimeException {
    private final String code;
    public ErreurKeycloakTechnique(String code, String message, Throwable cause) {
        super(message, cause); this.code = code;
    }
    public String code() { return code; }
}
