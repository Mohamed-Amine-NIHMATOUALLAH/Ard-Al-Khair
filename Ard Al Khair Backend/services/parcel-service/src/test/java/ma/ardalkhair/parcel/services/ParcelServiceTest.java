package ma.ardalkhair.parcel.services;

import ma.ardalkhair.parcel.entities.ParcelleEntity;
import ma.ardalkhair.parcel.exceptions.ParcelleIntrouvable;
import ma.ardalkhair.parcel.exceptions.VersionParcelleIncompatible;
import ma.ardalkhair.parcel.repositories.ParcelleRepository;
import ma.ardalkhair.parcel.services.impl.ParcelServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParcelServiceTest {

    @Mock ParcelleRepository repository;
    ParcelService service;
    final Clock horloge = Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);

    @BeforeEach void init() { service = new ParcelServiceImpl(repository, horloge); }

    private ParcelleEntity uneEntite(String proprietaire, long version) {
        // Utilisation de la factory method avec coordonnées valides
        var e = ParcelleEntity.creer(UUID.randomUUID(), proprietaire, "Oliviers",
                new BigDecimal("2.5"), "Meknès", null, null, horloge.instant());
        return e;
    }

    @Test void creer_delegue_au_repository() {
        when(repository.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        var result = service.creer("user-1", "Oliviers", new BigDecimal("2.5"), "Meknès", null, null);
        assertThat(result.getProprietaire()).isEqualTo("user-1");
        assertThat(result.getCreeLe()).isEqualTo(horloge.instant());
    }

    @Test void consulter_refus_si_autre_proprietaire() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndProprietaire(id, "user-2")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.consulter("user-2", id)).isInstanceOf(ParcelleIntrouvable.class);
    }

    @Test void supprimer_verifie_propriete() {
        var e = uneEntite("user-1", 0);
        when(repository.findByIdAndProprietaire(e.getId(), "user-1")).thenReturn(Optional.of(e));
        service.supprimer("user-1", e.getId());
        verify(repository).deleteByIdAndProprietaire(e.getId(), "user-1");
    }

    @Test void modifier_rejette_version_obsolete() {
        var e = uneEntite("user-1", 2);
        when(repository.findByIdAndProprietaire(e.getId(), "user-1")).thenReturn(Optional.of(e));
        assertThatThrownBy(() -> service.modifier("user-1", e.getId(), "X",
                BigDecimal.TEN, "Y", null, null, 1L))
                .isInstanceOf(VersionParcelleIncompatible.class);
    }

    @Test void lister_retourne_toutes_parcelles_proprietaire() {
        when(repository.findAllByProprietaireOrderByCreeLeDesc("user-1"))
                .thenReturn(List.of(uneEntite("user-1", 0)));
        assertThat(service.lister("user-1")).hasSize(1);
    }
}
