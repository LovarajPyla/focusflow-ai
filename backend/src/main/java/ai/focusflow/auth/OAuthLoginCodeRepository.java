package ai.focusflow.auth;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthLoginCodeRepository extends JpaRepository<OAuthLoginCode, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from OAuthLoginCode c where c.codeHash = :hash")
    Optional<OAuthLoginCode> findByCodeHashForUpdate(@Param("hash") String hash);
}
