package ma.ardalkhair.access.domain.model;

public record ProfilPersonnel(String nom, String prenom, String telephone) {
    public static final ProfilPersonnel VIDE = new ProfilPersonnel(null, null, null);
}
