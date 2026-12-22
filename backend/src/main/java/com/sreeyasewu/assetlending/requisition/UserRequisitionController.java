package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.auth.AccountPrincipal;
import com.sreeyasewu.assetlending.common.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/requisitions")
public class UserRequisitionController {
    private final UserRequisitionService service;
    public UserRequisitionController(UserRequisitionService service) { this.service = service; }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RequisitionViewService.RequisitionView> create(@AuthenticationPrincipal AccountPrincipal actor,
            @Valid @RequestBody RequisitionCreate body) {
        return ApiResponse.success(service.create(actor.account().id(), body));
    }
    @GetMapping("/me")
    public PageResponse<RequisitionViewService.RequisitionView> list(@AuthenticationPrincipal AccountPrincipal actor,
            @RequestParam(required = false) String search, @RequestParam(required = false) RequisitionStatus status,
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size) {
        return service.list(actor.account().id(), search, status, page, size);
    }
    @GetMapping("/me/{id}")
    public ApiResponse<RequisitionViewService.RequisitionView> detail(@AuthenticationPrincipal AccountPrincipal actor, @PathVariable long id) {
        return ApiResponse.success(service.detail(actor.account().id(), id));
    }
}
