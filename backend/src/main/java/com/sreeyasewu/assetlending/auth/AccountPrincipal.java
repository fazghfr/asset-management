package com.sreeyasewu.assetlending.auth;

import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public final class AccountPrincipal extends User {
    private final Account account;
    public AccountPrincipal(Account account, String passwordHash) {
        super(account.username(), passwordHash, List.of(new SimpleGrantedAuthority("ROLE_" + account.role().name())));
        this.account = account;
    }
    public Account account() { return account; }
}
