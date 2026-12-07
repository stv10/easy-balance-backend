package stv10.mb2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import stv10.mb2.model.Expense;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseRepository extends JpaRepository<Expense, UUID>, JpaSpecificationExecutor<Expense> {
    List<Expense> findAllByUserId(UUID userId);

    Optional<Expense> findByIdAndUserId(UUID id, UUID userId);

    List<Expense> findAllByIdInAndUserId(Collection<UUID> ids, UUID userId);

    List<Expense> findByUserIdAndCreatedAtBetween(UUID userId, LocalDateTime start, LocalDateTime end);

    List<Expense> findByUserIdAndFixedExpenseId(UUID userId, UUID fixedExpenseId);

    @Query("SELECT e FROM Expense e WHERE e.user.id = :userId AND e.tag.id = :tagId AND e.createdAt BETWEEN :start AND :end ORDER BY e.createdAt DESC")
    List<Expense> findByUserIdAndTagIdAndCreatedAtBetween(@Param("userId") UUID userId, @Param("tagId") UUID tagId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT e FROM Expense e WHERE e.user.id = :userId AND e.tag IS NULL AND e.createdAt BETWEEN :start AND :end ORDER BY e.createdAt DESC")
    List<Expense> findByUserIdAndTagIsNullAndCreatedAtBetween(@Param("userId") UUID userId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Modifying
    @Query("UPDATE Expense e SET e.tag = null WHERE e.tag.id = :tagId")
    void unlinkTag(@Param("tagId") UUID tagId);
}
