package com.sreeyasewu.assetlending.requisition;

import java.time.LocalDate;
import com.sreeyasewu.assetlending.common.DomainException;
import org.springframework.http.HttpStatus;
public record DateRange(LocalDate start, LocalDate end) {
    public DateRange {
        if (start == null || end == null || end.isBefore(start))
            throw new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Both dates are required and due date must not precede borrow date.");
    }
    public boolean overlaps(DateRange other) { return !start.isAfter(other.end) && !end.isBefore(other.start); }
    public boolean contains(LocalDate date) { return !date.isBefore(start) && !date.isAfter(end); }
    public void requireNotPast(LocalDate today) {
        if (start.isBefore(today)) throw new DomainException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Borrow date must not be in the past.");
    }
}
