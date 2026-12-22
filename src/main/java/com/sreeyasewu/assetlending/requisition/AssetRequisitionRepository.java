package com.sreeyasewu.assetlending.requisition;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import java.util.*;
public interface AssetRequisitionRepository extends JpaRepository<AssetRequisition, Long>, JpaSpecificationExecutor<AssetRequisition> {
    // Resolve only the immutable FK before taking the asset lock; do not cache a stale entity.
    @Query("select r.asset.id from AssetRequisition r where r.id = :id")
    Optional<Long> assetIdForRequest(@Param("id") Long id);
    @EntityGraph(attributePaths = {"asset", "requestedBy"})
    @Query("select r from AssetRequisition r where r.id = :id")
    Optional<AssetRequisition> detail(@Param("id") Long id);
    @EntityGraph(attributePaths = {"asset", "requestedBy"})
    Optional<AssetRequisition> findByIdAndRequestedById(Long id, Long ownerId);
    @Override
    @EntityGraph(attributePaths = {"asset", "requestedBy"})
    Page<AssetRequisition> findAll(org.springframework.data.jpa.domain.Specification<AssetRequisition> spec, Pageable pageable);
    Page<AssetRequisition> findByRequestedById(Long ownerId, Pageable pageable);
    @Query("""
        select r from AssetRequisition r where r.asset.id = :assetId and exists (
          select h.id from StatusHistory h where h.requisition = r and h.status = :status
          and not exists (select n.id from StatusHistory n where n.requisition = r
            and (n.changedAt > h.changedAt or (n.changedAt = h.changedAt and n.id > h.id))))
        """)
    List<AssetRequisition> findByAssetAndLatestStatus(@Param("assetId") Long assetId, @Param("status") RequisitionStatus status);
}
