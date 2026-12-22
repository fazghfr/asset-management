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
@Import(AdminRequisitionTests.TimeConfiguration.class)
class AdminRequisitionTests {
    static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    static final Instant NOW = Instant.parse("2026-12-21T18:00:00Z");
    @TestConfiguration static class TimeConfiguration {
        @Bean @Primary Clock fixedClock() { return Clock.fixed(NOW, ZoneId.of("Asia/Jakarta")); }
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired AssetRepository assets;
    @Autowired CategoryRepository categories;
    @MockitoSpyBean AssetRequisitionRepository requests;
    @MockitoSpyBean StatusHistoryRepository history;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired TransactionTemplate tx;
    @Autowired AdminRequisitionService service;
    @Autowired UserRequisitionService submissions;
    @Autowired AssetService inventory;
    @Autowired jakarta.persistence.EntityManagerFactory entityManagerFactory;
    long owner, other, admin, asset;

    @BeforeEach void setup() {
        clear();
        var role = roles.findByName(RoleName.USER).orElseThrow();
        owner = users.saveAndFlush(new UserAccount("lifecycle-owner", "Test", "Account", "unused", role)).getId();
        other = users.saveAndFlush(new UserAccount("lifecycle-other", "Test", "Account", "unused", role)).getId();
        admin = users.saveAndFlush(new UserAccount("lifecycle-admin", "Test", "Account", "unused", roles.findByName(RoleName.ADMIN).orElseThrow())).getId();
        var category = categories.saveAndFlush(new Category("Lifecycle laptop"));
        asset = assets.saveAndFlush(new Asset("LIFECYCLE", "ThinkPad", category, AvailabilityStatus.AVAILABLE, null)).getId();
    }
    @AfterEach void clear() {
        jdbc.update("delete from asset_requisition_status_history");
        jdbc.update("delete from asset_requisitions");
        jdbc.update("delete from assets");
        jdbc.update("delete from categories");
        jdbc.update("delete from users where username in ('lifecycle-owner', 'lifecycle-other', 'lifecycle-admin')");
    }
    long loan(long user, int start, int end, RequisitionStatus... states) {
        return tx.execute(ignored -> {
            var actor = users.findById(user).orElseThrow();
            var r = requests.saveAndFlush(new AssetRequisition(NOW, TODAY.plusDays(start), TODAY.plusDays(end), null,
                "Fixture", assets.findById(asset).orElseThrow(), actor));
            for (var state : states) history.save(new StatusHistory(r, state, NOW, actor, null));
            return r.getId();
        });
    }
    AccountPrincipal principal(long id, RoleName role) { return new AccountPrincipal(new Account(id, "fixture@example.com", "Test", "Account", role), "unused"); }
    ResultActions asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(principal(admin, RoleName.ADMIN))).with(csrf()));
    }
    ResultActions action(long id, String action, String body) throws Exception {
        var request = post("/api/admin/requisitions/{id}/{action}", id, action);
        if (body != null) request.contentType("application/json").content(body);
        return asAdmin(request);
    }
    String notes(String value) throws Exception { return json.writeValueAsString(Map.of("notes", value)); }
    void current(long id, RequisitionStatus status, int count) {
        assertThat(history.findFirstByRequisitionIdOrderByChangedAtDescIdDesc(id).orElseThrow().getStatus()).isEqualTo(status);
        assertThat(history.findByRequisitionIdOrderByChangedAtAscIdAsc(id)).hasSize(count);
    }
    @Test void fullLifecycleDerivesActorTimeAndPreservesOperationalState() throws Exception {
        long id = loan(owner, 0, 1, RequisitionStatus.PENDING);
        action(id, "approve", notes(" Approved ")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("APPROVED"))
            .andExpect(jsonPath("$.data.statusHistory.length()").value(2))
            .andExpect(jsonPath("$.data.statusHistory[1].changedBy.id").value(admin))
            .andExpect(jsonPath("$.data.statusHistory[1].notes").value("Approved"))
            .andExpect(jsonPath("$.data.statusHistory[1].changedAt").value("2026-12-22T01:00:00+07:00"));
        action(id, "return", null).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("RETURNED"))
            .andExpect(jsonPath("$.data.returnedAt").value("2026-12-22T01:00:00+07:00"))
            .andExpect(jsonPath("$.data.statusHistory.length()").value(3))
            .andExpect(jsonPath("$.data.statusHistory[2].changedBy.id").value(admin))
            .andExpect(jsonPath("$.data.statusHistory[2].notes").isEmpty());
        assertThat(assets.findById(asset).orElseThrow().getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        asAdmin(get("/api/admin/assets")).andExpect(jsonPath("$.data[0].borrowingStatus").value("AVAILABLE"))
            .andExpect(jsonPath("$.data[0].borrowingAvailable").value(true));
        long sameDay = loan(other, 0, 0, RequisitionStatus.PENDING);
        action(sameDay, "approve", notes("ok")).andExpect(status().isOk());
        asAdmin(get("/api/admin/assets")).andExpect(jsonPath("$.data[0].borrowingStatus").value("BORROWED"));
        long tomorrow = loan(other, 1, 1, RequisitionStatus.PENDING);
        action(tomorrow, "approve", notes("ok")).andExpect(status().isConflict())
            .andExpect(jsonPath("$.errorCode").value("ASSET_NOT_RETURNED"));
        current(tomorrow, RequisitionStatus.PENDING, 1);
        action(sameDay, "return", null).andExpect(status().isOk());
        action(tomorrow, "approve", notes("ok")).andExpect(status().isOk());
    }
    @Test void adminSearchPaginationAndHistoryIncludeAllRequestersAndDeletedAssets() throws Exception {
        long first = loan(owner, 0, 0, RequisitionStatus.PENDING, RequisitionStatus.REJECTED);
        long second = loan(other, 1, 1, RequisitionStatus.PENDING);
        asAdmin(get("/api/admin/requisitions").param("size", "1"))
            .andExpect(jsonPath("$.pagination.totalElements").value(2)).andExpect(jsonPath("$.data[0].id").value(second))
            .andExpect(jsonPath("$.data[0].statusHistory").doesNotExist());
        asAdmin(get("/api/admin/requisitions").param("size", "1").param("page", "1")).andExpect(jsonPath("$.data[0].id").value(first));
        for (String search : List.of("OWNER", "think", "lifecycle", "test account"))
            asAdmin(get("/api/admin/requisitions").param("search", search).param("status", "REJECTED"))
                .andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(first));
        asAdmin(get("/api/admin/requisitions").param("search", "%")).andExpect(jsonPath("$.data").isEmpty());
        tx.executeWithoutResult(ignored -> assets.findById(asset).orElseThrow().softDelete(NOW));
        asAdmin(get("/api/admin/requisitions/{id}", first)).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.statusHistory[0].status").value("PENDING"))
            .andExpect(jsonPath("$.data.statusHistory[1].status").value("REJECTED"))
            .andExpect(jsonPath("$.data.requestedBy.name").value("Test Account"))
            .andExpect(jsonPath("$.data.requestedBy.passwordHash").doesNotExist());
    }
    @Test void everyInvalidStateActionFailsWithoutAdditionalHistory() throws Exception {
        for (RequisitionStatus state : RequisitionStatus.values()) {
            long id = loan(owner, 0, 0, state);
            for (String action : List.of("approve", "reject", "return")) {
                boolean allowed = state == RequisitionStatus.PENDING && !action.equals("return")
                    || state == RequisitionStatus.APPROVED && action.equals("return");
                if (!allowed) action(id, action, notes("ok")).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_STATUS_TRANSITION"));
            }
            current(id, state, 1);
        }
        long rejected = loan(owner, 0, 0, RequisitionStatus.PENDING);
        action(rejected, "reject", notes(" Declined ")).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("REJECTED"))
            .andExpect(jsonPath("$.data.statusHistory[1].notes").value("Declined"));
        action(rejected, "reject", notes("again")).andExpect(status().isConflict());
        current(rejected, RequisitionStatus.REJECTED, 2);
    }
    @Test void notesBodyIdsAndQueryValidation() throws Exception {
        long id = loan(owner, 0, 0, RequisitionStatus.PENDING);
        for (String action : List.of("approve", "reject")) {
            for (String body : Arrays.asList(null, "null", "{}", "{", notes("  "), notes("x".repeat(2001))))
                action(id, action, body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        }
        action(id, "return", notes("x".repeat(2001))).andExpect(status().isBadRequest());
        for (String path : List.of("/api/admin/requisitions/0", "/api/admin/requisitions/bad", "/api/admin/requisitions?status=BAD",
                "/api/admin/requisitions?page=-1", "/api/admin/requisitions?size=101"))
            asAdmin(get(path)).andExpect(status().isBadRequest());
        asAdmin(get("/api/admin/requisitions/{id}", Long.MAX_VALUE)).andExpect(status().isNotFound());
        for (String action : List.of("approve", "reject", "return")) {
            action(Long.MAX_VALUE, action, notes("ok")).andExpect(status().isNotFound());
            action(0, action, notes("ok")).andExpect(status().isBadRequest());
        }
    }
    @Test void returnDateBoundaryLateReturnAndOptionalNotes() throws Exception {
        long future = loan(owner, 1, 2, RequisitionStatus.APPROVED);
        action(future, "return", null).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("INVALID_STATUS_TRANSITION"));
        assertThat(requests.findById(future).orElseThrow().getReturnedAt()).isNull();
        for (String body : List.of("{}", notes("  "), notes(" Received "))) {
            long id = loan(owner, -3, -1, RequisitionStatus.APPROVED);
            action(id, "return", body).andExpect(status().isOk()).andExpect(jsonPath("$.data.overdue").value(false));
            assertThat(history.findFirstByRequisitionIdOrderByChangedAtDescIdDesc(id).orElseThrow().getNotes())
                .isEqualTo(body.contains("Received") ? "Received" : null);
            current(id, RequisitionStatus.RETURNED, 2);
        }
        long past = loan(owner, -1, 1, RequisitionStatus.PENDING);
        action(past, "approve", notes("ok")).andExpect(status().isBadRequest());
    }
    @Test void approvalRechecksEligibilityOverdueAndInclusiveConflicts() throws Exception {
        long pending = loan(owner, 1, 3, RequisitionStatus.PENDING);
        loan(other, 3, 4, RequisitionStatus.APPROVED);
        action(pending, "approve", notes("ok")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_DATE_CONFLICT"));
        loan(other, -3, -1, RequisitionStatus.APPROVED);
        action(pending, "approve", notes("ok")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_OVERDUE"));
        tx.executeWithoutResult(ignored -> { var a = assets.findById(asset).orElseThrow(); a.update(a.getCode(), a.getName(), a.getCategory(), AvailabilityStatus.UNAVAILABLE); });
        action(pending, "approve", notes("ok")).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("ASSET_UNAVAILABLE"));
        tx.executeWithoutResult(ignored -> assets.findById(asset).orElseThrow().softDelete(NOW));
        action(pending, "approve", notes("ok")).andExpect(status().isNotFound());
        current(pending, RequisitionStatus.PENDING, 1);
    }
    @Test void historyFailureRollsBackDecisionsAndReturnTimestamp() throws Exception {
        long pending = loan(owner, 0, 0, RequisitionStatus.PENDING);
        long approved = loan(other, 0, 0, RequisitionStatus.APPROVED);
        doThrow(new org.springframework.dao.DataIntegrityViolationException("forced failure")).when(history).save(any(StatusHistory.class));
        action(pending, "reject", notes("ok")).andExpect(status().isConflict());
        action(approved, "return", null).andExpect(status().isConflict());
        current(pending, RequisitionStatus.PENDING, 1);
        current(approved, RequisitionStatus.APPROVED, 1);
        assertThat(requests.findById(approved).orElseThrow().getReturnedAt()).isNull();
    }
    @Test void failedApprovalHistoryLeavesPendingAndDatesUnreserved() throws Exception {
        long pending = loan(owner, 0, 0, RequisitionStatus.PENDING);
        doThrow(new org.springframework.dao.DataIntegrityViolationException("forced failure")).when(history).save(any(StatusHistory.class));
        action(pending, "approve", notes("ok")).andExpect(status().isConflict());
        current(pending, RequisitionStatus.PENDING, 1);
        asAdmin(get("/api/admin/assets")).andExpect(jsonPath("$.data[0].borrowingAvailable").value(true));
    }
    @Test void actualAdminRoutesEnforceRolesSessionsAndCsrf() throws Exception {
        for (String path : List.of("/api/admin/requisitions", "/api/admin/requisitions/1")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).with(user(principal(owner, RoleName.USER)))).andExpect(status().isForbidden());
        }
        for (String action : List.of("approve", "reject", "return")) {
            var path = "/api/admin/requisitions/1/" + action;
            mvc.perform(post(path).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post(path).with(user(principal(owner, RoleName.USER))).with(csrf())).andExpect(status().isForbidden());
            mvc.perform(post(path).with(user(principal(admin, RoleName.ADMIN)))).andExpect(status().isForbidden());
            mvc.perform(post(path).with(user(principal(admin, RoleName.ADMIN))).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        }
    }
    @Test void adminListQueriesStayBounded() throws Exception {
        for (int i = 0; i < 12; i++) loan(i % 2 == 0 ? owner : other, 1, 2, RequisitionStatus.PENDING);
        var statistics = entityManagerFactory.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        boolean enabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            asAdmin(get("/api/admin/requisitions").param("status", "PENDING"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(10));
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
        } finally { statistics.setStatisticsEnabled(enabled); }
    }
}
