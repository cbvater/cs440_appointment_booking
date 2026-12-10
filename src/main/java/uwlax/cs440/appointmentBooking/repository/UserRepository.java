package uwlax.cs440.appointmentBooking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uwlax.cs440.appointmentBooking.model.User;

import java.util.List;
import java.util.Optional;

/**
 * REPOSITORY LAYER: talks to the database, and nothing else.
 *
 * Called by: UserService (never by controllers directly).
 * Calls: nothing. Spring generates the implementation at startup.
 *
 * JpaRepository<User, Long> already gives us save, findById, findAll,
 * delete, and so on, so only add methods the defaults don't cover.
 *
 * What belongs here:
 *  - Lookup methods named after the field, which Spring turns into queries
 *    (e.g. findByUsername, existsByUsername, findByRole)
 *  - Custom queries with @Query, if a method name gets too awkward
 *
 * What does NOT belong here:
 *  - Business rules (duplicate checks, password hashing, role logic)
 *  - Anything about web requests or pages
 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    List<User> findByRole(String role);
    List<User> findByRoleIn(List<String> roles);

    @Query("""
            SELECT u FROM User u
            WHERE (:name = '' OR LOWER(u.firstName) LIKE CONCAT('%', LOWER(:name), '%')
                OR LOWER(u.lastName) LIKE CONCAT('%', LOWER(:name), '%')
                OR LOWER(u.username) LIKE CONCAT('%', LOWER(:name), '%')
                OR LOWER(CONCAT(CONCAT(u.firstName, ' '), u.lastName))
                    LIKE CONCAT('%', LOWER(:name), '%'))
              AND (:role = '' OR u.role = :role)
              AND (:active IS NULL OR u.active = :active)
            ORDER BY u.lastName, u.firstName
            """)
    List<User> searchUsers(@Param("name") String name,
                           @Param("role") String role,
                           @Param("active") Boolean active);
}