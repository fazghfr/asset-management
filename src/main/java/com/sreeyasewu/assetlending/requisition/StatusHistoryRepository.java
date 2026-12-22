package com.sreeyasewu.assetlending.requisition;

import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface StatusHistoryRepository extends Repository<StatusHistory, Long> {
    StatusHistory save(StatusHistory entry);
    Optional<StatusHistory> findFirstByRequisitionIdOrderByChangedAtDescIdDesc(Long id);
    List<StatusHistory> findByRequisitionIdOrderByChangedAtAscIdAsc(Long id);
    @EntityGraph(attributePaths = "changedBy")
    @Query("select h from StatusHistory h where h.requisition.id = :id order by h.changedAt, h.id")
    List<StatusHistory> detailHistory(@Param("id") Long id);

    @Query("""
        select h from StatusHistory h where h.requisition.id in :ids
        and not exists (select n.id from StatusHistory n where n.requisition = h.requisition
          and (n.changedAt > h.changedAt or (n.changedAt = h.changedAt and n.id > h.id)))
        """)
    List<StatusHistory> latestForRequests(@Param("ids") Collection<Long> ids);

    @EntityGraph(attributePaths = {"requisition", "requisition.asset"})
    @Query("""
        select h from StatusHistory h where h.requisition.asset.id in :ids
        and h.status in (com.sreeyasewu.assetlending.requisition.RequisitionStatus.APPROVED,
                         com.sreeyasewu.assetlending.requisition.RequisitionStatus.RETURNED)
        and not exists (select n.id from StatusHistory n where n.requisition = h.requisition
          and (n.changedAt > h.changedAt or (n.changedAt = h.changedAt and n.id > h.id)))
        """)
    List<StatusHistory> availabilityHistory(@Param("ids") Collection<Long> ids);
}
