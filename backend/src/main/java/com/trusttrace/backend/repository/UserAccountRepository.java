package com.trusttrace.backend.repository;

import com.trusttrace.backend.entity.Role;
import com.trusttrace.backend.entity.UserAccount;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    Optional<UserAccount> findByPublicId(String publicId);
    boolean existsByEmailIgnoreCase(String email);
    long countByRole(Role role);
}
