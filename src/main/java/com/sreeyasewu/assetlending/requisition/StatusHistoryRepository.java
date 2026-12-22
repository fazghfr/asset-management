package com.sreeyasewu.assetlending.requisition;

import org.springframework.data.repository.Repository;
import java.util.*;
public interface StatusHistoryRepository extends Repository<StatusHistory, Long> {
    StatusHistory save(StatusHistory entry);
    Optional<StatusHistory> findFirstByRequisitionIdOrderByChangedAtDescIdDesc(Long id);
    List<StatusHistory> findByRequisitionIdOrderByChangedAtAscIdAsc(Long id);
}
