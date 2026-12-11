package ma.ardalkhair.notification.schedulers;

import ma.ardalkhair.notification.services.RappelService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class RappelScheduler {

    private static final Logger log = LoggerFactory.getLogger(RappelScheduler.class);

    private final RappelService rappelService;

    public RappelScheduler(RappelService rappelService) {
        this.rappelService = rappelService;
    }

    @Scheduled(fixedDelayString = "${notification.rappel.polling-ms:60000}")
    public void traiterRappelsDus() {
        int envoyes = rappelService.traiterRappelsDus();
        if (envoyes > 0) log.info("Rappels envoyés : {}", envoyes);
    }
}
