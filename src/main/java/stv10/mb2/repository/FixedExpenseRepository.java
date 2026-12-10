package stv10.mb2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import stv10.mb2.model.FixedExpense;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FixedExpenseRepository extends JpaRepository<FixedExpense, UUID> {
    List<FixedExpense> findAllByUserId(UUID userId);

    Optional<FixedExpense> findByIdAndUserId(UUID id, UUID userId);

    // Intentionally cross-user: used by the daily email alert job, which runs outside a request.
    @Query("""
    SELECT fe FROM FixedExpense fe
    JOIN FETCH fe.user u
    LEFT JOIN Expense e ON e.fixedExpenseId = fe.id
        AND YEAR(e.createdAt) = :year
        AND MONTH(e.createdAt) = :month
    WHERE fe.dueDay = :dueDay
      AND u.enabled = true
      AND u.emailAlertsEnabled = true
      AND u.email IS NOT NULL
      AND e.id IS NULL
""")
    List<FixedExpense> findByDueDayWithActiveEmailAlertsAndNotPaid(
      @Param("dueDay") int dueDay,
      @Param("month") int month,
      @Param("year") int year
    );

    @Modifying
    @Query("UPDATE FixedExpense fe SET fe.tag = null WHERE fe.tag.id = :tagId")
    void unlinkTag(@Param("tagId") UUID tagId);
}
