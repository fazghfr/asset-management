package com.sreeyasewu.assetlending.category;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface CategoryRepository extends JpaRepository<Category, Long> {
    interface CategoryCount {
        Long getId();
        String getName();
        long getActiveAssetCount();
    }
    @Query("""
        select c.id as id, c.name as name, count(a.id) as activeAssetCount
        from Category c left join Asset a on a.category = c and a.deletedAt is null
        where c.deletedAt is null and lower(c.name) like lower(concat('%', :search, '%')) escape '\\'
        group by c.id, c.name order by c.name, c.id
        """)
    List<CategoryCount> listWithCounts(@Param("search") String search);
    List<Category> findByNameContainingIgnoreCaseOrderByNameAscIdAsc(String search);
    boolean existsByName(String name);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id = :id and c.deletedAt is null")
    Optional<Category> lockActiveById(@Param("id") Long id);
}
