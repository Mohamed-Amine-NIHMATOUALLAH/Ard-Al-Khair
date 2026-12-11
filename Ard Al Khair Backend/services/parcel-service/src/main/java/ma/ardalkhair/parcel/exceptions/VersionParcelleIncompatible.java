package ma.ardalkhair.parcel.exceptions;

public class VersionParcelleIncompatible extends RuntimeException {
    public VersionParcelleIncompatible() { super("Version de parcelle obsolète."); }
}
