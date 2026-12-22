package com.sreeyasewu.assetlending.requisition;

import jakarta.persistence.*;
import com.sreeyasewu.assetlending.account.UserAccount;
import com.sreeyasewu.assetlending.asset.Asset;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.*;

@Entity
@Table(name = "asset_requisitions")
public class AssetRequisition {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "requested_at", nullable = false, columnDefinition = "datetime(6)")
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant requestedAt;
    @Column(name = "borrow_date", nullable = false)
    private LocalDate borrowDate;
    @Column(name = "return_due_date", nullable = false)
    private LocalDate returnDueDate;
    @Column(name = "returned_at", columnDefinition = "datetime(6)")
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant returnedAt;
    @Column(name = "necessity_remarks", nullable = false, columnDefinition = "text")
    private String necessityRemarks;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "requested_by", nullable = false)
    private UserAccount requestedBy;

    protected AssetRequisition() {}
    public AssetRequisition(Instant requestedAt, LocalDate borrowDate, LocalDate returnDueDate, Instant returnedAt, String necessityRemarks, Asset asset, UserAccount requestedBy) {
        this.requestedAt = requestedAt;
        this.borrowDate = borrowDate;
        this.returnDueDate = returnDueDate;
        this.returnedAt = returnedAt;
        this.necessityRemarks = necessityRemarks;
        this.asset = asset;
        this.requestedBy = requestedBy;
    }
    public Long getId() { return id; }
    public Instant getRequestedAt() { return requestedAt; }
    public LocalDate getBorrowDate() { return borrowDate; }
    public LocalDate getReturnDueDate() { return returnDueDate; }
    public Instant getReturnedAt() { return returnedAt; }
    public String getNecessityRemarks() { return necessityRemarks; }
    public Asset getAsset() { return asset; }
    public UserAccount getRequestedBy() { return requestedBy; }
    public void recordReturn(Instant at) { returnedAt = java.util.Objects.requireNonNull(at); }
}
