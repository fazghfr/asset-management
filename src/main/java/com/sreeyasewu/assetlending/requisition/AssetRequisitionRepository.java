package com.sreeyasewu.assetlending.requisition;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import java.util.*;
public interface AssetRequisitionRepository extends JpaRepository<AssetRequisition, Long>, JpaSpecificationExecutor<AssetRequisition> {
    Optional<AssetRequisition> findByIdAndRequestedById(Long id, Long ownerId);
    Page<AssetRequisition> findByRequestedById(Long ownerId, Pageable pageable);
    @Query("""
        select r from AssetRequisition r where r.asset.id = :assetId and exists (
          select h.id from StatusHistory h where h.requisition = r and h.status = :status
          and not exists (select n.id from StatusHistory n where n.requisition = r
            and (n.changedAt > h.changedAt or (n.changedAt = h.changedAt and n.id > h.id))))
        """)
    List<AssetRequisition> findByAssetAndLatestStatus(@Param("assetId") Long assetId, @Param("status") RequisitionStatus status);
}
