package com.sreeyasewu.assetlending.auth;

import com.sreeyasewu.assetlending.account.RoleName;
import java.io.Serializable;

public record Account(Long id, String username, String firstName, String lastName, RoleName role) implements Serializable {
    @com.fasterxml.jackson.annotation.JsonProperty
    public String name() { return firstName + " " + lastName; }
}
