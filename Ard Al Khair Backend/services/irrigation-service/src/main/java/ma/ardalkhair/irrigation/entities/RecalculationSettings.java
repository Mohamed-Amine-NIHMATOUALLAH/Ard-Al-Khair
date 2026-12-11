package ma.ardalkhair.irrigation.entities;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

@Entity
@Table(name = "irrigation_recalculation_settings",
        uniqueConstraints = @UniqueConstraint(name = "irrigation_recalculation_owner_parcel_uq",
                columnNames = {"owner_subject", "parcel_id"}))
public class RecalculationSettings {
    @Id
    private UUID id;
    @Column(name = "owner_subject", nullable = false, length = 255)
    private String ownerSubject;
    @Column(name = "parcel_id", nullable = false)
    private UUID parcelId;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "interval_hours", nullable = false)
    private int intervalHours;
    @Column(name = "next_due_at")
    private Instant nextDueAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected RecalculationSettings() { }

    public RecalculationSettings(UUID id, String ownerSubject, UUID parcelId, boolean enabled,
            int intervalHours, Instant updatedAt, Instant nextDueAt) {
        this.id = id;
        this.ownerSubject = ownerSubject;
        this.parcelId = parcelId;
        configure(enabled, intervalHours, updatedAt, nextDueAt);
    }

    public void configure(boolean enabled, int intervalHours, Instant updatedAt, Instant nextDueAt) {
        if (intervalHours != 6 && intervalHours != 12 && intervalHours != 24) {
            throw new IllegalArgumentException("The interval must be 6, 12, or 24 hours.");
        }
        this.enabled = enabled;
        this.intervalHours = intervalHours;
        this.updatedAt = updatedAt;
        this.nextDueAt = enabled ? nextDueAt : null;
    }

    public void advance(Instant nextDueAt) { this.nextDueAt = nextDueAt; }
    public UUID getId() { return id; }
    public String getOwnerSubject() { return ownerSubject; }
    public UUID getParcelId() { return parcelId; }
    public boolean isEnabled() { return enabled; }
    public int getIntervalHours() { return intervalHours; }
    public Instant getNextDueAt() { return nextDueAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
