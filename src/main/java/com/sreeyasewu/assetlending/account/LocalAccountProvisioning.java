package com.sreeyasewu.assetlending.account;

import org.springframework.context.annotation.*;
import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
@Configuration
@Profile("demo")
public class LocalAccountProvisioning {
    @Bean ApplicationRunner provisionAccounts(UserAccountRepository users, RoleRepository roles, PlatformTransactionManager manager,
        @Value("${DEMO_ADMIN_PASSWORD}") String adminPassword, @Value("${DEMO_USER_PASSWORD}") String userPassword) {
        return args -> {
            if (adminPassword.length() < 12 || userPassword.length() < 12 || adminPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72 || userPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
                throw new IllegalArgumentException("Demo passwords must have at least 12 characters and at most 72 UTF-8 bytes.");
            new TransactionTemplate(manager).executeWithoutResult(tx -> {
                var encoder = new BCryptPasswordEncoder(12);
                if (users.findByUsername("admin@example.com").isEmpty()) users.save(new UserAccount("admin@example.com", "Admin", "Account", encoder.encode(adminPassword), roles.findByName(RoleName.ADMIN).orElseThrow()));
                if (users.findByUsername("user@example.com").isEmpty()) users.save(new UserAccount("user@example.com", "User", "Account", encoder.encode(userPassword), roles.findByName(RoleName.USER).orElseThrow()));
            });
        };
    }
}
