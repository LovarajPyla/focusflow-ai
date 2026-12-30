package ai.focusflow.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUser, String> {
    boolean existsByUsernameIgnoreCase(String username);
    Optional<AppUser> findByUsernameIgnoreCase(String username);
    Optional<AppUser> findByRecoveryEmailIgnoreCase(String email);
    Optional<AppUser> findByGoogleSubject(String subject);

    @Query("select u.tokenVersion from AppUser u where u.id = :id")
    Optional<Integer> findTokenVersionById(@Param("id") String id);

    @Query("select u.timezone from AppUser u where u.id = :id")
    Optional<String> findTimezoneById(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = :id")
    Optional<AppUser> findByIdForUpdate(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where lower(u.username) = lower(:username)")
    Optional<AppUser> findByUsernameForUpdate(@Param("username") String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where lower(u.recoveryEmail) = lower(:email)")
    Optional<AppUser> findByRecoveryEmailForUpdate(@Param("email") String email);
}
