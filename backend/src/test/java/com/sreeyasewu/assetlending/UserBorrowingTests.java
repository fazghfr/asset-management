package com.sreeyasewu.assetlending;

import com.sreeyasewu.assetlending.account.*;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.auth.*;
import com.sreeyasewu.assetlending.category.*;
import com.sreeyasewu.assetlending.requisition.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Import(UserBorrowingTests.TimeConfiguration.class)
class UserBorrowingTests {
    static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    // 01:00 Jakarta, still the previous UTC date.
    static final Instant NOW = Instant.parse("2026-12-21T18:00:00Z");
    @TestConfiguration static class TimeConfiguration {
        @Bean @Primary Clock fixedClock() { return Clock.fixed(NOW, ZoneId.of("Asia/Jakarta")); }
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired AssetRepository assets;
    @Autowired CategoryRepository categories;
    @Autowired AssetRequisitionRepository requests;
    @MockitoSpyBean StatusHistoryRepository history;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired TransactionTemplate tx;
    @Autowired jakarta.persistence.EntityManagerFactory entityManagerFactory;
    long owner, other, category, asset;

    @BeforeEach void setup() {
        clear();
        var role = roles.findByName(RoleName.USER).orElseThrow();
        owner = users.saveAndFlush(new UserAccount("borrowing-owner", "Test", "Account", "unused", role)).getId();
        other = users.saveAndFlush(new UserAccount("borrowing-other", "Test", "Account", "unused", role)).getId();
        category = categories.saveAndFlush(new Category("Laptop")).getId();
        asset = asset("LPT001", AvailabilityStatus.AVAILABLE, false);
    }
    @AfterEach void clear() {
        jdbc.update("delete from asset_requisition_status_history");
        jdbc.update("delete from asset_requisitions");
        jdbc.update("delete from assets");
        jdbc.update("delete from categories");
        jdbc.update("delete from users where username in ('borrowing-owner', 'borrowing-other')");
    }
    long asset(String code, AvailabilityStatus status, boolean deleted) {
        return assets.saveAndFlush(new Asset(code, "ThinkPad", categories.findById(category).orElseThrow(), status, deleted ? NOW : null)).getId();
    }
    AccountPrincipal principal(long id) { return new AccountPrincipal(new Account(id, "fixture@example.com", "Test", "Account", RoleName.USER), "unused"); }
    ResultActions as(long id, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(principal(id))).with(csrf()));
    }
    ResultActions getAsUser(MockHttpServletRequestBuilder request) throws Exception { return as(owner, request); }
    Map<String, Object> body(long id, int start, int end) {
        return new HashMap<>(Map.of("assetId", id, "borrowDate", TODAY.plusDays(start).toString(),
            "returnDueDate", TODAY.plusDays(end).toString(), "necessityRemarks", " Team presentation "));
    }
    ResultActions submit(Map<String, Object> body) throws Exception {
        return getAsUser(post("/api/requisitions").contentType("application/json").content(json.writeValueAsString(body)));
    }
    long loan(long id, long actorId, int start, int end, Instant returned, RequisitionStatus... states) {
        return tx.execute(ignored -> {
            var actor = users.findById(actorId).orElseThrow();
            var r = requests.saveAndFlush(new AssetRequisition(NOW, TODAY.plusDays(start), TODAY.plusDays(end), returned,
                "Fixture", assets.findById(id).orElseThrow(), actor));
            for (var state : states) history.save(new StatusHistory(r, state, NOW, actor, "Fixture"));
            return r.getId();
        });
    }
    @Test void browseKeepsReservationsAndCombinesFiltersWithStablePages() throws Exception {
        loan(asset, owner, 1, 3, null, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        asset("DISABLED", AvailabilityStatus.UNAVAILABLE, false);
        asset("DELETED", AvailabilityStatus.AVAILABLE, true);
        long next = asset("LPT002", AvailabilityStatus.AVAILABLE, false);
        getAsUser(get("/api/assets").param("search", "lPt").param("categoryId", "" + category).param("size", "1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.pagination.totalElements").value(2))
            .andExpect(jsonPath("$.data[0].id").value(asset)).andExpect(jsonPath("$.data[0].borrowingStatus").value("RESERVED"))
            .andExpect(jsonPath("$.data[0].borrowingAvailable").value(true));
        getAsUser(get("/api/assets").param("size", "1").param("page", "1"))
            .andExpect(jsonPath("$.data[0].id").value(next));
        getAsUser(get("/api/assets").param("search", "001").param("borrowDate", TODAY.plusDays(3).toString())
            .param("returnDueDate", TODAY.plusDays(4).toString()))
            .andExpect(jsonPath("$.data[0].borrowingAvailable").value(false)).andExpect(jsonPath("$.data[0].borrowingStatus").value("CONFLICT"));
        getAsUser(get("/api/assets").param("search", "001").param("borrowDate", TODAY.plusDays(4).toString())
            .param("returnDueDate", TODAY.plusDays(4).toString()))
            .andExpect(jsonPath("$.data[0].borrowingAvailable").value(true)).andExpect(jsonPath("$.data[0].borrowingStatus").value("RESERVED"));
        getAsUser(get("/api/assets").param("search", "%")).andExpect(jsonPath("$.data").isEmpty());
        getAsUser(get("/api/assets").param("page", "99")).andExpect(jsonPath("$.data").isEmpty());
    }
    @Test void submissionDerivesIdentityTimeAndInitialHistoryAndPendingDoesNotReserve() throws Exception {
        var input = body(asset, 0, 0);
        input.put("requestedBy", Map.of("id", other)); input.put("status", "APPROVED");
        input.put("requestedAt", "2000-01-01T00:00:00Z"); input.put("statusHistory", List.of());
        submit(input).andExpect(status().isCreated()).andExpect(jsonPath("$.data.requestedBy.id").value(owner))
            .andExpect(jsonPath("$.data.status").value("PENDING")).andExpect(jsonPath("$.data.necessityRemarks").value("Team presentation"))
            .andExpect(jsonPath("$.data.requestedAt").value("2026-12-22T01:00:00+07:00"))
            .andExpect(jsonPath("$.data.returnedAt").isEmpty()).andExpect(jsonPath("$.data.overdue").value(false))
            .andExpect(jsonPath("$.data.statusHistory.length()").value(1))
            .andExpect(jsonPath("$.data.statusHistory[0].changedBy.id").value(owner))
            .andExpect(jsonPath("$.data.statusHistory[0].status").value("PENDING"))
            .andExpect(jsonPath("$.data.requestedBy.passwordHash").doesNotExist());
        submit(body(asset, 0, 0)).andExpect(status().isCreated());
        assertThat(requests.count()).isEqualTo(2);
    }
    @Test void inclusiveConflictAndAdjacentDayAndSameDay() throws Exception {
        loan(asset, owner, 1, 3, null, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        for (int[] range : List.of(new int[]{0, 1}, new int[]{3, 4}, new int[]{2, 2}))
            submit(body(asset, range[0], range[1])).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_DATE_CONFLICT"));
        submit(body(asset, 4, 4)).andExpect(status().isCreated());
        submit(body(asset, 0, 0)).andExpect(status().isCreated());
    }
    @Test void activeLoanBlocksBothUsersForEveryPeriodWithoutCreatingRequests() throws Exception {
        loan(asset, owner, 0, 1, null, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        for (long actor : List.of(owner, other)) {
            for (int start : List.of(0, 1, 2, 30)) {
                as(actor, post("/api/requisitions").contentType("application/json")
                    .content(json.writeValueAsString(body(asset, start, start))))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_NOT_RETURNED"));
            }
            as(actor, get("/api/assets").param("borrowDate", TODAY.plusDays(30).toString())
                .param("returnDueDate", TODAY.plusDays(31).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].borrowingStatus").value("BORROWED"))
                .andExpect(jsonPath("$.data[0].borrowingAvailable").value(false));
        }
        assertThat(requests.count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from asset_requisition_status_history", Long.class)).isEqualTo(2);
    }
    @Test void latestRejectedAndReturnedReleaseReservationsIncludingActualReturnDay() throws Exception {
        loan(asset, owner, 0, 5, null, RequisitionStatus.PENDING, RequisitionStatus.REJECTED);
        loan(asset, owner, -2, 5, NOW.minusSeconds(86400), RequisitionStatus.APPROVED, RequisitionStatus.RETURNED);
        submit(body(asset, 0, 0)).andExpect(status().isCreated());
        loan(asset, owner, -2, 5, NOW, RequisitionStatus.APPROVED, RequisitionStatus.RETURNED);
        getAsUser(get("/api/assets")).andExpect(jsonPath("$.data[0].borrowingStatus").value("AVAILABLE"))
            .andExpect(jsonPath("$.data[0].borrowingAvailable").value(true));
        submit(body(asset, 0, 0)).andExpect(status().isCreated());
        submit(body(asset, 1, 1)).andExpect(status().isCreated());
    }
    @Test void deterministicOperationalOverdueConflictAndMissingPrecedence() throws Exception {
        long overdue = loan(asset, owner, -4, -1, null, RequisitionStatus.APPROVED);
        loan(asset, owner, 2, 4, null, RequisitionStatus.APPROVED);
        submit(body(asset, 3, 3)).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_OVERDUE"));
        getAsUser(get("/api/requisitions/me/{id}", overdue)).andExpect(jsonPath("$.data.overdue").value(true));
        getAsUser(get("/api/assets")).andExpect(jsonPath("$.data[0].borrowingStatus").value("OVERDUE"));
        tx.executeWithoutResult(ignored -> { var a = assets.findById(asset).orElseThrow(); a.update(a.getCode(), a.getName(), a.getCategory(), AvailabilityStatus.UNAVAILABLE); });
        submit(body(asset, 3, 3)).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_UNAVAILABLE"));
        tx.executeWithoutResult(ignored -> assets.findById(asset).orElseThrow().softDelete(NOW));
        submit(body(asset, 3, 3)).andExpect(status().isNotFound());
        submit(body(Long.MAX_VALUE, 3, 3)).andExpect(status().isNotFound());
    }
    @Test void ownerPredicatesLatestStatusTieBreakAndDeletedAssetHistory() throws Exception {
        long first = loan(asset, owner, 0, 1, null, RequisitionStatus.PENDING, RequisitionStatus.REJECTED);
        long second = loan(asset, owner, 0, 1, null, RequisitionStatus.PENDING);
        long foreign = loan(asset, other, 0, 1, null, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        getAsUser(get("/api/requisitions/me/{id}", foreign)).andExpect(status().isNotFound());
        as(other, get("/api/requisitions/me/{id}", first)).andExpect(status().isNotFound());
        getAsUser(get("/api/requisitions/me").param("size", "1"))
            .andExpect(jsonPath("$.pagination.totalElements").value(2)).andExpect(jsonPath("$.data[0].id").value(second))
            .andExpect(jsonPath("$.data[0].statusHistory").doesNotExist());
        getAsUser(get("/api/requisitions/me").param("search", "pAd").param("status", "REJECTED"))
            .andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(first));
        getAsUser(get("/api/requisitions/me").param("status", "APPROVED")).andExpect(jsonPath("$.data").isEmpty());
        tx.executeWithoutResult(ignored -> assets.findById(asset).orElseThrow().softDelete(NOW));
        getAsUser(get("/api/requisitions/me/{id}", first)).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.asset.code").value("LPT001")).andExpect(jsonPath("$.data.status").value("REJECTED"))
            .andExpect(jsonPath("$.data.statusHistory[0].status").value("PENDING"))
            .andExpect(jsonPath("$.data.statusHistory[1].status").value("REJECTED"));
    }
    @Test void failedHistoryInsertRollsBackRequisition() throws Exception {
        doThrow(new org.springframework.dao.DataIntegrityViolationException("forced history failure")).when(history).save(any(StatusHistory.class));
        submit(body(asset, 0, 0)).andExpect(status().isConflict());
        assertThat(requests.count()).isZero();
        assertThat(jdbc.queryForObject("select count(*) from asset_requisition_status_history", Long.class)).isZero();
    }
    @Test void validatesBodiesDatesQueriesAndIds() throws Exception {
        for (String field : body(asset, 0, 1).keySet()) {
            var input = body(asset, 0, 1); input.remove(field);
            submit(input).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        }
        for (var invalid : List.of(body(0, 0, 1), body(asset, -1, 1), body(asset, 1, 0)))
            submit(invalid).andExpect(status().isBadRequest());
        for (String purpose : List.of("  ", "x".repeat(2001))) {
            var input = body(asset, 0, 0); input.put("necessityRemarks", purpose); submit(input).andExpect(status().isBadRequest());
        }
        for (String raw : List.of("null", "{", "{}", "{\"assetId\":\"bad\"}"))
            getAsUser(post("/api/requisitions").contentType("application/json").content(raw)).andExpect(status().isBadRequest());
        for (String field : List.of("borrowDate", "returnDueDate"))
            getAsUser(get("/api/assets").param(field, TODAY.toString())).andExpect(status().isBadRequest());
        getAsUser(get("/api/assets").param("borrowDate", TODAY.plusDays(1).toString()).param("returnDueDate", TODAY.toString())).andExpect(status().isBadRequest());
        for (String path : List.of("/api/assets?page=-1", "/api/assets?size=101", "/api/assets?categoryId=0", "/api/assets?borrowDate=bad",
                "/api/requisitions/me?status=UNKNOWN", "/api/requisitions/me?size=0", "/api/requisitions/me/0", "/api/requisitions/me/bad"))
            getAsUser(get(path)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
    @Test void actualRoutesEnforceSessionRoleAndCsrf() throws Exception {
        for (String path : List.of("/api/assets", "/api/requisitions/me", "/api/requisitions/me/1")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        }
        var payload = json.writeValueAsString(body(asset, 0, 0));
        mvc.perform(post("/api/requisitions").with(user(principal(owner))).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post("/api/requisitions").with(user(principal(owner))).with(csrf().useInvalidToken()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post("/api/requisitions").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(payload)).andExpect(status().isForbidden());
    }
    @Test void listQueriesStayBoundedAcrossFullPages() throws Exception {
        for (int i = 0; i < 12; i++) {
            long id = i == 0 ? asset : asset("BATCH-" + i, AvailabilityStatus.AVAILABLE, false);
            loan(id, owner, 1, 3, null, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        }
        var statistics = entityManagerFactory.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        boolean enabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            getAsUser(get("/api/assets")).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(10));
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
            statistics.clear();
            getAsUser(get("/api/requisitions/me").param("status", "APPROVED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(10));
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
        } finally {
            statistics.setStatisticsEnabled(enabled);
        }
    }
}
