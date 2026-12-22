package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.common.TextRules;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record RequisitionCreate(@NotNull @Positive Long assetId, LocalDate borrowDate, LocalDate returnDueDate,
                                String necessityRemarks) {
    public RequisitionCreate {
        new DateRange(borrowDate, returnDueDate);
        necessityRemarks = TextRules.required(necessityRemarks, TextRules.REMARKS);
    }
}
