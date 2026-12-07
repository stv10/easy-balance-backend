package stv10.mb2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import stv10.mb2.model.UserInvitation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserInvitationRepository extends JpaRepository<UserInvitation, UUID> {
  Optional<UserInvitation> findByToken(String token);

  List<UserInvitation> findAllByUsedAtIsNullOrderByCreatedAtDesc();

  List<UserInvitation> findAllByEmailIgnoreCaseAndUsedAtIsNull(String email);

  /** Atomically claims an invitation; returns 0 if it was already used or has expired. */
  @Modifying(clearAutomatically = true)
  @Query("UPDATE UserInvitation i SET i.usedAt = :now WHERE i.id = :id AND i.usedAt IS NULL AND i.expiresAt > :now")
  int markUsedIfUsable(@Param("id") UUID id, @Param("now") LocalDateTime now);

  /** Records the last send attempt (null = failed); a no-op if the invitation was used or deleted. */
  @Modifying(clearAutomatically = true)
  @Query("UPDATE UserInvitation i SET i.emailSentAt = :sentAt WHERE i.id = :id AND i.usedAt IS NULL")
  int updateEmailSentAt(@Param("id") UUID id, @Param("sentAt") LocalDateTime sentAt);
}
