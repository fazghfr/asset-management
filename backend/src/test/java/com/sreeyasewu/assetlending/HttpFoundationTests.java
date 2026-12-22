package com.sreeyasewu.assetlending;
import com.sreeyasewu.assetlending.common.*;
import com.sreeyasewu.assetlending.asset.AvailabilityStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import java.time.*;
import java.util.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class HttpFoundationTests {
    MockMvc mvc;
    @BeforeEach void setup() { mvc = MockMvcBuilders.standaloneSetup(new Probe()).setControllerAdvice(new ApiExceptionHandler()).build(); }
    record Input(@NotBlank String name, @NotNull AvailabilityStatus status, @NotNull LocalDate date) {}
    @RestController static class Probe {
        @PostMapping("/probe") ApiResponse<Input> create(@Valid @RequestBody Input body) { return ApiResponse.success(body); }
        @GetMapping("/probe/{id}") ApiResponse<Long> read(@PathVariable long id) { return ApiResponse.success(QueryConventions.positiveId(id)); }
        @GetMapping("/missing") Object missing() { throw DomainException.notFound("Asset"); }
        @GetMapping("/duplicate") Object duplicate() { throw new DataIntegrityViolationException("test",new RuntimeException("uk_assets_code")); }
        @GetMapping("/conflict") Object conflict() { throw DomainException.conflict("ASSET_DATE_CONFLICT","Dates conflict."); }
        @GetMapping("/time") Object time() { return ApiResponse.success(new BusinessTime(Clock.fixed(Instant.parse("2026-12-22T03:00:00Z"),ZoneId.of("Asia/Jakarta"))).timestamp(Instant.parse("2026-12-22T03:00:00Z"))); }
        @GetMapping("/page") Object page() { return PageResponse.from(new PageImpl<>(List.of("asset"),PageRequest.of(0,10),1)); }
    }
    @Test void malformedEnumsDatesAndBlankInputUseValidationEnvelope() throws Exception {
        for (String body : List.of("{", "{\"name\":\"A\",\"status\":\"INVALID\",\"date\":\"2026-12-22\"}", "{\"name\":\"A\",\"status\":\"AVAILABLE\",\"date\":\"not-a-date\"}"))
            mvc.perform(post("/probe").contentType("application/json").content(body)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        mvc.perform(post("/probe").contentType("application/json").content("{\"name\":\" \",\"status\":\"AVAILABLE\",\"date\":\"2026-12-22\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.name").exists());
    }
    @Test void invalidIdsMissingRecordsDuplicatesAndConflictsAreMapped() throws Exception {
        for (String id : List.of("0","-1","abc","9223372036854775808")) mvc.perform(get("/probe/"+id)).andExpect(status().isBadRequest());
        mvc.perform(get("/missing")).andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
        mvc.perform(get("/duplicate")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("DUPLICATE_ASSET_CODE"));
        mvc.perform(get("/conflict")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_DATE_CONFLICT"));
    }
    @Test void successPageAndTimestampSerializationMatchContract() throws Exception {
        mvc.perform(get("/probe/1")).andExpect(status().isOk()).andExpect(jsonPath("$.message").value("Success")).andExpect(jsonPath("$.data").value(1));
        mvc.perform(get("/page")).andExpect(jsonPath("$.data[0]").value("asset")).andExpect(jsonPath("$.pagination.page").value(0)).andExpect(jsonPath("$.pagination.totalElements").value(1));
        mvc.perform(get("/time")).andExpect(jsonPath("$.data").value("2026-12-22T10:00:00+07:00"));
    }
}
