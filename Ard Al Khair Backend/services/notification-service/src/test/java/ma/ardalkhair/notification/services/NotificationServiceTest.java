package ma.ardalkhair.notification.services;

import ma.ardalkhair.notification.entities.NotificationEntity;
import ma.ardalkhair.notification.enums.*;
import ma.ardalkhair.notification.exceptions.NotificationAccessDeniedException;
import ma.ardalkhair.notification.exceptions.NotificationNotFoundException;
import ma.ardalkhair.notification.repositories.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository repo;
    NotificationService service;

    private static final UUID DEST = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-12-09T10:00:00Z");

    @BeforeEach
    void setUp() { service = new NotificationService(repo); }

    private NotificationEntity uneNotif(UUID dest) {
        return NotificationEntity.creer(dest, TypeNotification.DIAGNOSTIC, Priorite.INFO,
                "k.titre", "k.msg", null, UUID.randomUUID(), "disease-service", null, T0);
    }

    // --- UC-NOT-003 ---
    @Test
    void compterNonLues_delegue_au_repo() {
        when(repo.countNonLuesByDest(DEST)).thenReturn(3L);
        assertThat(service.compterNonLues(DEST)).isEqualTo(3L);
    }

    // --- UC-NOT-004 ---
    @Test
    void marquerLue_notif_non_lue_persiste() {
        var n = uneNotif(DEST);
        when(repo.findById(n.getId())).thenReturn(Optional.of(n));
        when(repo.save(any())).thenReturn(n);
        service.marquerLue(DEST, n.getId());
        verify(repo).save(n);
        assertThat(n.getStatut()).isEqualTo(StatutNotification.LUE);
    }

    @Test
    void marquerLue_deja_lue_ne_persiste_pas() {
        var n = uneNotif(DEST);
        n.marquerCommeLue(T0);
        when(repo.findById(n.getId())).thenReturn(Optional.of(n));
        service.marquerLue(DEST, n.getId());
        verify(repo, never()).save(any());
    }

    @Test
    void marquerLue_refus_si_autre_dest() {
        var n = uneNotif(UUID.randomUUID());
        when(repo.findById(n.getId())).thenReturn(Optional.of(n));
        assertThatThrownBy(() -> service.marquerLue(DEST, n.getId()))
                .isInstanceOf(NotificationAccessDeniedException.class);
    }

    @Test
    void marquerLue_introuvable_leve_exception() {
        var id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.marquerLue(DEST, id))
                .isInstanceOf(NotificationNotFoundException.class);
    }

    // --- UC-NOT-002 ---
    @Test
    void consulterParId_refus_si_autre_dest() {
        var n = uneNotif(UUID.randomUUID());
        when(repo.findById(n.getId())).thenReturn(Optional.of(n));
        assertThatThrownBy(() -> service.consulterParId(DEST, n.getId()))
                .isInstanceOf(NotificationAccessDeniedException.class);
    }

    // --- UC-NOT-005 ---
    @Test
    void marquerToutesLues_delegue_au_repo() {
        when(repo.marquerToutesLues(eq(DEST), any(Instant.class))).thenReturn(5);
        assertThat(service.marquerToutesLues(DEST)).isEqualTo(5);
    }

    // --- UC-NOT-001 ---
    @Test
    void lister_borne_taille_a_100() {
        when(repo.findByFiltre(eq(DEST), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        service.lister(DEST, null, null, null, 0, 999);
        verify(repo).findByFiltre(eq(DEST), isNull(), isNull(), isNull(),
                argThat(p -> p.getPageSize() == 100));
    }
}
