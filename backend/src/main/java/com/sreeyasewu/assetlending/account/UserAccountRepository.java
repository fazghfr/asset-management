package com.sreeyasewu.assetlending.account;

import org.springframework.data.jpa.repository.*;
import java.util.Optional;
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    boolean existsByUsername(String username);
    @EntityGraph(attributePaths = "role")
    Optional<UserAccount> findByUsername(String username);
}
