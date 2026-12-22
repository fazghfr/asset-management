package com.sreeyasewu.assetlending.auth;

import com.sreeyasewu.assetlending.common.*;
import com.sreeyasewu.assetlending.account.AccountRegistrationService;
import com.sreeyasewu.assetlending.account.RegisterRequest;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contexts;
    private final SessionAuthenticationStrategy sessions;
    private final CsrfTokenRepository csrf;
    private final boolean secureCookie;
    private final AccountRegistrationService registrations;

    public AuthController(AuthenticationManager authenticationManager, SecurityContextRepository contexts,
            SessionAuthenticationStrategy sessions, CsrfTokenRepository csrf,
            @Value("${server.servlet.session.cookie.secure}") boolean secureCookie, AccountRegistrationService registrations) {
        this.authenticationManager = authenticationManager;
        this.contexts = contexts;
        this.sessions = sessions;
        this.csrf = csrf;
        this.secureCookie = secureCookie;
        this.registrations = registrations;
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
        @Override public String toString() { return "LoginRequest[REDACTED]"; }
    }
    public record CsrfResponse(String headerName, String token) {}

    @GetMapping("/csrf")
    ApiResponse<CsrfResponse> csrf(CsrfToken token) {
        return ApiResponse.success(new CsrfResponse(token.getHeaderName(), token.getToken()));
    }

    @PostMapping("/login")
    ApiResponse<Account> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        String username = TextRules.required(body.username(), TextRules.USERNAME);
        if (body.password().getBytes(StandardCharsets.UTF_8).length > 72)
            throw new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Password exceeds 72 UTF-8 bytes.");
        try {
            var authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, body.password()));
            sessions.onAuthentication(authentication, request, response);
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            contexts.saveContext(context, request, response);
            return ApiResponse.success(((AccountPrincipal) authentication.getPrincipal()).account());
        } catch (AuthenticationException exception) {
            throw new DomainException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required or invalid credentials.");
        }
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<Account> register(@RequestBody RegisterRequest body) {
        return ApiResponse.success(registrations.register(body));
    }

    @GetMapping("/me")
    ApiResponse<Account> me(@AuthenticationPrincipal AccountPrincipal principal) { return ApiResponse.success(principal.account()); }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        csrf.saveToken(null, request, response);
        var handler = new SecurityContextLogoutHandler();
        handler.setSecurityContextRepository(contexts);
        handler.logout(request, response, SecurityContextHolder.getContext().getAuthentication());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE,
            ResponseCookie.from("JSESSIONID", "").path("/").httpOnly(true).secure(secureCookie).sameSite("Lax").maxAge(0).build().toString()).build();
    }
}
