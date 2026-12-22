package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.common.PageResponse;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/assets")
public class UserAssetController {
    private final AssetService service;
    public UserAssetController(AssetService service) { this.service = service; }
    @GetMapping
    public PageResponse<AssetViewService.AssetView> browse(@RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) LocalDate borrowDate,
            @RequestParam(required = false) LocalDate returnDueDate, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return service.browse(search, categoryId, borrowDate, returnDueDate, page, size);
    }
}
