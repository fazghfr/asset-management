package com.sreeyasewu.assetlending;

import com.sreeyasewu.assetlending.account.*;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.category.*;
import com.sreeyasewu.assetlending.requisition.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(InventoryTests.TimeConfiguration.class)
class InventoryTests {
    @TestConfiguration static class TimeConfiguration {
        @Bean @Primary Clock fixedClock() { return Clock.fixed(DomainFixtures.NOW, ZoneId.of("Asia/Jakarta")); }
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired CategoryRepository categories;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean AssetRepository assets;
    @Autowired AssetRequisitionRepository requests;
    @Autowired StatusHistoryRepository history;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired TransactionTemplate tx;
    Long categoryId;
    Long actorId;

    @BeforeEach void setup() {
        clearInventory();
        categoryId = categories.saveAndFlush(new Category("Laptop")).getId();
        actorId = users.findByUsername("inventory-fixture").orElseGet(() -> users.saveAndFlush(
            new UserAccount("inventory-fixture", "Test", "Account", "$2a$12$unusedTestHash", roles.findByName(RoleName.USER).orElseThrow()))).getId();
    }
    @AfterEach void clearInventory() {
        jdbc.update("delete from asset_requisition_status_history");
        jdbc.update("delete from asset_requisitions");
        jdbc.update("delete from assets");
        jdbc.update("delete from categories");
        jdbc.update("delete from users where username = ?", "inventory-fixture");
    }
    ResultActions admin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user("admin").roles("ADMIN")).with(csrf()));
    }
    ResultActions write(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return admin(request.contentType("application/json").content(json.writeValueAsString(body)));
    }
    Map<String, Object> body(String code, String status) {
        return Map.of("code", code, "name", " ThinkPad ", "categoryId", categoryId, "availabilityStatus", status);
    }
    long create(String code) throws Exception {
        var result = write(post("/api/admin/assets"), body(code, "AVAILABLE")).andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.name").value("ThinkPad")).andExpect(jsonPath("$.data.category.name").value("Laptop"))
            .andExpect(jsonPath("$.data.borrowingAvailable").value(true)).andExpect(jsonPath("$.data.borrowingStatus").value("AVAILABLE")).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
    }
    void loan(long assetId, int start, int end, RequisitionStatus... statuses) {
        tx.executeWithoutResult(ignored -> {
            var actor = users.findById(actorId).orElseThrow();
            var request = requests.saveAndFlush(new AssetRequisition(DomainFixtures.NOW, LocalDate.of(2026,12,22).plusDays(start),
                LocalDate.of(2026,12,22).plusDays(end), null, "Fixture", assets.findById(assetId).orElseThrow(), actor));
            for (var state : statuses) {
                if (state == RequisitionStatus.RETURNED) request.recordReturn(DomainFixtures.NOW);
                history.save(new StatusHistory(request, state, DomainFixtures.NOW, actor, "Fixture"));
            }
        });
    }

    @Test void categoryCrudSearchCountsAndDatabaseUniqueness() throws Exception {
        var result = write(post("/api/admin/categories"), Map.of("name", " Audio ")).andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.name").value("Audio")).andExpect(jsonPath("$.data.activeAssetCount").value(0)).andReturn();
        long id = json.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
        write(post("/api/admin/categories"), Map.of("name", "Audio")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("DUPLICATE_CATEGORY_NAME"));
        write(put("/api/admin/categories/{id}", id), Map.of("name", "Laptop")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("DUPLICATE_CATEGORY_NAME"));
        write(put("/api/admin/categories/{id}", id), Map.of("name", " Sound ")).andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Sound"));
        mvc.perform(get("/api/categories").param("search", "sOu").with(user("borrower").roles("USER"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1));
        admin(get("/api/categories")).andExpect(jsonPath("$.data[0].name").value("Laptop")).andExpect(jsonPath("$.data[1].name").value("Sound"));
        admin(get("/api/categories").param("search", "absent")).andExpect(jsonPath("$.data").isEmpty());
        admin(delete("/api/admin/categories/{id}", id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        admin(delete("/api/admin/categories/{id}", id)).andExpect(status().isNotFound());
    }

    @Test void deletedAssetKeepsCategoryReferenceAndCodeButLeavesActiveCount() throws Exception {
        long id = create("LPT001");
        loan(id, -1, 0, RequisitionStatus.APPROVED, RequisitionStatus.RETURNED);
        admin(get("/api/categories")).andExpect(jsonPath("$.data[0].activeAssetCount").value(1));
        admin(delete("/api/admin/categories/{id}", categoryId)).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("CATEGORY_IN_USE"));
        admin(delete("/api/admin/assets/{id}", id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        admin(get("/api/admin/assets")).andExpect(jsonPath("$.data").isEmpty());
        admin(get("/api/categories")).andExpect(jsonPath("$.data[0].activeAssetCount").value(0));
        write(post("/api/admin/assets"), body("LPT001", "AVAILABLE")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("DUPLICATE_ASSET_CODE"));
        write(put("/api/admin/assets/{id}", id), body("LPT002", "AVAILABLE")).andExpect(status().isNotFound());
        admin(delete("/api/admin/assets/{id}", id)).andExpect(status().isNotFound());
        admin(delete("/api/admin/categories/{id}", categoryId)).andExpect(status().isNoContent());
        admin(get("/api/categories")).andExpect(jsonPath("$.data").isEmpty());
        admin(delete("/api/admin/categories/{id}", categoryId)).andExpect(status().isNotFound());
        write(put("/api/admin/categories/{id}", categoryId), Map.of("name", "Renamed")).andExpect(status().isNotFound());
        write(post("/api/admin/assets"), body("NEW-ASSET", "AVAILABLE")).andExpect(status().isNotFound());
        var otherCategory = categories.saveAndFlush(new Category("Other"));
        var otherBody = new HashMap<>(body("OTHER", "AVAILABLE"));
        otherBody.put("categoryId", otherCategory.getId());
        var otherResult = write(post("/api/admin/assets"), otherBody).andExpect(status().isCreated()).andReturn();
        long otherId = json.readTree(otherResult.getResponse().getContentAsString()).path("data").path("id").asLong();
        write(put("/api/admin/assets/{id}", otherId), body("OTHER", "AVAILABLE")).andExpect(status().isNotFound());
        assertThat(categories.findById(categoryId).orElseThrow().getDeletedAt()).isEqualTo(DomainFixtures.NOW);
        assertThat(assets.findById(id).orElseThrow().getCategory().getId()).isEqualTo(categoryId);
        assertThat(jdbc.queryForObject("select count(*) from asset_requisition_status_history", Long.class)).isEqualTo(2L);
        admin(get("/api/admin/requisitions")).andExpect(jsonPath("$.data[0].asset.code").value("LPT001"));
    }

    @Test void activeAssetGuardDoesNotDependOnHistoricalReferenceCount() throws Exception {
        create("RACED-REFERENCE");
        // A historical reference count must not bypass the active-asset guard.
        org.mockito.Mockito.doReturn(0L).when(assets).countByCategoryId(categoryId);
        admin(delete("/api/admin/categories/{id}", categoryId)).andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("CATEGORY_IN_USE"));
        assertThat(categories.existsById(categoryId)).isTrue();
    }

    @Test void validationAndMissingReferences() throws Exception {
        for (String name : List.of("", " \t ", "x".repeat(101)))
            write(post("/api/admin/categories"), Map.of("name", name)).andExpect(status().isBadRequest());
        write(post("/api/admin/categories"), Map.of()).andExpect(status().isBadRequest());
        for (String raw : List.of("{", "{}", "null", "{\"name\":null}"))
            admin(post("/api/admin/categories").contentType("application/json").content(raw)).andExpect(status().isBadRequest());
        for (var entry : Map.<String, Object>of("code", "x".repeat(51), "name", "x".repeat(201), "categoryId", 0, "availabilityStatus", "UNKNOWN").entrySet()) {
            var invalid = new HashMap<>(body("CODE", "AVAILABLE")); invalid.put(entry.getKey(), entry.getValue());
            write(post("/api/admin/assets"), invalid).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        }
        for (String field : body("CODE", "AVAILABLE").keySet()) {
            var invalid = new HashMap<>(body("CODE", "AVAILABLE")); invalid.remove(field);
            write(post("/api/admin/assets"), invalid).andExpect(status().isBadRequest());
        }
        for (String field : List.of("code", "name")) {
            var invalid = new HashMap<>(body("CODE", "AVAILABLE")); invalid.put(field, "  ");
            write(post("/api/admin/assets"), invalid).andExpect(status().isBadRequest());
        }
        var missing = new HashMap<>(body("CODE", "AVAILABLE")); missing.put("categoryId", Long.MAX_VALUE);
        write(post("/api/admin/assets"), missing).andExpect(status().isNotFound());
        write(put("/api/admin/assets/{id}", Long.MAX_VALUE), body("CODE", "AVAILABLE")).andExpect(status().isNotFound());
        write(put("/api/admin/categories/{id}", Long.MAX_VALUE), Map.of("name", "X")).andExpect(status().isNotFound());
        for (String path : List.of("/api/admin/assets/0", "/api/admin/categories/-1", "/api/admin/assets/nope"))
            admin(delete(path)).andExpect(status().isBadRequest());
        for (var entry : Map.of("page", "-1", "size", "101", "categoryId", "0", "availabilityStatus", "UNKNOWN").entrySet())
            admin(get("/api/admin/assets").param(entry.getKey(), entry.getValue())).andExpect(status().isBadRequest());
        admin(get("/api/admin/assets").param("size", "0")).andExpect(status().isBadRequest());
        admin(get("/api/admin/assets").param("page", "abc")).andExpect(status().isBadRequest());
    }

    @Test void assetEditsFiltersLiteralSearchAndDeterministicPages() throws Exception {
        long first = create("A_1");
        long second = create("B2");
        write(put("/api/admin/assets/{id}", second), body("A_1", "AVAILABLE")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("DUPLICATE_ASSET_CODE"));
        var other = categories.saveAndFlush(new Category("Audio"));
        var edit = new HashMap<>(body("B2", "UNAVAILABLE")); edit.put("categoryId", other.getId());
        write(put("/api/admin/assets/{id}", second), edit).andExpect(status().isOk()).andExpect(jsonPath("$.data.category.name").value("Audio"))
            .andExpect(jsonPath("$.data.borrowingAvailable").value(false)).andExpect(jsonPath("$.data.borrowingStatus").value("UNAVAILABLE"));
        admin(get("/api/admin/assets").param("size", "1")).andExpect(jsonPath("$.data[0].id").value(first)).andExpect(jsonPath("$.pagination.totalElements").value(2)).andExpect(jsonPath("$.pagination.totalPages").value(2));
        admin(get("/api/admin/assets").param("size", "1").param("page", "1")).andExpect(jsonPath("$.data[0].id").value(second));
        admin(get("/api/admin/assets").param("page", "10")).andExpect(jsonPath("$.data").isEmpty()).andExpect(jsonPath("$.pagination.totalElements").value(2));
        admin(get("/api/admin/assets").param("search", "think").param("categoryId", other.getId().toString()).param("availabilityStatus", "UNAVAILABLE"))
            .andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(second));
        admin(get("/api/admin/assets").param("search", "a_")).andExpect(jsonPath("$.data[0].id").value(first));
        admin(get("/api/admin/assets").param("search", "%")).andExpect(jsonPath("$.data").isEmpty());
        admin(get("/api/admin/assets").param("categoryId", Long.toString(Long.MAX_VALUE))).andExpect(jsonPath("$.data").isEmpty());
    }

    @Test void outstandingApprovalsBlockDisablingAndDeletionForAllDates() throws Exception {
        for (int start : List.of(-10, 0, 5)) {
            long id = create("LOAN" + start);
            loan(id, start, start + 2, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
            write(put("/api/admin/assets/{id}", id), body("LOAN" + start, "UNAVAILABLE")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_HAS_ACTIVE_REQUISITIONS"));
            admin(delete("/api/admin/assets/{id}", id)).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_HAS_ACTIVE_REQUISITIONS"));
            write(put("/api/admin/assets/{id}", id), body("LOAN" + start, "AVAILABLE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availabilityStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.data.borrowingStatus").value(start < 0 ? "OVERDUE" : start == 0 ? "BORROWED" : "RESERVED"))
                .andExpect(jsonPath("$.data.borrowingAvailable").value(start > 0));
        }
    }

    @Test void pendingBlocksDeletionButAllowsDisableAndTerminalHistorySurvivesDeletion() throws Exception {
        long pending = create("PENDING");
        loan(pending, 0, 2, RequisitionStatus.PENDING);
        write(put("/api/admin/assets/{id}", pending), body("PENDING", "UNAVAILABLE")).andExpect(status().isOk());
        admin(delete("/api/admin/assets/{id}", pending)).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_HAS_ACTIVE_REQUISITIONS"));
        for (var terminal : List.of(RequisitionStatus.REJECTED, RequisitionStatus.RETURNED)) {
            long id = create(terminal.name());
            loan(id, 0, 2, RequisitionStatus.PENDING, RequisitionStatus.APPROVED, terminal);
            if (terminal == RequisitionStatus.RETURNED)
                admin(get("/api/admin/assets").param("search", terminal.name())).andExpect(jsonPath("$.data[0].borrowingStatus").value("AVAILABLE"))
                    .andExpect(jsonPath("$.data[0].borrowingAvailable").value(true));
            write(put("/api/admin/assets/{id}", id), body(terminal.name(), "UNAVAILABLE")).andExpect(status().isOk());
            admin(delete("/api/admin/assets/{id}", id)).andExpect(status().isNoContent());
            assertThat(assets.findById(id).orElseThrow().getDeletedAt()).isNotNull();
            var loans = requests.findByAssetAndLatestStatus(id, terminal);
            assertThat(loans).hasSize(1);
            assertThat(history.findByRequisitionIdOrderByChangedAtAscIdAsc(loans.getFirst().getId())).hasSize(3);
        }
    }

    @Test void actualControllersEnforceRolesAndCsrf() throws Exception {
        for (String path : List.of("/api/categories", "/api/admin/assets"))
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/assets").with(user("borrower").roles("USER"))).andExpect(status().isForbidden());
        for (var request : List.of(post("/api/admin/categories"), put("/api/admin/categories/{id}", categoryId), delete("/api/admin/categories/{id}", categoryId),
                post("/api/admin/assets"), put("/api/admin/assets/1"), delete("/api/admin/assets/1"))) {
            mvc.perform(request.with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
            mvc.perform(request.with(user("admin").roles("ADMIN")).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
            mvc.perform(request.with(user("borrower").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        }
    }
}
