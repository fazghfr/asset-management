package com.sreeyasewu.assetlending.requisition;

import com.sreeyasewu.assetlending.account.UserAccountRepository;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.common.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.criteria.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class UserRequisitionService {
    private final AssetRepository assets;
    private final AssetRequisitionRepository requests;
    private final StatusHistoryRepository history;
    private final UserAccountRepository users;
    private final AssetViewService assetViews;
    private final RequisitionViewService views;
    private final BusinessTime time;
    public UserRequisitionService(AssetRepository assets, AssetRequisitionRepository requests, StatusHistoryRepository history,
            UserAccountRepository users, AssetViewService assetViews, RequisitionViewService views, BusinessTime time) {
        this.assets = assets; this.requests = requests; this.history = history; this.users = users;
        this.assetViews = assetViews; this.views = views; this.time = time;
    }
    @Transactional
    public RequisitionViewService.RequisitionView create(long owner, RequisitionCreate body) {
        var interval = new DateRange(body.borrowDate(), body.returnDueDate());
        interval.requireNotPast(time.today());
        var asset = assets.lockById(body.assetId()).orElseThrow(() -> DomainException.notFound("Asset"));
        if (asset.getDeletedAt() != null) throw DomainException.notFound("Asset");
        var availability = assetViews.view(asset, interval);
        if (!availability.borrowingAvailable()) {
            String code = switch (availability.borrowingStatus()) {
                case UNAVAILABLE -> "ASSET_UNAVAILABLE";
                case OVERDUE -> "ASSET_OVERDUE";
                case BORROWED -> "ASSET_NOT_RETURNED";
                default -> "ASSET_DATE_CONFLICT";
            };
            throw DomainException.conflict(code, "The asset is not available for the requested dates.");
        }
        var actor = users.findById(owner).orElseThrow(() -> DomainException.notFound("User"));
        var now = time.now();
        var request = requests.save(new AssetRequisition(now, body.borrowDate(), body.returnDueDate(), null,
            body.necessityRemarks(), asset, actor));
        var initial = history.save(new StatusHistory(request, RequisitionStatus.PENDING, now, actor, null));
        requests.flush();
        return views.view(request, RequisitionStatus.PENDING, List.of(initial));
    }
    public RequisitionViewService.RequisitionView detail(long owner, long id) {
        var request = requests.findByIdAndRequestedById(QueryConventions.positiveId(id), owner)
            .orElseThrow(() -> DomainException.notFound("Requisition"));
        var entries = history.detailHistory(id);
        return views.view(request, entries.getLast().getStatus(), entries);
    }
    public PageResponse<RequisitionViewService.RequisitionView> list(long owner, String search, RequisitionStatus status,
            Integer page, Integer size) {
        return filteredList(owner, search, status, page, size);
    }
    public PageResponse<RequisitionViewService.RequisitionView> listForAdmin(String search, RequisitionStatus status,
            Integer page, Integer size) {
        return filteredList(null, search, status, page, size);
    }
    private PageResponse<RequisitionViewService.RequisitionView> filteredList(Long owner, String search, RequisitionStatus status,
            Integer page, Integer size) {
        Specification<AssetRequisition> filter = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (owner != null) predicates.add(cb.equal(root.get("requestedBy").get("id"), owner));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                var matches = new ArrayList<Predicate>();
                matches.add(cb.like(cb.lower(root.get("asset").get("code")), pattern, '\\'));
                matches.add(cb.like(cb.lower(root.get("asset").get("name")), pattern, '\\'));
                if (owner == null) {
                    matches.add(cb.like(cb.lower(root.get("requestedBy").get("username")), pattern, '\\'));
                    var fullName = cb.concat(cb.concat(root.get("requestedBy").get("firstName"), " "), root.get("requestedBy").get("lastName"));
                    matches.add(cb.like(cb.lower(fullName), pattern, '\\'));
                }
                predicates.add(cb.or(matches.toArray(Predicate[]::new)));
            }
            if (status != null) {
                var latest = query.subquery(Long.class);
                var h = latest.from(StatusHistory.class);
                var newer = latest.subquery(Long.class);
                var n = newer.from(StatusHistory.class);
                newer.select(n.get("id")).where(cb.equal(n.get("requisition"), root),
                    cb.or(cb.greaterThan(n.<Instant>get("changedAt"), h.get("changedAt")),
                        cb.and(cb.equal(n.get("changedAt"), h.get("changedAt")), cb.greaterThan(n.<Long>get("id"), h.get("id")))));
                latest.select(h.get("id")).where(cb.equal(h.get("requisition"), root), cb.equal(h.get("status"), status), cb.not(cb.exists(newer)));
                predicates.add(cb.exists(latest));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        var results = requests.findAll(filter, QueryConventions.requisitions(page, size));
        Map<Long, RequisitionStatus> statuses = results.isEmpty() ? Map.of() : history.latestForRequests(
            results.stream().map(AssetRequisition::getId).toList()).stream()
            .collect(Collectors.toMap(h -> h.getRequisition().getId(), StatusHistory::getStatus));
        return PageResponse.from(results.map(r -> views.view(r, statuses.get(r.getId()), null)));
    }
}
