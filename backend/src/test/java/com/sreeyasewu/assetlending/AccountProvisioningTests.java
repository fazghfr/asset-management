package com.sreeyasewu.assetlending;
import com.sreeyasewu.assetlending.account.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest(properties = {"DEMO_ADMIN_PASSWORD=fixture-admin-password", "DEMO_USER_PASSWORD=fixture-user-password"})
@ActiveProfiles({"local", "demo"})
class AccountProvisioningTests {
    @Autowired UserAccountRepository users;
    @Autowired org.springframework.context.ApplicationContext context;
    @Test void demoAccountsHaveSeparateRolesAndBcryptHashesAndProvisioningIsIdempotent() throws Exception {
        var encoder = new BCryptPasswordEncoder();
        var admin = users.findByUsername("admin@example.com").orElseThrow();
        var user = users.findByUsername("user@example.com").orElseThrow();
        assertThat(admin.getRole().getName()).isEqualTo(RoleName.ADMIN);
        assertThat(user.getRole().getName()).isEqualTo(RoleName.USER);
        assertThat(encoder.matches("fixture-admin-password",admin.getPasswordHash())).isTrue();
        assertThat(encoder.matches("fixture-user-password",user.getPasswordHash())).isTrue();
        context.getBean("provisionAccounts",org.springframework.boot.ApplicationRunner.class).run(null);
        assertThat(users.findByUsername("admin@example.com").orElseThrow().getPasswordHash()).isEqualTo(admin.getPasswordHash());
    }
}
