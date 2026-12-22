package com.sreeyasewu.assetlending;

import com.sreeyasewu.assetlending.account.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class AccountRegistrationTests {
    static final String NAME = "registration-test-user@example.com";
    static final String PASSWORD = " A valid password with spaces ";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach @AfterEach void clearAccounts() {
        jdbc.update("delete from users where username like 'registration-test-%'");
    }
    ResultActions register(Map<String, ?> body) throws Exception {
        return mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json")
            .content(json.writeValueAsString(registrationBody(body))));
    }

    Map<String, Object> registrationBody(Map<String, ?> body) {
        var input = new HashMap<String, Object>(body);
        input.putIfAbsent("firstName", " Test ");
        input.putIfAbsent("lastName", " Account ");
        return input;
    }

    @Test void registrationAlwaysCreatesUserAndNeverReturnsCredentials() throws Exception {
        var input = new HashMap<String, Object>();
        input.put("username", "  " + NAME + "  ");
        input.put("password", PASSWORD);
        input.put("role", "ADMIN");
        input.put("roleId", 1);
        input.put("id", 9999);
        input.put("passwordHash", "client supplied hash");
        var response = register(input).andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.username").value(NAME)).andExpect(jsonPath("$.data.role").value("USER"))
            .andExpect(jsonPath("$.data.firstName").value("Test"))
            .andExpect(jsonPath("$.data.lastName").value("Account"))
            .andExpect(jsonPath("$.data.name").value("Test Account"))
            .andExpect(jsonPath("$.data.id").isNumber()).andReturn();
        assertThat(json.readTree(response.getResponse().getContentAsString()).path("data").size()).isEqualTo(6);
        var stored = users.findByUsername(NAME).orElseThrow();
        assertThat(stored.getRole().getName()).isEqualTo(RoleName.USER);
        assertThat(stored.getPasswordHash()).startsWith("$2a$12$");
        assertThat(passwords.matches(PASSWORD, stored.getPasswordHash())).isTrue();
        assertThat(passwords.matches(PASSWORD.strip(), stored.getPasswordHash())).isFalse();
        assertThat(new RegisterRequest(NAME, "Test", "Account", PASSWORD).toString()).doesNotContain(NAME, PASSWORD);
    }

    @Test void publicCsrfRegistrationThenExplicitLoginGrantsOnlyUserAccess() throws Exception {
        var bootstrap = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        var session = (MockHttpSession) bootstrap.getRequest().getSession(false);
        String token = json.readTree(bootstrap.getResponse().getContentAsString()).path("data").path("token").asText();
        String body = json.writeValueAsString(registrationBody(Map.of("username", NAME, "password", PASSWORD)));
        mvc.perform(post("/api/auth/register").session(session).header("X-CSRF-TOKEN", token)
            .contentType("application/json").content(body)).andExpect(status().isCreated());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").session(session).header("X-CSRF-TOKEN", token)
            .contentType("application/json").content(body)).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.role").value("USER"));
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/assets").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/assets").session(session)).andExpect(status().isForbidden());
    }

    @Test void missingAndInvalidCsrfCannotCreateAnAccount() throws Exception {
        var body = json.writeValueAsString(registrationBody(Map.of("username", NAME, "password", PASSWORD)));
        mvc.perform(post("/api/auth/register").contentType("application/json").content(body))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        mvc.perform(post("/api/auth/register").with(csrf().useInvalidToken()).contentType("application/json").content(body))
            .andExpect(status().isForbidden());
        assertThat(users.existsByUsername(NAME)).isFalse();
    }

    @Test void invalidBodiesAndPasswordLimitsCreateNothing() throws Exception {
        for (String raw : List.of("{", "null", "{}", "{\"username\":true,\"password\":{}}"))
            mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json").content(raw))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        for (String username : List.of("", "   ", "x".repeat(101), "plain-user", "a@", "a@localhost", "a b@example.com"))
            register(Map.of("username", username, "password", PASSWORD)).andExpect(status().isBadRequest());
        for (String password : List.of("", " ".repeat(12), "short", "x".repeat(73), "é".repeat(37), "😀".repeat(6)))
            register(Map.of("username", NAME, "password", password)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        assertThat(users.existsByUsername(NAME)).isFalse();
    }

    @Test void namesAreRequiredAndLimited() throws Exception {
        for (String field : List.of("firstName", "lastName")) {
            for (String value : List.of("", "   ", "x".repeat(101))) {
                var body = registrationBody(Map.of("username", NAME, "password", PASSWORD));
                body.put(field, value);
                register(body).andExpect(status().isBadRequest());
            }
            var body = registrationBody(Map.of("username", NAME, "password", PASSWORD));
            body.remove(field);
            mvc.perform(post("/api/auth/register").with(csrf()).contentType("application/json")
                .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
    }

    @Test void passwordsAtCharacterAndUtf8ByteBoundariesAreAccepted() throws Exception {
        register(Map.of("username", NAME, "password", "x".repeat(12))).andExpect(status().isCreated());
        register(Map.of("username", NAME.replace("@", "-unicode@"), "password", "😀".repeat(18))).andExpect(status().isCreated());
        var stored = users.findByUsername(NAME.replace("@", "-unicode@")).orElseThrow();
        assertThat(passwords.matches("😀".repeat(18), stored.getPasswordHash())).isTrue();
    }

    @Test void duplicateEmailsAreTrimmedAndCaseInsensitiveWithoutChangingExistingPassword() throws Exception {
        register(Map.of("username", NAME, "password", PASSWORD)).andExpect(status().isCreated());
        register(Map.of("username", " " + NAME + " ", "password", "a different password"))
            .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("DUPLICATE_USERNAME"));
        register(Map.of("username", NAME.replace("@", "-Case@"), "password", PASSWORD)).andExpect(status().isCreated());
        register(Map.of("username", NAME.replace("@", "-case@"), "password", PASSWORD)).andExpect(status().isConflict());
        assertThat(passwords.matches(PASSWORD, users.findByUsername(NAME).orElseThrow().getPasswordHash())).isTrue();
    }

    @Test void concurrentRegistrationsHaveOneWinnerAndOneDuplicateResponse() throws Exception {
        var start = new CyclicBarrier(2);
        Callable<Integer> attempt = () -> {
            start.await(5, TimeUnit.SECONDS);
            var result = register(Map.of("username", NAME, "password", PASSWORD)).andReturn();
            if (result.getResponse().getStatus() == 409)
                assertThat(json.readTree(result.getResponse().getContentAsString()).path("errorCode").asText()).isEqualTo("DUPLICATE_USERNAME");
            return result.getResponse().getStatus();
        };
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(attempt);
            var second = workers.submit(attempt);
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(201, 409);
        }
        assertThat(jdbc.queryForObject("select count(*) from users where username = ?", Integer.class, NAME)).isEqualTo(1);
    }
}
