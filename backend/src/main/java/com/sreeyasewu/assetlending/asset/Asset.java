package com.sreeyasewu.assetlending.asset;

import jakarta.persistence.*;
import com.sreeyasewu.assetlending.category.Category;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.*;

@Entity
@Table(name = "assets")
public class Asset {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 50)
    private String code;
    @Column(nullable = false, length = 200)
    private String name;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "category_id", nullable = false)
    private Category category;
    @Enumerated(EnumType.STRING) @Column(name = "availability_status", nullable = false, length = 11)
    private AvailabilityStatus availabilityStatus;
    @Column(name = "deleted_at", columnDefinition = "datetime(6)")
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    private Instant deletedAt;

    protected Asset() {}
    public Asset(String code, String name, Category category, AvailabilityStatus availabilityStatus, Instant deletedAt) {
        this.code = code;
        this.name = name;
        this.category = category;
        this.availabilityStatus = availabilityStatus;
        this.deletedAt = deletedAt;
    }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public Category getCategory() { return category; }
    public AvailabilityStatus getAvailabilityStatus() { return availabilityStatus; }
    public Instant getDeletedAt() { return deletedAt; }
    public void update(String code, String name, Category category, AvailabilityStatus status) {
        this.code = code;
        this.name = name;
        this.category = category;
        this.availabilityStatus = status;
    }
    public void softDelete(Instant at) { deletedAt = java.util.Objects.requireNonNull(at); }
}
