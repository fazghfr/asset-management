package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.requisition.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Component;
@Component
public class AvailabilityPolicy {
    /** Inputs must contain the latest status of each relevant requisition, never historical approvals. */
    public record Loan(Long id, RequisitionStatus status, LocalDate borrowDate, LocalDate dueDate, Instant returnedAt) {}
    public record Result(boolean borrowingAvailable, BorrowingStatus borrowingStatus) {}
    public Result evaluate(Asset asset, List<Loan> loans, DateRange requested, LocalDate today, ZoneId zone) {
        if (asset.getDeletedAt() != null || asset.getAvailabilityStatus() == AvailabilityStatus.UNAVAILABLE)
            return new Result(false, BorrowingStatus.UNAVAILABLE);
        DateRange interval = requested == null ? new DateRange(today, today) : requested;
        List<Loan> approved = loans.stream().filter(l -> l.status() == RequisitionStatus.APPROVED && l.returnedAt() == null).toList();
        if (approved.stream().anyMatch(l -> l.dueDate().isBefore(today))) return new Result(false, BorrowingStatus.OVERDUE);
        // Once borrowing starts, only a recorded return releases the asset, regardless of requested dates.
        if (approved.stream().anyMatch(l -> !l.borrowDate().isAfter(today))) return new Result(false, BorrowingStatus.BORROWED);
        boolean overlap = approved.stream().anyMatch(l -> new DateRange(l.borrowDate(), l.dueDate()).overlaps(interval));
        if (requested != null && overlap) return new Result(false, BorrowingStatus.CONFLICT);
        boolean future = approved.stream().anyMatch(l -> l.borrowDate().isAfter(today));
        return new Result(true, future ? BorrowingStatus.RESERVED : BorrowingStatus.AVAILABLE);
    }
}
