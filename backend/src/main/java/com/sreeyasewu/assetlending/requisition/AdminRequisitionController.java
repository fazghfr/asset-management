package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.auth.AccountPrincipal;
import com.sreeyasewu.assetlending.common.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/requisitions")
public class AdminRequisitionController {
    private final AdminRequisitionService service;
    public AdminRequisitionController(AdminRequisitionService service) { this.service = service; }
    @GetMapping
    public PageResponse<RequisitionViewService.RequisitionView> list(@RequestParam(required = false) String search,
            @RequestParam(required = false) RequisitionStatus status, @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return service.list(search, status, page, size);
    }
    @GetMapping("/{id}")
    public ApiResponse<RequisitionViewService.RequisitionView> detail(@PathVariable long id) {
        return ApiResponse.success(service.detail(id));
    }
    @PostMapping("/{id}/approve")
    public ApiResponse<RequisitionViewService.RequisitionView> approve(@PathVariable long id,
            @AuthenticationPrincipal AccountPrincipal actor, @RequestBody DecisionRequest body) {
        return ApiResponse.success(service.approve(actor.account().id(), id, body));
    }
    @PostMapping("/{id}/reject")
    public ApiResponse<RequisitionViewService.RequisitionView> reject(@PathVariable long id,
            @AuthenticationPrincipal AccountPrincipal actor, @RequestBody DecisionRequest body) {
        return ApiResponse.success(service.reject(actor.account().id(), id, body));
    }
    @PostMapping("/{id}/return")
    public ApiResponse<RequisitionViewService.RequisitionView> recordReturn(@PathVariable long id,
            @AuthenticationPrincipal AccountPrincipal actor, @RequestBody(required = false) ReturnRequest body) {
        return ApiResponse.success(service.recordReturn(actor.account().id(), id, body));
    }
}
