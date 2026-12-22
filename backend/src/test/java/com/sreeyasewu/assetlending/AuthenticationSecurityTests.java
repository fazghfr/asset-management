package com.sreeyasewu.assetlending;

import com.sreeyasewu.assetlending.account.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(AuthenticationSecurityTests.Probe.class)
class AuthenticationSecurityTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired PasswordEncoder encoder;
    @org.springframework.boot.test.web.server.LocalServerPort int port;
    static final String PASSWORD = "test password with spaces ";

    @BeforeEach void provision() {
        for (RoleName role : RoleName.values()) {
            String name = ("security-" + role.name()).toLowerCase(java.util.Locale.ROOT) + "@example.com";
            if (users.findByUsername(name).isEmpty()) users.saveAndFlush(new UserAccount(name, "Test", "Account", encoder.encode(PASSWORD), roles.findByName(role).orElseThrow()));
        }
    }

    record Browser(MockHttpSession session, String token) {}
    Browser bootstrap(MockHttpSession session) throws Exception {
        var builder = get("/api/auth/csrf");
        if (session != null) builder.session(session);
        var result = mvc.perform(builder).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.headerName").value("X-CSRF-TOKEN"))
            .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store"))).andReturn();
        return new Browser((MockHttpSession) result.getRequest().getSession(false), json.readTree(result.getResponse().getContentAsString()).path("data").path("token").asText());
    }
    ResultActions login(Browser browser, String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").session(browser.session()).header("X-CSRF-TOKEN", browser.token())
            .with(request -> { request.setRequestedSessionId(browser.session().getId()); request.setRequestedSessionIdValid(true); return request; })
            .contentType("application/json").content(json.writeValueAsString(java.util.Map.of("username", username, "password", password))));
    }
    Browser authenticated(RoleName role) throws Exception {
        var browser = bootstrap(null);
        login(browser, ("security-" + role.name()).toLowerCase(java.util.Locale.ROOT) + "@example.com", PASSWORD).andExpect(status().isOk());
        return bootstrap(browser.session());
    }

    @Test void bothAccountsLoginRotateSessionAndRestoreOnlyPublicAccountFields() throws Exception {
        for (RoleName role : RoleName.values()) {
            var browser = bootstrap(null);
            String oldId = browser.session().getId();
            var result = login(browser, "  security-" + role.name() + "@EXAMPLE.COM  ", PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value(role.name()))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist()).andReturn();
            assertThat(browser.session().getId()).isNotEqualTo(oldId);
            assertThat(json.readTree(result.getResponse().getContentAsString()).path("data").size()).isEqualTo(6);
            mvc.perform(get("/api/auth/me").session(browser.session())).andExpect(status().isOk()).andExpect(jsonPath("$.data.username").value(("security-" + role.name()).toLowerCase(java.util.Locale.ROOT) + "@example.com"));
            var context = (org.springframework.security.core.context.SecurityContext) browser.session().getAttribute("SPRING_SECURITY_CONTEXT");
            assertThat(((org.springframework.security.core.userdetails.User) context.getAuthentication().getPrincipal()).getPassword()).isNull();
        }
    }

    @Test void credentialValidationAndGenericAuthenticationFailures() throws Exception {
        var browser = bootstrap(null);
        for (String body : List.of("{", "{}", "{\"username\":\" \",\"password\":\"x\"}", "{\"username\":\"security-user@example.com\",\"password\":\" \"}"))
            mvc.perform(post("/api/auth/login").session(browser.session()).header("X-CSRF-TOKEN", browser.token()).contentType("application/json").content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        for (String name : List.of("security-user@example.com", "unknown@example.com", "security-User1@example.com"))
            login(browser, name, "incorrect").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
        login(browser, "security-user@example.com", PASSWORD.strip()).andExpect(status().isUnauthorized());
        login(browser, "security-user@example.com", "é".repeat(37)).andExpect(status().isBadRequest());
        login(browser, "x".repeat(101), PASSWORD).andExpect(status().isBadRequest());
    }

    @Test void anonymousAndExpiredSessionsUseJsonWithoutRedirects() throws Exception {
        for (String path : List.of("/api/auth/me", "/api/admin/assets", "/api/assets", "/api/categories"))
            mvc.perform(get(path)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED")).andExpect(header().doesNotExist("Location"));
        mvc.perform(get("/api/auth/me").cookie(new jakarta.servlet.http.Cookie("JSESSIONID", "expired"))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/logout").session(bootstrap(null).session()).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
            .andExpect(status().isUnauthorized());
    }

    @Test void csrfRequiredForLoginAndEveryUnsafeRoute() throws Exception {
        for (String path : List.of("/api/auth/login", "/api/auth/logout", "/api/admin/assets", "/api/requisitions")) {
            mvc.perform(post(path).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
            mvc.perform(post(path).header("X-CSRF-TOKEN", "invalid"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        }
    }

    @Test void loginInvalidatesOldCsrfAndLogoutInvalidatesSessionAndClearsCookie() throws Exception {
        var before = bootstrap(null);
        login(before, "security-user@example.com", PASSWORD).andExpect(status().isOk());
        mvc.perform(post("/api/auth/logout").session(before.session()).header("X-CSRF-TOKEN", before.token()))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
        var after = bootstrap(before.session());
        mvc.perform(post("/api/auth/logout").session(after.session()).header("X-CSRF-TOKEN", after.token()))
            .andExpect(status().isNoContent()).andExpect(content().string(""))
            .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.allOf(org.hamcrest.Matchers.containsString("JSESSIONID="), org.hamcrest.Matchers.containsString("Max-Age=0"), org.hamcrest.Matchers.containsString("HttpOnly"), org.hamcrest.Matchers.containsString("SameSite=Lax"))));
        assertThat(after.session().isInvalid()).isTrue();
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        var fresh = bootstrap(null);
        login(fresh, "security-user@example.com", PASSWORD).andExpect(status().isOk());
    }

    @Test void routeMatrixEnforcesBothRolesAndDeniesUnlistedPaths() throws Exception {
        var admin = authenticated(RoleName.ADMIN);
        var user = authenticated(RoleName.USER);
        for (var browser : List.of(admin, user)) {
            mvc.perform(get("/api/categories").session(browser.session())).andExpect(status().isOk());
            mvc.perform(get("/api/unplanned").session(browser.session())).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/admin/assets").session(admin.session())).andExpect(status().isOk());
        mvc.perform(get("/api/admin/assets").session(user.session())).andExpect(status().isForbidden());
        for (String path : List.of("/api/assets", "/api/requisitions/me")) {
            mvc.perform(get(path).session(user.session())).andExpect(status().isOk());
            mvc.perform(get(path).session(admin.session())).andExpect(status().isForbidden());
        }
        mvc.perform(get("/api/requisitions/me/{id}", Long.MAX_VALUE).session(user.session())).andExpect(status().isNotFound());
        mvc.perform(get("/api/requisitions/me/{id}", Long.MAX_VALUE).session(admin.session())).andExpect(status().isForbidden());
        mvc.perform(post("/api/requisitions").session(user.session()).header("X-CSRF-TOKEN", user.token())).andExpect(status().isBadRequest());
        mvc.perform(post("/api/requisitions").session(admin.session()).header("X-CSRF-TOKEN", admin.token())).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/assets").session(admin.session()).header("X-CSRF-TOKEN", admin.token()).contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/assets").session(user.session()).header("X-CSRF-TOKEN", user.token())).andExpect(status().isForbidden());
    }

    @Test void corsAllowsOnlyConfiguredCredentialedOrigin() throws Exception {
        mvc.perform(options("/api/auth/login").header("Origin", "http://localhost:5173").header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "content-type,x-csrf-token"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mvc.perform(get("/api/auth/csrf").header("Origin", "http://localhost:5173"))
            .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        for (String origin : List.of("https://unapproved.example", "http://127.0.0.1:5173", "http://localhost:5174")) {
            mvc.perform(options("/api/auth/login").header("Origin", origin).header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
            mvc.perform(get("/api/auth/csrf").header("Origin", origin)).andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        }
    }

    @Test void realHttpSessionCookieAndBrowserLifecycle() throws Exception {
        var cookies = new java.net.CookieManager(null, java.net.CookiePolicy.ACCEPT_ALL);
        var client = java.net.http.HttpClient.newBuilder().cookieHandler(cookies).build();
        String base = "http://localhost:" + port;
        var csrfResponse = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/csrf")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertThat(csrfResponse.statusCode()).isEqualTo(200);
        assertThat(csrfResponse.headers().firstValue("set-cookie").orElseThrow()).contains("JSESSIONID=", "Path=/", "HttpOnly", "SameSite=Lax").doesNotContain("Secure");
        String token = json.readTree(csrfResponse.body()).path("data").path("token").asText();
        String oldCookie = cookies.getCookieStore().getCookies().getFirst().getValue();
        var loggedIn = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/login"))
            .header("Content-Type", "application/json").header("X-CSRF-TOKEN", token)
            .POST(java.net.http.HttpRequest.BodyPublishers.ofString(json.writeValueAsString(java.util.Map.of("username", "security-user@example.com", "password", PASSWORD)))).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertThat(loggedIn.statusCode()).isEqualTo(200);
        assertThat(cookies.getCookieStore().getCookies().getFirst().getValue()).isNotEqualTo(oldCookie);
        assertThat(client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/me")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
        var refreshed = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/csrf")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        String newToken = json.readTree(refreshed.body()).path("data").path("token").asText();
        var loggedOut = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/logout")).header("X-CSRF-TOKEN", newToken).POST(java.net.http.HttpRequest.BodyPublishers.noBody()).build(), java.net.http.HttpResponse.BodyHandlers.ofString());
        assertThat(loggedOut.statusCode()).isEqualTo(204);
        assertThat(loggedOut.body()).isEmpty();
        assertThat(client.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(base + "/api/auth/me")).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
    }

    @RestController static class Probe {
        @GetMapping("/api/unplanned") String read() { return "ok"; }
    }
}
