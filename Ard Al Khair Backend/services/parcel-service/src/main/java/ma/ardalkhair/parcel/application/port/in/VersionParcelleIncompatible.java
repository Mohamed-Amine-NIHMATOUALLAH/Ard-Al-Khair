package ma.ardalkhair.parcel.application.port.in;

public class VersionParcelleIncompatible extends RuntimeException {
    public VersionParcelleIncompatible() { super("Version de parcelle obsolète."); }
}
