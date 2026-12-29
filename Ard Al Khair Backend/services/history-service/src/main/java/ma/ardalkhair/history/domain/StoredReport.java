package ma.ardalkhair.history.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "stored_report", indexes = @Index(name = "idx_report_user_date", columnList = "user_subject,created_at"))
public class StoredReport {
    @Id private UUID id;
    @Column(name = "user_subject", nullable = false) private String userSubject;
    @Column(name = "report_type", nullable = false, length = 32) private String reportType;
    @Column(name = "file_name", nullable = false) private String fileName;
    @JdbcTypeCode(SqlTypes.LONGVARBINARY)
    @Column(name = "content", nullable = false, columnDefinition = "bytea") private byte[] content;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "parcel_id", length = 120) private String parcelId;
    @Column(name = "parcel_name", length = 120) private String parcelName;
    @Column(name = "diagnostic_id", length = 80) private String diagnosticId;

    protected StoredReport() {}
    public StoredReport(String user, String type, String fileName, byte[] content) {
        this(UUID.randomUUID(), user, type, fileName, content);
    }
    public StoredReport(UUID id, String user, String type, String fileName, byte[] content) {
        this.id = id;
        this.userSubject = user;
        this.reportType = type;
        this.fileName = fileName;
        this.content = content;
        this.createdAt = Instant.now();
    }
    public void attachDiagnostic(String id, String parcelId, String parcelName) {
        diagnosticId = id;
        attachParcel(parcelId, parcelName);
    }
    public void attachParcel(String parcelId, String parcelName) {
        this.parcelId = parcelId;
        this.parcelName = parcelName;
    }
    public UUID getId() { return id; }
    public String getUserSubject() { return userSubject; }
    public String getReportType() { return reportType; }
    public String getFileName() { return fileName; }
    public byte[] getContent() { return content; }
    public Instant getCreatedAt() { return createdAt; }
    public String getParcelId() { return parcelId; }
    public String getParcelName() { return parcelName; }
    public String getDiagnosticId() { return diagnosticId; }
}
