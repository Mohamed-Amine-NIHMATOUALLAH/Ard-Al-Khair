package ma.ardalkhair.access.infrastructure.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.util.List;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import ma.ardalkhair.access.exceptions.ErreurKeycloakTechnique;
import ma.ardalkhair.access.entities.Role;
import ma.ardalkhair.access.clients.KeycloakIdentitesAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.admin.client.resource.*;
import org.keycloak.representations.idm.*;

class KeycloakIdentitesAdapterTest {
    private Keycloak client; private KeycloakIdentitesAdapter adapter; private UserResource user; private RoleScopeResource roleScope; private RolesResource roles;
    @BeforeEach void setUp() {
        client=mock(Keycloak.class); adapter=new KeycloakIdentitesAdapter(client,"realm","http://issuer");
        var realm=mock(RealmResource.class); var users=mock(UsersResource.class); user=mock(UserResource.class); roleScope=mock(RoleScopeResource.class); var mappings=mock(RoleMappingResource.class); roles=mock(RolesResource.class);
        when(client.realm("realm")).thenReturn(realm); when(realm.users()).thenReturn(users); when(users.get("subject")).thenReturn(user); when(realm.roles()).thenReturn(roles); when(user.roles()).thenReturn(mappings); when(mappings.realmLevel()).thenReturn(roleScope);
    }
    @Test void inviterCreatesIdentityAssignsRoleAndSendsActions() {
        var response=mock(Response.class); when(response.getStatus()).thenReturn(201); when(response.getLocation()).thenReturn(URI.create("http://keycloak/users/subject")); when(client.realm("realm").users().create(any(UserRepresentation.class))).thenReturn(response);
        var role=new RoleRepresentation("AGRICULTEUR","AGRICULTEUR",false); var rr=mock(RoleResource.class); when(roles.get("AGRICULTEUR")).thenReturn(rr); when(rr.toRepresentation()).thenReturn(role);
        var id=adapter.inviter("farmer@example.test","Nom","Prenom",Role.AGRICULTEUR); assertEquals("subject",id.subject()); verify(roleScope).add(List.of(role)); verify(user).executeActionsEmail(List.of("VERIFY_EMAIL","UPDATE_PASSWORD"));
    }
    @Test void failedCreationIsRejected() { var response=mock(Response.class); when(response.getStatus()).thenReturn(409); when(client.realm("realm").users().create(any(UserRepresentation.class))).thenReturn(response); assertThrows(IllegalStateException.class,()->adapter.inviter("x@example.test","N","P",Role.AGRICULTEUR)); }
    @Test void enabledStateAndLogoutAreDelegated() { var r=new UserRepresentation(); when(user.toRepresentation()).thenReturn(r); adapter.activer("subject"); adapter.bloquer("subject"); adapter.desactiver("subject"); assertFalse(r.isEnabled()); verify(user,times(3)).update(r); adapter.revoquerSessions("subject"); verify(user).logout(); }
    @Test void roleAssignmentAndRemovalAreDelegated() { var role=new RoleRepresentation("CONSEILLER_AGRICOLE","CONSEILLER_AGRICOLE",false); var rr=mock(RoleResource.class); when(roles.get("CONSEILLER_AGRICOLE")).thenReturn(rr); when(rr.toRepresentation()).thenReturn(role); adapter.attribuerRole("subject",Role.CONSEILLER_AGRICOLE); adapter.retirerRole("subject",Role.CONSEILLER_AGRICOLE); verify(roleScope).add(List.of(role)); verify(roleScope).remove(List.of(role)); }
    @Test void operationalIdentityAndSessionsAreRead() { var r=new UserRepresentation(); r.setEnabled(true); when(user.toRepresentation()).thenReturn(r); var session=new UserSessionRepresentation(); session.setId("s1"); when(user.getUserSessions()).thenReturn(List.of(session)); when(roleScope.listEffective()).thenReturn(List.of(new RoleRepresentation("ADMINISTRATEUR","ADMINISTRATEUR",false))); assertTrue(adapter.estOperationnelle("subject",Role.ADMINISTRATEUR)); assertEquals(List.of("s1"),adapter.sessions("subject")); adapter.revoquerSession("subject","s1"); verify(client.realm("realm")).deleteSession("s1",false); }
    @Test void technicalErrorsAndForeignSessionsAreMapped() { doThrow(new WebApplicationException(Response.status(403).build())).when(user).getUserSessions(); assertEquals("KEYCLOAK_ADMIN_FORBIDDEN",assertThrows(ErreurKeycloakTechnique.class,()->adapter.sessions("subject")).code()); reset(user); doReturn(List.of()).when(user).getUserSessions(); assertThrows(SecurityException.class,()->adapter.revoquerSession("subject","foreign")); reset(user); doThrow(new ProcessingException("down")).when(user).getUserSessions(); assertEquals("KEYCLOAK_UNAVAILABLE",assertThrows(ErreurKeycloakTechnique.class,()->adapter.sessions("subject")).code()); }
}
