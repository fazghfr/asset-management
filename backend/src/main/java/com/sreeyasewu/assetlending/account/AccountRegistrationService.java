package com.sreeyasewu.assetlending.account;

import com.sreeyasewu.assetlending.auth.Account;
import com.sreeyasewu.assetlending.common.DomainException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountRegistrationService {
    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;

    public AccountRegistrationService(UserAccountRepository users, RoleRepository roles, PasswordEncoder passwords) {
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
    }

    @Transactional
    public Account register(RegisterRequest body) {
        if (users.existsByUsername(body.username()))
            throw DomainException.conflict("DUPLICATE_USERNAME", "Email is already registered.");
        // Public registration never accepts a role. The database unique constraint
        // remains the final guard if two callers pass the existence check together.
        var role = roles.findByName(RoleName.USER).orElseThrow(() -> new IllegalStateException("USER role is missing"));
        var account = users.saveAndFlush(new UserAccount(body.username(), body.firstName(), body.lastName(), passwords.encode(body.password()), role));
        return new Account(account.getId(), account.getUsername(), account.getFirstName(), account.getLastName(), RoleName.USER);
    }
}
