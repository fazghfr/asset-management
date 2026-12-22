package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.common.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/assets")
public class AssetController {
    private final AssetService service;
    public AssetController(AssetService service) { this.service = service; }
    @GetMapping
    public PageResponse<AssetViewService.AssetView> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) AvailabilityStatus availabilityStatus,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return service.list(search, categoryId, availabilityStatus, page, size);
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AssetViewService.AssetView> create(@Valid @RequestBody AssetWrite body) { return ApiResponse.success(service.create(body)); }
    @PutMapping("/{id}")
    public ApiResponse<AssetViewService.AssetView> update(@PathVariable long id, @Valid @RequestBody AssetWrite body) { return ApiResponse.success(service.update(id, body)); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { service.delete(id); }
}
