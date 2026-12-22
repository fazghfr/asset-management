package com.sreeyasewu.assetlending.auth;

import com.sreeyasewu.assetlending.account.RoleName;
import java.io.Serializable;

public record Account(Long id, String username, RoleName role) implements Serializable {}
