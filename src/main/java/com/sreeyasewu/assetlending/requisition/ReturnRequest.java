package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.common.TextRules;

public record ReturnRequest(String notes) {
    public ReturnRequest { notes = TextRules.optional(notes, TextRules.NOTES); }
}
