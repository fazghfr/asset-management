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
        boolean overlap = approved.stream().anyMatch(l -> new DateRange(l.borrowDate(), l.dueDate()).overlaps(interval));
        boolean returnedToday = loans.stream().anyMatch(l -> l.status() == RequisitionStatus.RETURNED && l.returnedAt() != null
            && l.returnedAt().atZone(zone).toLocalDate().equals(today) && interval.contains(today));
        if (requested != null && (overlap || returnedToday)) return new Result(false, BorrowingStatus.CONFLICT);
        if (overlap || returnedToday) return new Result(false, BorrowingStatus.BORROWED);
        boolean active = approved.stream().anyMatch(l -> new DateRange(l.borrowDate(), l.dueDate()).contains(today));
        if (active) return new Result(true, BorrowingStatus.BORROWED);
        boolean future = approved.stream().anyMatch(l -> l.borrowDate().isAfter(today));
        return new Result(true, future ? BorrowingStatus.RESERVED : BorrowingStatus.AVAILABLE);
    }
}
