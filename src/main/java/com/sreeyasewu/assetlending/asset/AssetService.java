package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.category.*;
import com.sreeyasewu.assetlending.common.*;
import com.sreeyasewu.assetlending.requisition.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.criteria.Predicate;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class AssetService {
    private final AssetRepository assets;
    private final CategoryRepository categories;
    private final AssetRequisitionRepository requests;
    private final AssetViewService views;
    private final BusinessTime time;
    public AssetService(AssetRepository assets, CategoryRepository categories, AssetRequisitionRepository requests,
                        AssetViewService views, BusinessTime time) {
        this.assets = assets; this.categories = categories; this.requests = requests; this.views = views; this.time = time;
    }
    public PageResponse<AssetViewService.AssetView> list(String search, Long categoryId, AvailabilityStatus status, Integer page, Integer size) {
        return list(search, categoryId, status, page, size, null);
    }
    public PageResponse<AssetViewService.AssetView> browse(String search, Long categoryId, java.time.LocalDate borrowDate,
            java.time.LocalDate returnDueDate, Integer page, Integer size) {
        DateRange interval = borrowDate == null && returnDueDate == null ? null : new DateRange(borrowDate, returnDueDate);
        return list(search, categoryId, AvailabilityStatus.AVAILABLE, page, size, interval);
    }
    private PageResponse<AssetViewService.AssetView> list(String search, Long categoryId, AvailabilityStatus status,
            Integer page, Integer size, DateRange interval) {
        if (categoryId != null) QueryConventions.positiveId(categoryId);
        Specification<Asset> filter = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));
            if (categoryId != null) predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            if (status != null) predicates.add(cb.equal(root.get("availabilityStatus"), status));
            if (search != null && !search.isBlank()) {
                String escaped = search.strip().toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("code")), pattern, '\\'), cb.like(cb.lower(root.get("name")), pattern, '\\')));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        var results = assets.findAll(filter, QueryConventions.assets(page, size));
        var mapped = views.views(results.getContent(), interval);
        return PageResponse.from(results.map(asset -> mapped.get(asset.getId())));
    }
    @Transactional
    public AssetViewService.AssetView create(AssetWrite body) {
        var asset = new Asset(body.code(), body.name(), category(body.categoryId()), body.availabilityStatus(), null);
        return views.view(assets.saveAndFlush(asset), null);
    }
    @Transactional
    public AssetViewService.AssetView update(long id, AssetWrite body) {
        var asset = lockActive(id);
        if (body.availabilityStatus() == AvailabilityStatus.UNAVAILABLE && has(id, RequisitionStatus.APPROVED)) throw outstanding();
        asset.update(body.code(), body.name(), category(body.categoryId()), body.availabilityStatus());
        assets.flush();
        return views.view(asset, null);
    }
    @Transactional
    public void delete(long id) {
        var asset = lockActive(id);
        if (has(id, RequisitionStatus.PENDING) || has(id, RequisitionStatus.APPROVED)) throw outstanding();
        asset.softDelete(time.now());
        assets.flush();
    }
    private Asset lockActive(long id) {
        var asset = assets.lockById(QueryConventions.positiveId(id)).orElseThrow(() -> DomainException.notFound("Asset"));
        if (asset.getDeletedAt() != null) throw DomainException.notFound("Asset");
        return asset;
    }
    private Category category(long id) {
        return categories.lockActiveById(QueryConventions.positiveId(id)).orElseThrow(() -> DomainException.notFound("Category"));
    }
    private boolean has(long id, RequisitionStatus status) { return !requests.findByAssetAndLatestStatus(id, status).isEmpty(); }
    private DomainException outstanding() {
        return DomainException.conflict("ASSET_HAS_ACTIVE_REQUISITIONS", "The asset has outstanding requisitions.");
    }
}
