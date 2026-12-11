package ma.ardalkhair.sensor.exceptions;

public class VersionCapteurIncompatible extends RuntimeException {
    public VersionCapteurIncompatible() { super("Version de capteur obsolète."); }
}
