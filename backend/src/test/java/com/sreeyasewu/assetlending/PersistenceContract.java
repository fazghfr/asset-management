package com.sreeyasewu.assetlending;
import com.sreeyasewu.assetlending.account.*;
import com.sreeyasewu.assetlending.asset.*;
import com.sreeyasewu.assetlending.category.*;
import com.sreeyasewu.assetlending.requisition.*;
import com.sreeyasewu.assetlending.common.*;
import jakarta.persistence.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest
@Transactional
abstract class PersistenceContract {
    @Autowired EntityManager em;
    @Autowired RoleRepository roles;
    @Autowired AssetRepository assets;
    @Autowired AssetRequisitionRepository requests;
    @Autowired StatusHistoryRepository history;
    DomainFixtures fixture;
    Category category;
    Asset asset;
    UserAccount owner, other;
    @BeforeEach void setup() {
        fixture = new DomainFixtures(em);
        category = fixture.persist(new Category("Laptop"));
        asset = fixture.asset(category);
        var role = roles.findByName(RoleName.USER).orElseThrow();
        owner = fixture.user("owner", role); other = fixture.user("other", role);
    }
    @Test void latestStatusUsesIdTieBreakAndHistoryIsChronological() {
        var request = fixture.request(asset, owner, RequisitionStatus.PENDING, RequisitionStatus.APPROVED, RequisitionStatus.RETURNED);
        em.flush(); em.clear();
        var entries = history.findByRequisitionIdOrderByChangedAtAscIdAsc(request.getId());
        assertThat(entries).extracting(StatusHistory::getStatus).containsExactly(RequisitionStatus.PENDING, RequisitionStatus.APPROVED, RequisitionStatus.RETURNED);
        assertThat(history.findFirstByRequisitionIdOrderByChangedAtDescIdDesc(request.getId()).orElseThrow().getStatus()).isEqualTo(RequisitionStatus.RETURNED);
        assertThat(requests.findByAssetAndLatestStatus(asset.getId(), RequisitionStatus.APPROVED)).isEmpty();
        assertThat(requests.findByAssetAndLatestStatus(asset.getId(), RequisitionStatus.RETURNED)).hasSize(1);
        assertThat(requests.findByIdAndRequestedById(request.getId(), owner.getId())).isPresent();
        assertThat(requests.findByIdAndRequestedById(request.getId(), other.getId())).isEmpty();
    }
    @Test void softDeletionPreservesHistoryAndAllCategoryReferences() {
        var request = fixture.request(asset, owner, RequisitionStatus.PENDING);
        asset.softDelete(DomainFixtures.NOW); em.flush(); em.clear();
        assertThat(assets.findByIdAndDeletedAtIsNull(asset.getId())).isEmpty();
        assertThat(assets.findByDeletedAtIsNull(QueryConventions.assets(null,null))).isEmpty();
        assertThat(assets.countByCategoryId(category.getId())).isEqualTo(1);
        assertThat(assets.countByCategoryIdAndDeletedAtIsNull(category.getId())).isZero();
        assertThat(requests.findById(request.getId())).isPresent();
        assertThat(assets.lockById(asset.getId())).isPresent();
    }
    @Test void referencedCategoryCannotBeDeletedEvenWhenAssetIsDeleted() {
        asset.softDelete(DomainFixtures.NOW); em.flush();
        em.clear();
        assertThatThrownBy(() -> em.createNativeQuery("delete from categories where id = :id").setParameter("id", category.getId()).executeUpdate()).isInstanceOf(PersistenceException.class);
    }
    @Test void softDeletedCodeRemainsReserved() {
        asset.softDelete(DomainFixtures.NOW); em.flush();
        assertThatThrownBy(() -> { fixture.asset(category); em.flush(); }).isInstanceOf(PersistenceException.class);
    }
    @Test void databaseRejectsReversedDates() {
        assertThatThrownBy(() -> { fixture.persist(new AssetRequisition(DomainFixtures.NOW, java.time.LocalDate.of(2026,12,25), java.time.LocalDate.of(2026,12,22), null, "Invalid", asset, owner)); em.flush(); }).isInstanceOf(PersistenceException.class);
    }
    @Test void timestampAndCaseSensitiveIdentityRoundTrip() {
        fixture.user("Owner", roles.findByName(RoleName.USER).orElseThrow());
        var request = fixture.request(asset, owner, RequisitionStatus.PENDING);
        em.flush(); em.clear();
        assertThat(requests.findById(request.getId()).orElseThrow().getRequestedAt()).isEqualTo(DomainFixtures.NOW);
    }
}
