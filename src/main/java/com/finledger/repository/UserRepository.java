package com.finledger.repository;

import com.finledger.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence operations for {@link User} entities.
 *
 * <p>All CRUD and pagination methods are inherited from {@link JpaRepository}.
 * Spring Data generates the implementation at startup — no @Impl class needed.
 */
@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Looks up a user by their unique email address.
     *
     * <p>Used during authentication and duplicate-email validation.
     *
     * @param email the email address to search for (case-sensitive)
     * @return an {@link Optional} containing the matched user, or empty if not found
     */
    Optional<User> findByEmail(String email);
}
