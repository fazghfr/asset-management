package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.common.BusinessTime;
import com.sreeyasewu.assetlending.requisition.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.stream.Stream;

/** Shared DTO/availability mapping for admin inventory and subsequent user browsing. */
@Service
@Transactional(readOnly = true)
public class AssetViewService {
    public record CategorySummary(Long id, String name) {}
    public record AssetView(Long id, String code, String name, CategorySummary category,
                            AvailabilityStatus availabilityStatus, boolean borrowingAvailable, BorrowingStatus borrowingStatus) {}
    private final AssetRequisitionRepository requests;
    private final AvailabilityPolicy policy;
    private final BusinessTime time;
    private final Clock clock;
    public AssetViewService(AssetRequisitionRepository requests, AvailabilityPolicy policy, BusinessTime time, Clock clock) {
        this.requests = requests; this.policy = policy; this.time = time; this.clock = clock;
    }
    public AssetView view(Asset asset, DateRange interval) {
        var loans = Stream.of(RequisitionStatus.APPROVED, RequisitionStatus.RETURNED)
            .flatMap(status -> requests.findByAssetAndLatestStatus(asset.getId(), status).stream()
                .map(r -> new AvailabilityPolicy.Loan(r.getId(), status, r.getBorrowDate(), r.getReturnDueDate(), r.getReturnedAt())))
            .toList();
        var result = policy.evaluate(asset, loans, interval, time.today(), clock.getZone());
        var category = asset.getCategory();
        return new AssetView(asset.getId(), asset.getCode(), asset.getName(), new CategorySummary(category.getId(), category.getName()),
            asset.getAvailabilityStatus(), result.borrowingAvailable(), result.borrowingStatus());
    }
}
