package com.sreeyasewu.assetlending.requisition;

import jakarta.persistence.*;
import com.sreeyasewu.assetlending.account.UserAccount;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.*;

@Entity
@Table(name = "asset_requisition_status_history")
public class StatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "requisition_id", nullable = false, updatable = false)
    private AssetRequisition requisition;
    @Enumerated(EnumType.STRING) @Column(nullable = false, updatable = false, length = 8)
    private RequisitionStatus status;
    @Column(name = "changed_at", nullable = false, updatable = false, columnDefinition = "datetime(6)")
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant changedAt;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "changed_by", nullable = false, updatable = false)
    private UserAccount changedBy;
    @Column(columnDefinition = "text", updatable = false)
    private String notes;

    protected StatusHistory() {}
    public StatusHistory(AssetRequisition requisition, RequisitionStatus status, Instant changedAt, UserAccount changedBy, String notes) {
        this.requisition = requisition;
        this.status = status;
        this.changedAt = changedAt;
        this.changedBy = changedBy;
        this.notes = notes;
    }
    public Long getId() { return id; }
    public AssetRequisition getRequisition() { return requisition; }
    public RequisitionStatus getStatus() { return status; }
    public Instant getChangedAt() { return changedAt; }
    public UserAccount getChangedBy() { return changedBy; }
    public String getNotes() { return notes; }
}
