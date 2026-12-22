package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.common.TextRules;

public record DecisionRequest(String notes) {
    public DecisionRequest { notes = TextRules.required(notes, TextRules.NOTES); }
}
