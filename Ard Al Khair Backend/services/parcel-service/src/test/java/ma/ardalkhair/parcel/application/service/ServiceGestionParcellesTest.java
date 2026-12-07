package ma.ardalkhair.parcel.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import ma.ardalkhair.parcel.application.port.in.ParcelleIntrouvable;
import ma.ardalkhair.parcel.application.port.in.VersionParcelleIncompatible;
import ma.ardalkhair.parcel.application.port.out.StockageParcelles;
import ma.ardalkhair.parcel.domain.model.Parcelle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServiceGestionParcellesTest {
    private final StockageParcelles stockage = mock(StockageParcelles.class);
    private final Clock horloge = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);
    private ServiceGestionParcelles service;

    @BeforeEach void initialiser() { service = new ServiceGestionParcelles(stockage, horloge); }

    @Test void creeUneParcelleAvecHorodatageUtcEtProprietaire() {
        when(stockage.enregistrer(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> invocation.getArgument(0));
        Parcelle creee = service.creer("user-1", "Oliviers", new BigDecimal("2.5000"), "Meknès", null, null);
        assertThat(creee.proprietaire()).isEqualTo("user-1");
        assertThat(creee.creeLe()).isEqualTo(Instant.parse("2026-12-03T12:00:00Z"));
    }

    @Test void nePermetPasDeConsulterLaParcelleDUnAutreProprietaire() {
        UUID id = UUID.randomUUID();
        when(stockage.trouver(id, "user-2")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.consulter("user-2", id)).isInstanceOf(ParcelleIntrouvable.class);
    }

    @Test void supprimeApresVerificationDuProprietaire() {
        UUID id = UUID.randomUUID();
        when(stockage.trouver(id, "user-1")).thenReturn(Optional.of(new Parcelle(id, "user-1", "Verger",
                BigDecimal.ONE, "Fès", null, null, horloge.instant(), horloge.instant(), 0)));
        service.supprimer("user-1", id);
        verify(stockage).supprimer(id, "user-1");
    }

    @Test void refuseUneModificationAvecUneVersionObsolete() {
        UUID id = UUID.randomUUID();
        when(stockage.trouver(id, "user-1")).thenReturn(Optional.of(new Parcelle(id, "user-1", "Verger",
                BigDecimal.ONE, "Fès", null, null, horloge.instant(), horloge.instant(), 2)));
        assertThatThrownBy(() -> service.modifier("user-1", id, "Verger", BigDecimal.TEN, "Fès",
                null, null, 1)).isInstanceOf(VersionParcelleIncompatible.class);
    }
}
