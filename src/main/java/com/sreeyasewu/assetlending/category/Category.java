package com.sreeyasewu.assetlending.category;

import jakarta.persistence.*;

import java.time.*;

@Entity
@Table(name = "categories")
public class Category {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 100)
    private String name;
    private Instant deletedAt;

    protected Category() {}
    public Category(String name) {
        this.name = name;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public Instant getDeletedAt() { return deletedAt; }
    public void softDelete(Instant now) { deletedAt = now; }
    public void rename(String name) { this.name = name; }
}
