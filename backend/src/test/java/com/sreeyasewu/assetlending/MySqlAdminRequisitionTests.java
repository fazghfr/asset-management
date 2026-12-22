package com.sreeyasewu.assetlending;

import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.common.DomainException;
import com.sreeyasewu.assetlending.requisition.*;
import org.junit.jupiter.api.*;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@org.springframework.test.context.ActiveProfiles("mysql")
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named = "PHASE0_MYSQL_TEST", matches = "true")
@org.springframework.test.context.TestPropertySource(properties = "spring.datasource.url=${PHASE0_TEST_DB_URL}")
class MySqlAdminRequisitionTests extends AdminRequisitionTests {
    static final DecisionRequest DECISION = new DecisionRequest("Reviewed");

    // Each worker enters the real service proxy on its own thread/connection, with no
    // enclosing test transaction. The barrier coordinates starts and futures bound completion.
    List<String> race(Callable<?> first, Callable<?> second) throws Exception {
        var start = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var a = executor.submit(() -> outcome(start, first));
            var b = executor.submit(() -> outcome(start, second));
            try { return List.of(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS)); }
            finally { executor.shutdownNow(); }
        }
    }
    String outcome(CyclicBarrier start, Callable<?> work) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try { work.call(); return "OK"; }
        catch (DomainException e) { return e.code(); }
    }
    @Test void overlappingApprovalsHaveExactlyOneWinner() throws Exception {
        long a = loan(owner, 1, 3, RequisitionStatus.PENDING);
        long b = loan(other, 3, 5, RequisitionStatus.PENDING);
        assertThat(race(() -> service.approve(admin, a, DECISION), () -> service.approve(admin, b, DECISION)))
            .containsExactlyInAnyOrder("OK", "ASSET_DATE_CONFLICT");
        assertThat(requests.findByAssetAndLatestStatus(asset, RequisitionStatus.APPROVED)).hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from asset_requisition_status_history", Long.class)).isEqualTo(3);
    }
    @Test void adjacentNonOverlappingApprovalsBothCommitDespitePendingRequests() throws Exception {
        long a = loan(owner, 1, 2, RequisitionStatus.PENDING);
        long b = loan(other, 3, 4, RequisitionStatus.PENDING);
        loan(other, 1, 4, RequisitionStatus.PENDING);
        assertThat(race(() -> service.approve(admin, a, DECISION), () -> service.approve(admin, b, DECISION)))
            .containsExactly("OK", "OK");
        current(a, RequisitionStatus.APPROVED, 2);
        current(b, RequisitionStatus.APPROVED, 2);
    }
    @Test void racingApproveRejectCommitsOnlyOneDecision() throws Exception {
        long id = loan(owner, 0, 0, RequisitionStatus.PENDING);
        assertThat(race(() -> service.approve(admin, id, DECISION), () -> service.reject(admin, id, DECISION)))
            .containsExactlyInAnyOrder("OK", "INVALID_STATUS_TRANSITION");
        assertThat(history.findByRequisitionIdOrderByChangedAtAscIdAsc(id)).hasSize(2);
        assertThat(history.findFirstByRequisitionIdOrderByChangedAtDescIdDesc(id).orElseThrow().getStatus())
            .isIn(RequisitionStatus.APPROVED, RequisitionStatus.REJECTED);
    }
    @Test void racingReturnsCommitOneTimestampAndHistory() throws Exception {
        long id = loan(owner, 0, 0, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        assertThat(race(() -> service.recordReturn(admin, id, null), () -> service.recordReturn(admin, id, null)))
            .containsExactlyInAnyOrder("OK", "INVALID_STATUS_TRANSITION");
        current(id, RequisitionStatus.RETURNED, 3);
        assertThat(requests.findById(id).orElseThrow().getReturnedAt()).isEqualTo(NOW);
    }
    @Test void preLockReadDoesNotHideCompetingCommittedApproval() throws Exception {
        long a = loan(owner, 1, 3, RequisitionStatus.PENDING);
        long b = loan(other, 2, 4, RequisitionStatus.PENDING);
        var resolved = new CountDownLatch(1);
        var waiterConnection = new java.util.concurrent.atomic.AtomicLong();
        doAnswer(invocation -> {
            // Execute the scalar lookup on the contender's transaction-bound connection
            // so the latch observes a completed database read, rather than a scheduled call.
            var result = Optional.ofNullable(jdbc.queryForObject(
                "select asset_id from asset_requisitions where id = ?", Long.class, b));
            waiterConnection.set(jdbc.queryForObject("select connection_id()", Long.class));
            resolved.countDown();
            return result;
        }).when(requests).assetIdForRequest(b);
        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<String> waiter = tx.execute(ignored -> {
                assertThat(jdbc.queryForObject("select @@transaction_isolation", String.class)).isEqualTo("READ-COMMITTED");
                service.approve(admin, a, DECISION); // Lock and uncommitted history held by this transaction.
                var future = executor.submit(() -> {
                    try { service.approve(admin, b, DECISION); return "OK"; }
                    catch (DomainException e) { return e.code(); }
                });
                try { assertThat(resolved.await(5, TimeUnit.SECONDS)).isTrue(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                assertThat(waiterConnection.get()).isNotEqualTo(jdbc.queryForObject("select connection_id()", Long.class));
                // The contender resolved its FK before this transaction commits/relinquishes the lock.
                return future;
            });
            assertThat(waiter.get(15, TimeUnit.SECONDS)).isEqualTo("ASSET_DATE_CONFLICT");
        }
        current(a, RequisitionStatus.APPROVED, 2);
        current(b, RequisitionStatus.PENDING, 1);
    }
    @Test void committedActiveApprovalBlocksNonOverlappingApprovalAfterWaitingForLock() throws Exception {
        long active = loan(owner, 0, 1, RequisitionStatus.PENDING);
        long future = loan(other, 3, 4, RequisitionStatus.PENDING);
        var resolved = new CountDownLatch(1);
        doAnswer(invocation -> {
            var result = Optional.ofNullable(jdbc.queryForObject(
                "select asset_id from asset_requisitions where id = ?", Long.class, future));
            resolved.countDown();
            return result;
        }).when(requests).assetIdForRequest(future);
        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<String> waiter = tx.execute(ignored -> {
                service.approve(admin, active, DECISION);
                var work = executor.submit(() -> {
                    try { service.approve(admin, future, DECISION); return "OK"; }
                    catch (DomainException e) { return e.code(); }
                });
                try { assertThat(resolved.await(5, TimeUnit.SECONDS)).isTrue(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                return work;
            });
            assertThat(waiter.get(15, TimeUnit.SECONDS)).isEqualTo("ASSET_NOT_RETURNED");
        }
        current(active, RequisitionStatus.APPROVED, 2);
        current(future, RequisitionStatus.PENDING, 1);
    }
    @Test void returnAndSubmissionSerializeAndAllowRequestsAfterReturn() throws Exception {
        long active = loan(owner, 0, 1, RequisitionStatus.PENDING, RequisitionStatus.APPROVED);
        var body = new RequisitionCreate(asset, TODAY.plusDays(30), TODAY.plusDays(30), "After return");
        var result = race(() -> service.recordReturn(admin, active, null), () -> submissions.create(other, body));
        assertThat(result.getFirst()).isEqualTo("OK");
        assertThat(result.getLast()).isIn("OK", "ASSET_NOT_RETURNED");
        current(active, RequisitionStatus.RETURNED, 3);
        assertThat(requests.findByAssetAndLatestStatus(asset, RequisitionStatus.PENDING))
            .hasSize(result.getLast().equals("OK") ? 1 : 0);
        submissions.create(other, body);
    }
    @Test void approvalAndDisablingSerializeEligibility() throws Exception {
        long id = loan(owner, 1, 2, RequisitionStatus.PENDING);
        var a = assets.findById(asset).orElseThrow();
        var disabled = new AssetWrite(a.getCode(), a.getName(), a.getCategory().getId(), AvailabilityStatus.UNAVAILABLE);
        var result = race(() -> service.approve(admin, id, DECISION), () -> inventory.update(asset, disabled));
        assertThat(result).contains("OK");
        if (result.getFirst().equals("OK")) {
            assertThat(result.getLast()).isEqualTo("ASSET_HAS_ACTIVE_REQUISITIONS");
            current(id, RequisitionStatus.APPROVED, 2);
            assertThat(assets.findById(asset).orElseThrow().getAvailabilityStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);
        } else {
            assertThat(result.getFirst()).isEqualTo("ASSET_UNAVAILABLE");
            current(id, RequisitionStatus.PENDING, 1);
            assertThat(assets.findById(asset).orElseThrow().getAvailabilityStatus()).isEqualTo(AvailabilityStatus.UNAVAILABLE);
        }
    }
    @Test void approvalAndDeletionKeepActiveAsset() throws Exception {
        long id = loan(owner, 1, 2, RequisitionStatus.PENDING);
        assertThat(race(() -> service.approve(admin, id, DECISION), () -> { inventory.delete(asset); return null; }))
            .containsExactly("OK", "ASSET_HAS_ACTIVE_REQUISITIONS");
        current(id, RequisitionStatus.APPROVED, 2);
        assertThat(assets.findById(asset).orElseThrow().getDeletedAt()).isNull();
    }
    @Test void submissionAndDeletionCannotCommitPendingOnDeletedAsset() throws Exception {
        var body = new RequisitionCreate(asset, TODAY, TODAY, "Presentation");
        var result = race(() -> submissions.create(owner, body), () -> { inventory.delete(asset); return null; });
        if (result.getFirst().equals("OK")) {
            assertThat(result.getLast()).isEqualTo("ASSET_HAS_ACTIVE_REQUISITIONS");
            assertThat(assets.findById(asset).orElseThrow().getDeletedAt()).isNull();
            assertThat(requests.findByAssetAndLatestStatus(asset, RequisitionStatus.PENDING)).hasSize(1);
        } else {
            assertThat(result).containsExactly("NOT_FOUND", "OK");
            assertThat(assets.findById(asset).orElseThrow().getDeletedAt()).isNotNull();
            assertThat(requests.count()).isZero();
        }
    }
    @Test void lockTimeoutUsesStandardConflictEnvelopeAndRollsBack() throws Exception {
        long id = loan(owner, 0, 0, RequisitionStatus.PENDING);
        try (var executor = Executors.newSingleThreadExecutor()) {
            tx.executeWithoutResult(ignored -> {
                assets.lockById(asset).orElseThrow();
                var waiter = executor.submit(() -> action(id, "approve", notes("ok"))
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isConflict())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.errorCode").value("CONCURRENT_MODIFICATION")));
                try { waiter.get(12, TimeUnit.SECONDS); }
                catch (Exception e) { throw new IllegalStateException(e); }
            });
        }
        current(id, RequisitionStatus.PENDING, 1);
    }
}
