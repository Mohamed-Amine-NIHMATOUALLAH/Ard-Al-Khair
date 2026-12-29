package ma.ardalkhair.access.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import java.util.List;
import ma.ardalkhair.access.clients.IdentitesKeycloak;
import ma.ardalkhair.access.entities.IdentiteKeycloak;
import ma.ardalkhair.access.services.impl.ServiceSessionsComptes;
import org.junit.jupiter.api.Test;

class ServiceSessionsComptesTest {
    @Test void listsAndRevokesSessionsForTheAuthenticatedIdentity() {
        var keycloak = mock(IdentitesKeycloak.class);
        var identity = new IdentiteKeycloak("issuer", "subject");
        when(keycloak.sessions("subject")).thenReturn(List.of("s1", "s2"));
        var service = new ServiceSessionsComptes(keycloak);
        assertEquals(List.of("s1", "s2"), service.lister(identity));
        service.revoquer(identity, "s1");
        verify(keycloak).revoquerSession("subject", "s1");
    }
}
