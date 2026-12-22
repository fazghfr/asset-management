package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.account.UserAccountRepository;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.common.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AdminRequisitionService {
    private final AssetRepository assets;
    private final AssetRequisitionRepository requests;
    private final StatusHistoryRepository history;
    private final UserAccountRepository users;
    private final AssetViewService assetViews;
    private final RequisitionViewService views;
    private final UserRequisitionService reads;
    private final BusinessTime time;
    public AdminRequisitionService(AssetRepository assets, AssetRequisitionRepository requests, StatusHistoryRepository history,
            UserAccountRepository users, AssetViewService assetViews, RequisitionViewService views,
            UserRequisitionService reads, BusinessTime time) {
        this.assets = assets; this.requests = requests; this.history = history; this.users = users;
        this.assetViews = assetViews; this.views = views; this.reads = reads; this.time = time;
    }
    public PageResponse<RequisitionViewService.RequisitionView> list(String search, RequisitionStatus status, Integer page, Integer size) {
        return reads.listForAdmin(search, status, page, size);
    }
    public RequisitionViewService.RequisitionView detail(long id) {
        return view(requests.detail(QueryConventions.positiveId(id)).orElseThrow(() -> DomainException.notFound("Requisition")));
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequisitionViewService.RequisitionView approve(long actor, long id, DecisionRequest body) {
        var r = lock(id, RequisitionStatus.PENDING);
        new DateRange(r.getBorrowDate(), r.getReturnDueDate()).requireNotPast(time.today());
        if (r.getAsset().getDeletedAt() != null) throw DomainException.notFound("Asset");
        var availability = assetViews.view(r.getAsset(), new DateRange(r.getBorrowDate(), r.getReturnDueDate()));
        if (!availability.borrowingAvailable()) {
            String code = switch (availability.borrowingStatus()) {
                case UNAVAILABLE -> "ASSET_UNAVAILABLE";
                case OVERDUE -> "ASSET_OVERDUE";
                case BORROWED -> "ASSET_NOT_RETURNED";
                default -> "ASSET_DATE_CONFLICT";
            };
            throw DomainException.conflict(code, "The asset is not available for the requested dates.");
        }
        return append(r, actor, RequisitionStatus.APPROVED, body.notes());
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequisitionViewService.RequisitionView reject(long actor, long id, DecisionRequest body) {
        return append(lock(id, RequisitionStatus.PENDING), actor, RequisitionStatus.REJECTED, body.notes());
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequisitionViewService.RequisitionView recordReturn(long actor, long id, ReturnRequest body) {
        var r = lock(id, RequisitionStatus.APPROVED);
        if (time.today().isBefore(r.getBorrowDate())) throw invalidTransition();
        var now = time.now();
        r.recordReturn(now);
        history.save(new StatusHistory(r, RequisitionStatus.RETURNED, now,
            users.findById(actor).orElseThrow(() -> DomainException.notFound("User")), body == null ? null : body.notes()));
        requests.flush();
        return view(r);
    }
    private AssetRequisition lock(long id, RequisitionStatus expected) {
        var assetId = requests.assetIdForRequest(QueryConventions.positiveId(id))
            .orElseThrow(() -> DomainException.notFound("Requisition"));
        // Only the immutable FK was read before waiting. READ_COMMITTED gives all subsequent
        // status/conflict reads a fresh snapshot, including a decision committed by the lock holder.
        assets.lockById(assetId).orElseThrow(() -> DomainException.notFound("Asset"));
        var r = requests.detail(id).orElseThrow(() -> DomainException.notFound("Requisition"));
        if (history.findFirstByRequisitionIdOrderByChangedAtDescIdDesc(id).map(StatusHistory::getStatus).orElse(null) != expected)
            throw invalidTransition();
        return r;
    }
    private RequisitionViewService.RequisitionView append(AssetRequisition r, long actor, RequisitionStatus status, String notes) {
        history.save(new StatusHistory(r, status, time.now(),
            users.findById(actor).orElseThrow(() -> DomainException.notFound("User")), notes));
        requests.flush();
        return view(r);
    }
    private RequisitionViewService.RequisitionView view(AssetRequisition r) {
        List<StatusHistory> entries = history.detailHistory(r.getId());
        return views.view(r, entries.getLast().getStatus(), entries);
    }
    private DomainException invalidTransition() {
        return DomainException.conflict("INVALID_STATUS_TRANSITION", "The action is not allowed for the current requisition state or date.");
    }
}
