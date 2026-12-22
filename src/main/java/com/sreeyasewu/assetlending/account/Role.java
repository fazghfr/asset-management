package com.sreeyasewu.assetlending.account;

import jakarta.persistence.*;

import java.time.*;

@Entity
@Table(name = "roles")
public class Role {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING) @Column(nullable = false, unique = true, length = 5)
    private RoleName name;

    protected Role() {}
    public Role(RoleName name) {
        this.name = name;
    }
    public Long getId() { return id; }
    public RoleName getName() { return name; }
}
