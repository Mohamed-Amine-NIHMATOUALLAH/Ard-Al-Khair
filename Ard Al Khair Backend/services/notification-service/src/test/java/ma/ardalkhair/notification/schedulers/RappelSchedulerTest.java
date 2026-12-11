package ma.ardalkhair.notification.schedulers;

import ma.ardalkhair.notification.services.RappelService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RappelSchedulerTest {

    @Mock RappelService rappelService;

    @Test
    void traiterRappelsDus_delegue_au_service() {
        var scheduler = new RappelScheduler(rappelService);
        when(rappelService.traiterRappelsDus()).thenReturn(2);
        scheduler.traiterRappelsDus();
        verify(rappelService).traiterRappelsDus();
    }

    @Test
    void traiterRappelsDus_zero_rappels_pas_de_log() {
        var scheduler = new RappelScheduler(rappelService);
        when(rappelService.traiterRappelsDus()).thenReturn(0);
        scheduler.traiterRappelsDus(); // pas d'exception attendue
        verify(rappelService).traiterRappelsDus();
    }
}
