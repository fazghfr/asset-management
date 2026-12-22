package com.sreeyasewu.assetlending;
import com.sreeyasewu.assetlending.account.*;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.category.*;
import com.sreeyasewu.assetlending.requisition.*;
import jakarta.persistence.EntityManager;
import java.time.*;
final class DomainFixtures {
    static final Instant NOW = Instant.parse("2026-12-22T03:00:00Z");
    private final EntityManager em;
    DomainFixtures(EntityManager em) { this.em = em; }
    <T> T persist(T entity) { em.persist(entity); return entity; }
    UserAccount user(String name, Role role) { return persist(new UserAccount(name, "Test", "Account", "$2a$12$unusedTestHash", role)); }
    Asset asset(Category category) { return persist(new Asset("LPT001", "Laptop", category, AvailabilityStatus.AVAILABLE, null)); }
    AssetRequisition request(Asset asset, UserAccount user, RequisitionStatus... states) {
        var request = persist(new AssetRequisition(NOW, LocalDate.of(2026,12,22), LocalDate.of(2026,12,25), null, "Team presentation", asset, user));
        for (var state : states) persist(new StatusHistory(request, state, NOW, user, "Fixture"));
        return request;
    }
}
