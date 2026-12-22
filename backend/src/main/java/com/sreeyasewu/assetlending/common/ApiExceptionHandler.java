package com.sreeyasewu.assetlending.common;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.*;
import org.springframework.web.method.annotation.*;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.dao.*;
import jakarta.validation.ConstraintViolationException;
import java.util.*;
@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(DomainException.class)
    ResponseEntity<ApiError> domain(DomainException e) { return ResponseEntity.status(e.status()).body(new ApiError(e.getMessage(), e.code())); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError> validation(MethodArgumentNotValidException e) {
        Map<String, String> fields = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return ResponseEntity.badRequest().body(new ApiError("Invalid request.", "VALIDATION_ERROR", fields));
    }
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class, HandlerMethodValidationException.class, ConstraintViolationException.class})
    ResponseEntity<ApiError> invalid(Exception e) { return ResponseEntity.badRequest().body(new ApiError("Invalid request.", "VALIDATION_ERROR")); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrity(DataIntegrityViolationException e) {
        // Classify named unique constraints without returning database messages or input values.
        String detail = String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
        String code = detail.contains("uk_categories_name") ? "DUPLICATE_CATEGORY_NAME"
            : detail.contains("uk_assets_code") ? "DUPLICATE_ASSET_CODE"
            : detail.contains("uk_users_username") ? "DUPLICATE_USERNAME" : "DATA_CONFLICT";
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("The operation conflicts with existing data.", code));
    }
    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ApiError> lock(PessimisticLockingFailureException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("The asset is being changed. Please retry.", "CONCURRENT_MODIFICATION"));
    }
}
