package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.common.TextRules;
import jakarta.validation.constraints.*;

public record AssetWrite(String code, String name, @NotNull @Positive Long categoryId,
                         @NotNull AvailabilityStatus availabilityStatus) {
    public AssetWrite {
        code = TextRules.required(code, TextRules.ASSET_CODE);
        name = TextRules.required(name, TextRules.ASSET_NAME);
    }
}
