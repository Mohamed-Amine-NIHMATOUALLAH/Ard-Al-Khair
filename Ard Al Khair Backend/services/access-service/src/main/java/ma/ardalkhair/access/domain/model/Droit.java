package ma.ardalkhair.access.domain.model;

import java.util.Arrays;
import java.util.List;

public enum Droit {
    PROFILE_READ_SELF(true),
    PROFILE_UPDATE_SELF(true),
    SESSION_READ_SELF(true),
    SESSION_REVOKE_SELF(true),
    ACCOUNT_READ(false),
    ACCOUNT_LIST(false),
    ACCOUNT_CREATE_ADVISOR(false),
    ACCOUNT_CREATE_ADMIN(false),
    ACCOUNT_ACTIVATE(false),
    ACCOUNT_BLOCK(false),
    ACCOUNT_UNBLOCK(false),
    ACCOUNT_DISABLE(false),
    ACCOUNT_REACTIVATE(false),
    ROLE_READ(false),
    ROLE_ASSIGN(false),
    ROLE_REVOKE(false),
    PERMISSION_READ(false),
    SESSION_REVOKE_OTHER(false),
    AUDIT_READ(false);

    private final boolean personnel;

    Droit(boolean personnel) {
        this.personnel = personnel;
    }

    public boolean autorisePour(Compte compte) {
        return compte.estActif() && (personnel || compte.role() == Role.ADMINISTRATEUR);
    }

    public static List<Droit> pour(Role role) {
        return Arrays.stream(values()).filter(droit -> droit.personnel || role == Role.ADMINISTRATEUR).toList();
    }
}
