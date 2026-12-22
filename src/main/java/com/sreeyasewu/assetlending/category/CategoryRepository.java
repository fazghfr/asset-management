package com.sreeyasewu.assetlending.category;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByNameContainingIgnoreCaseOrderByNameAscIdAsc(String search);
    boolean existsByName(String name);
}
