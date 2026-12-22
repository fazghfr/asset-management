package com.sreeyasewu.assetlending.account;

import com.sreeyasewu.assetlending.common.*;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;

public record RegisterRequest(String username, String firstName, String lastName, String password) {
    public RegisterRequest {
        username = TextRules.email(username);
        firstName = TextRules.required(firstName, 100);
        lastName = TextRules.required(lastName, 100);
        if (password == null || password.isBlank() || password.codePointCount(0, password.length()) < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Password must contain at least 12 characters and at most 72 UTF-8 bytes.");
    }
    @Override public String toString() { return "RegisterRequest[REDACTED]"; }
}
