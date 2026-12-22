package com.sreeyasewu.assetlending.asset;

import com.sreeyasewu.assetlending.common.BusinessTime;
import com.sreeyasewu.assetlending.requisition.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.*;
import java.util.stream.Collectors;

/** Shared DTO/availability mapping for admin inventory and subsequent user browsing. */
@Service
@Transactional(readOnly = true)
public class AssetViewService {
    public record CategorySummary(Long id, String name) {}
    public record AssetView(Long id, String code, String name, CategorySummary category,
                            AvailabilityStatus availabilityStatus, boolean borrowingAvailable, BorrowingStatus borrowingStatus) {}
    private final StatusHistoryRepository history;
    private final AvailabilityPolicy policy;
    private final BusinessTime time;
    private final Clock clock;
    public AssetViewService(StatusHistoryRepository history, AvailabilityPolicy policy, BusinessTime time, Clock clock) {
        this.history = history; this.policy = policy; this.time = time; this.clock = clock;
    }
    public AssetView view(Asset asset, DateRange interval) {
        return views(List.of(asset), interval).get(asset.getId());
    }
    public Map<Long, AssetView> views(List<Asset> assets, DateRange interval) {
        if (assets.isEmpty()) return Map.of();
        var today = time.today();
        var loans = history.availabilityHistory(assets.stream().map(Asset::getId).toList(),
            today.atStartOfDay(clock.getZone()).toInstant(), today.plusDays(1).atStartOfDay(clock.getZone()).toInstant()).stream()
            .collect(Collectors.groupingBy(h -> h.getRequisition().getAsset().getId(), Collectors.mapping(h -> {
                var r = h.getRequisition();
                return new AvailabilityPolicy.Loan(r.getId(), h.getStatus(), r.getBorrowDate(), r.getReturnDueDate(), r.getReturnedAt());
            }, Collectors.toList())));
        Map<Long, AssetView> result = new HashMap<>();
        for (var asset : assets) result.put(asset.getId(), view(asset, interval, loans.getOrDefault(asset.getId(), List.of())));
        return result;
    }
    private AssetView view(Asset asset, DateRange interval, List<AvailabilityPolicy.Loan> loans) {
        var result = policy.evaluate(asset, loans, interval, time.today(), clock.getZone());
        var category = asset.getCategory();
        return new AssetView(asset.getId(), asset.getCode(), asset.getName(), new CategorySummary(category.getId(), category.getName()),
            asset.getAvailabilityStatus(), result.borrowingAvailable(), result.borrowingStatus());
    }
}
