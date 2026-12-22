package com.sreeyasewu.assetlending;

import com.sreeyasewu.assetlending.account.*;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.category.*;
import com.sreeyasewu.assetlending.requisition.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import java.time.*;
import static org.assertj.core.api.Assertions.*;

/** Real service transactions across inventory, submission, decisions and business-day changes. */
@SpringBootTest
@ActiveProfiles("local")
@Import(CrossFeatureAcceptanceTests.TimeConfiguration.class)
class CrossFeatureAcceptanceTests {
    static final Instant START = Instant.parse("2026-12-21T18:00:00Z");
    static class MovingClock extends Clock {
        Instant now = START;
        public ZoneId getZone() { return ZoneId.of("Asia/Jakarta"); }
        public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        public Instant instant() { return now; }
    }
    @TestConfiguration static class TimeConfiguration {
        @Bean @Primary MovingClock acceptanceClock() { return new MovingClock(); }
    }
    @Autowired MovingClock clock;
    @Autowired JdbcTemplate jdbc;
    @Autowired CategoryService categories;
    @Autowired AssetService inventory;
    @Autowired UserRequisitionService user;
    @Autowired AdminRequisitionService admin;
    @Autowired UserAccountRepository users;
    @Autowired RoleRepository roles;
    @Autowired StatusHistoryRepository history;
    @Autowired jakarta.persistence.EntityManagerFactory entityManagerFactory;
    long owner, reviewer, category, asset;
    LocalDate today;

    @BeforeEach void setup() {
        clear();
        clock.now = START;
        today = LocalDate.now(clock);
        owner = users.saveAndFlush(new UserAccount("acceptance-user", "Test", "Account", "unused", roles.findByName(RoleName.USER).orElseThrow())).getId();
        reviewer = users.saveAndFlush(new UserAccount("acceptance-admin", "Test", "Account", "unused", roles.findByName(RoleName.ADMIN).orElseThrow())).getId();
        category = categories.create("Acceptance").id();
        asset = inventory.create(new AssetWrite("ACCEPTANCE", "Laptop", category, AvailabilityStatus.AVAILABLE)).id();
    }
    @AfterEach void clear() {
        jdbc.update("delete from asset_requisition_status_history");
        jdbc.update("delete from asset_requisitions");
        jdbc.update("delete from assets");
        jdbc.update("delete from categories");
        jdbc.update("delete from users where username in ('acceptance-user', 'acceptance-admin')");
    }
    RequisitionCreate request(int start, int end) {
        return new RequisitionCreate(asset, today.plusDays(start), today.plusDays(end), "Acceptance");
    }
    void conflict(String code, org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOf(com.sreeyasewu.assetlending.common.DomainException.class)
            .extracting(e -> ((com.sreeyasewu.assetlending.common.DomainException) e).code()).isEqualTo(code);
    }
    @Test void overdueAcrossMidnightBlocksFutureRequestsUntilActualReturn() {
        var loan = user.create(owner, request(0, 0));
        var waiting = user.create(owner, request(2, 2));
        admin.approve(reviewer, loan.id(), new DecisionRequest("Approved"));
        clock.now = START.plusSeconds(86400);
        assertThat(user.detail(owner, loan.id()).overdue()).isTrue();
        conflict("ASSET_OVERDUE", () -> user.create(owner, request(3, 3)));
        conflict("ASSET_OVERDUE", () -> admin.approve(reviewer, waiting.id(), new DecisionRequest("Approve")));
        admin.recordReturn(reviewer, loan.id(), null);
        assertThat(user.detail(owner, loan.id()).overdue()).isFalse();
        var sameDay = user.create(owner, request(1, 1));
        admin.approve(reviewer, sameDay.id(), new DecisionRequest("Available immediately after return"));
        admin.recordReturn(reviewer, sameDay.id(), null);
        admin.approve(reviewer, waiting.id(), new DecisionRequest("Now free"));
        assertThat(user.detail(owner, loan.id()).statusHistory()).extracting(RequisitionViewService.HistoryView::status)
            .containsExactly(RequisitionStatus.PENDING, RequisitionStatus.APPROVED, RequisitionStatus.RETURNED);
        assertThat(inventory.list(null, null, null, 0, 10).data().getFirst().availabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
    }
    @Test void reservationBlocksAllDatesFromJakartaMidnightUntilReturn() {
        var loan = user.create(owner, request(1, 1));
        admin.approve(reviewer, loan.id(), new DecisionRequest("Future reservation"));
        var waiting = user.create(owner, request(3, 3));
        var existing = user.create(owner, request(4, 4));
        admin.approve(reviewer, existing.id(), new DecisionRequest("Non-overlapping future reservation"));
        var midnight = today.plusDays(1).atStartOfDay(clock.getZone()).toInstant();
        clock.now = midnight.minusSeconds(1);
        assertThat(inventory.browse(null, null, today.plusDays(30), today.plusDays(30), 0, 10)
            .data().getFirst().borrowingAvailable()).isTrue();
        clock.now = midnight;
        var unavailable = inventory.browse(null, null, today.plusDays(30), today.plusDays(30), 0, 10).data().getFirst();
        assertThat(unavailable.borrowingAvailable()).isFalse();
        assertThat(unavailable.borrowingStatus()).isEqualTo(BorrowingStatus.BORROWED);
        conflict("ASSET_NOT_RETURNED", () -> user.create(owner, request(30, 30)));
        conflict("ASSET_NOT_RETURNED", () -> admin.approve(reviewer, waiting.id(), new DecisionRequest("Blocked")));
        assertThat(user.detail(owner, existing.id()).status()).isEqualTo(RequisitionStatus.APPROVED);
        admin.recordReturn(reviewer, loan.id(), null);
        assertThat(inventory.browse(null, null, today.plusDays(30), today.plusDays(30), 0, 10)
            .data().getFirst().borrowingAvailable()).isTrue();
        admin.approve(reviewer, waiting.id(), new DecisionRequest("Returned"));
        user.create(owner, request(1, 1));
        conflict("ASSET_DATE_CONFLICT", () -> user.create(owner, request(4, 4)));
    }
    @Test void futureReservationRejectionAndSoftDeletionKeepConsistentViews() {
        var rejected = user.create(owner, request(1, 2));
        admin.reject(reviewer, rejected.id(), new DecisionRequest("Declined"));
        var reserved = user.create(owner, request(1, 2));
        admin.approve(reviewer, reserved.id(), new DecisionRequest("Approved"));
        var browse = inventory.browse(null, category, today.plusDays(3), today.plusDays(3), 0, 10).data().getFirst();
        assertThat(browse.borrowingStatus()).isEqualTo(BorrowingStatus.RESERVED);
        assertThat(browse.borrowingAvailable()).isTrue();
        conflict("ASSET_DATE_CONFLICT", () -> user.create(owner, request(2, 3)));
        conflict("ASSET_HAS_ACTIVE_REQUISITIONS", () -> inventory.delete(asset));
        clock.now = START.plusSeconds(86400);
        admin.recordReturn(reviewer, reserved.id(), null);
        inventory.update(asset, new AssetWrite("ACCEPTANCE", "Laptop", category, AvailabilityStatus.UNAVAILABLE));
        inventory.delete(asset);
        assertThat(user.detail(owner, rejected.id()).statusHistory().getLast().notes()).isEqualTo("Declined");
        assertThat(admin.detail(reserved.id()).status()).isEqualTo(RequisitionStatus.RETURNED);
        categories.delete(category);
        assertThat(categories.list(null)).isEmpty();
        assertThat(admin.detail(reserved.id()).status()).isEqualTo(RequisitionStatus.RETURNED);
    }
    @Test void categoryCountsUseOneQueryAndAvailabilityOmitsCompletedLoansImmediately() {
        for (int i = 0; i < 12; i++) categories.create("Category " + i);
        var loan = user.create(owner, request(0, 0));
        admin.approve(reviewer, loan.id(), new DecisionRequest("Approved"));
        admin.recordReturn(reviewer, loan.id(), null);
        var stats = entityManagerFactory.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            var counts = categories.list(null);
            assertThat(counts).hasSize(13);
            assertThat(counts.stream().filter(c -> c.id() == category).findFirst().orElseThrow().activeAssetCount()).isEqualTo(1);
            assertThat(stats.getPrepareStatementCount()).isEqualTo(1);
        } finally { stats.setStatisticsEnabled(enabled); }
        assertThat(history.availabilityHistory(java.util.List.of(asset))).isEmpty();
        assertThat(inventory.list(null, null, null, 0, 10).data().getFirst().borrowingStatus()).isEqualTo(BorrowingStatus.AVAILABLE);
        var nextLoan = user.create(owner, request(0, 0));
        admin.approve(reviewer, nextLoan.id(), new DecisionRequest("Borrow again today"));
        assertThat(inventory.browse(null, null, null, null, 0, 10).data().getFirst().borrowingStatus()).isEqualTo(BorrowingStatus.BORROWED);
        admin.recordReturn(reviewer, nextLoan.id(), null);
        assertThat(inventory.browse(null, null, null, null, 0, 10).data().getFirst().borrowingStatus()).isEqualTo(BorrowingStatus.AVAILABLE);
        clock.now = START.plusSeconds(86400);
        assertThat(history.availabilityHistory(java.util.List.of(asset))).isEmpty();
        assertThat(inventory.browse(null, null, null, null, 0, 10).data().getFirst().borrowingAvailable()).isTrue();
        assertThat(user.detail(owner, loan.id()).statusHistory()).hasSize(3);
    }
}
