package com.sreeyasewu.assetlending.requisition;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sreeyasewu.assetlending.account.UserAccount;
import com.sreeyasewu.assetlending.common.BusinessTime;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;

@Service
public class RequisitionViewService {
    public record AssetSummary(Long id, String code, String name) {}
    public record UserSummary(Long id, String username, String firstName, String lastName) {
        @com.fasterxml.jackson.annotation.JsonProperty
        public String name() { return firstName + " " + lastName; }
    }
    public record HistoryView(Long id, RequisitionStatus status, OffsetDateTime changedAt, UserSummary changedBy, String notes) {}
    public record RequisitionView(Long id, AssetSummary asset, UserSummary requestedBy, LocalDate borrowDate,
            LocalDate returnDueDate, OffsetDateTime requestedAt, OffsetDateTime returnedAt, String necessityRemarks,
            RequisitionStatus status, boolean overdue,
            @JsonInclude(JsonInclude.Include.NON_NULL) List<HistoryView> statusHistory) {}
    private final BusinessTime time;
    public RequisitionViewService(BusinessTime time) { this.time = time; }
    private UserSummary user(UserAccount u) { return new UserSummary(u.getId(), u.getUsername(), u.getFirstName(), u.getLastName()); }
    public RequisitionView view(AssetRequisition r, RequisitionStatus status, List<StatusHistory> history) {
        var a = r.getAsset();
        var entries = history == null ? null : history.stream().map(h -> new HistoryView(h.getId(), h.getStatus(),
            time.timestamp(h.getChangedAt()), user(h.getChangedBy()), h.getNotes())).toList();
        return new RequisitionView(r.getId(), new AssetSummary(a.getId(), a.getCode(), a.getName()), user(r.getRequestedBy()),
            r.getBorrowDate(), r.getReturnDueDate(), time.timestamp(r.getRequestedAt()), time.timestamp(r.getReturnedAt()),
            r.getNecessityRemarks(), status, status == RequisitionStatus.APPROVED && r.getReturnedAt() == null
                && r.getReturnDueDate().isBefore(time.today()), entries);
    }
}
