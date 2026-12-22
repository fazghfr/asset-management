package com.sreeyasewu.assetlending.asset;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.util.Optional;
public interface AssetRepository extends JpaRepository<Asset, Long>, JpaSpecificationExecutor<Asset> {
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Asset> findAll(org.springframework.data.jpa.domain.Specification<Asset> spec, Pageable pageable);
    Optional<Asset> findByIdAndDeletedAtIsNull(Long id);
    Page<Asset> findByDeletedAtIsNull(Pageable pageable);
    Page<Asset> findByDeletedAtIsNullAndAvailabilityStatus(AvailabilityStatus status, Pageable pageable);
    long countByCategoryId(Long categoryId);
    long countByCategoryIdAndDeletedAtIsNull(Long categoryId);
    boolean existsByCode(String code);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select a from Asset a where a.id = :id")
    Optional<Asset> lockById(@Param("id") Long id);
}
