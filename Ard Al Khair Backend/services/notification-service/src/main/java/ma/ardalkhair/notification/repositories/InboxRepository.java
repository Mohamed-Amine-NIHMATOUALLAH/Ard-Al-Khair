package ma.ardalkhair.notification.repositories;

import ma.ardalkhair.notification.entities.InboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface InboxRepository extends JpaRepository<InboxEntity, UUID> {

    boolean existsByCleIdempotenceAndStatut(String cleIdempotence, String statut);

    Optional<InboxEntity> findByCleIdempotence(String cleIdempotence);

    @Modifying
    @Query("UPDATE InboxEntity e SET e.statut = 'TRAITE', e.misAJourA = :ts WHERE e.cleIdempotence = :cle")
    void marquerTraite(@Param("cle") String cle, @Param("ts") Instant ts);

    @Modifying
    @Query("UPDATE InboxEntity e SET e.statut = 'ECHEC', e.tentatives = :t, e.derniereErreur = :err, e.misAJourA = :ts WHERE e.cleIdempotence = :cle")
    void marquerEchec(@Param("cle") String cle, @Param("err") String erreur,
                      @Param("t") int tentatives, @Param("ts") Instant ts);
}
