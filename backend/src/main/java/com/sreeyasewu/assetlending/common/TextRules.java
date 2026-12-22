package com.sreeyasewu.assetlending.common;
import org.springframework.http.HttpStatus;
public final class TextRules {
    private TextRules() {}
    public static final int CATEGORY_NAME = 100, USERNAME = 100, ASSET_CODE = 50, ASSET_NAME = 200, REMARKS = 2000, NOTES = 2000;
    private record EmailValue(@jakarta.validation.constraints.Email String value) {}
    private static final class EmailValidation {
        private static final jakarta.validation.Validator VALIDATOR =
            jakarta.validation.Validation.buildDefaultValidatorFactory().getValidator();
    }
    public static String email(String value) {
        String email = required(value, USERNAME).toLowerCase(java.util.Locale.ROOT);
        if (!EmailValidation.VALIDATOR.validate(new EmailValue(email)).isEmpty()
                || !email.substring(email.indexOf('@') + 1).contains("."))
            throw invalid("A valid email address is required.");
        return email;
    }
    public static String required(String value, int max) {
        String normalized = optional(value,max);
        if (normalized == null) throw invalid("Text must not be blank.");
        return normalized;
    }
    public static String optional(String value, int max) {
        if (value == null) return null;
        String normalized = value.strip();
        if (normalized.codePointCount(0,normalized.length()) > max) throw invalid("Text exceeds the maximum length of " + max + ".");
        return normalized.isBlank() ? null : normalized;
    }
    private static DomainException invalid(String message) { return new DomainException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR",message); }
}
