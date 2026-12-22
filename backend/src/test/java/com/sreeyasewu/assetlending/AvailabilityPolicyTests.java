package com.sreeyasewu.assetlending;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.category.Category;
import com.sreeyasewu.assetlending.requisition.*;
import com.sreeyasewu.assetlending.common.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class AvailabilityPolicyTests {
    final LocalDate today = LocalDate.of(2026,12,22);
    final ZoneId zone = ZoneId.of("Asia/Jakarta");
    final AvailabilityPolicy policy = new AvailabilityPolicy();
    final Asset asset = new Asset("A", "Laptop", new Category("Laptop"), AvailabilityStatus.AVAILABLE, null);
    AvailabilityPolicy.Loan loan(RequisitionStatus state, int start, int end, Instant returned) {
        return new AvailabilityPolicy.Loan(1L, state, today.plusDays(start), today.plusDays(end), returned);
    }
    @Test void inclusiveRangesConflictAtBoundaryButNotFollowingDay() {
        var loans = List.of(loan(RequisitionStatus.APPROVED,1,3,null));
        assertThat(policy.evaluate(asset,loans,new DateRange(today.plusDays(3),today.plusDays(4)),today,zone).borrowingAvailable()).isFalse();
        assertThat(policy.evaluate(asset,loans,new DateRange(today.plusDays(4),today.plusDays(5)),today,zone).borrowingAvailable()).isTrue();
        assertThat(policy.evaluate(asset,loans,null,today,zone)).isEqualTo(new AvailabilityPolicy.Result(true,BorrowingStatus.RESERVED));
    }
    @Test void pendingAndRejectedDoNotReserveAndReturnedReleasesScheduledFuture() {
        var loans = List.of(loan(RequisitionStatus.PENDING,0,3,null),loan(RequisitionStatus.REJECTED,0,3,null),loan(RequisitionStatus.RETURNED,-2,3,today.minusDays(1).atStartOfDay(zone).toInstant()));
        assertThat(policy.evaluate(asset,loans,null,today,zone).borrowingAvailable()).isTrue();
    }
    @Test void actualReturnImmediatelyReleasesTodayAndScheduledFuture() {
        var loans = List.of(loan(RequisitionStatus.RETURNED,-2,3,Instant.parse("2026-12-21T18:00:00Z")));
        assertThat(policy.evaluate(asset,loans,null,today,zone)).isEqualTo(new AvailabilityPolicy.Result(true,BorrowingStatus.AVAILABLE));
        assertThat(policy.evaluate(asset,loans,new DateRange(today,today.plusDays(3)),today,zone)).isEqualTo(new AvailabilityPolicy.Result(true,BorrowingStatus.AVAILABLE));
        assertThat(policy.evaluate(asset,loans,new DateRange(today.plusDays(1),today.plusDays(1)),today,zone).borrowingAvailable()).isTrue();
        var withOtherLoan = List.of(loans.getFirst(), loan(RequisitionStatus.APPROVED,0,1,null));
        assertThat(policy.evaluate(asset,withOtherLoan,null,today,zone)).isEqualTo(new AvailabilityPolicy.Result(false,BorrowingStatus.BORROWED));
        assertThat(policy.evaluate(asset,withOtherLoan,new DateRange(today,today),today,zone)).isEqualTo(new AvailabilityPolicy.Result(false,BorrowingStatus.BORROWED));
    }
    @Test void unresolvedOverdueBlocksEvenDistantFuture() {
        var loans = List.of(loan(RequisitionStatus.APPROVED,-3,-1,null));
        assertThat(policy.evaluate(asset,loans,new DateRange(today.plusDays(30),today.plusDays(31)),today,zone)).isEqualTo(new AvailabilityPolicy.Result(false,BorrowingStatus.OVERDUE));
    }
    @Test void nonOperationalAndDeletedAssetsAreUnavailable() {
        asset.softDelete(Instant.now());
        assertThat(policy.evaluate(asset,List.of(),null,today,zone).borrowingStatus()).isEqualTo(BorrowingStatus.UNAVAILABLE);
        var disabled = new Asset("B","Projector",new Category("Projector"),AvailabilityStatus.UNAVAILABLE,null);
        assertThat(policy.evaluate(disabled,List.of(),null,today,zone).borrowingAvailable()).isFalse();
    }
    @Test void currentLoanBlocksEveryPeriodUntilRecordedReturn() {
        var loans = List.of(loan(RequisitionStatus.APPROVED,0,1,null));
        assertThat(policy.evaluate(asset,loans,null,today,zone)).isEqualTo(new AvailabilityPolicy.Result(false,BorrowingStatus.BORROWED));
        for (int start : List.of(0, 1, 2, 30))
            assertThat(policy.evaluate(asset,loans,new DateRange(today.plusDays(start),today.plusDays(start + 1)),today,zone))
                .isEqualTo(new AvailabilityPolicy.Result(false,BorrowingStatus.BORROWED));
    }
    @Test void clockAndDateValidationUseBusinessDate() {
        var time = new BusinessTime(Clock.fixed(Instant.parse("2026-12-21T18:00:00Z"),zone));
        assertThat(time.today()).isEqualTo(today);
        assertThat(time.timestamp(time.now()).getOffset()).isEqualTo(ZoneOffset.ofHours(7));
        assertThatThrownBy(() -> new DateRange(today,today.minusDays(1))).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new DateRange(today.minusDays(1),today).requireNotPast(today)).isInstanceOf(DomainException.class);
        assertThat(QueryConventions.assets(null,null).getPageSize()).isEqualTo(10);
        assertThatThrownBy(() -> QueryConventions.assets(0,101)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> QueryConventions.positiveId(0)).isInstanceOf(DomainException.class);
    }
}
