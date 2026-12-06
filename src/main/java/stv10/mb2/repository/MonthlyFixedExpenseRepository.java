package stv10.mb2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import stv10.mb2.model.MonthlyFixedExpense;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MonthlyFixedExpenseRepository extends JpaRepository<MonthlyFixedExpense, UUID> {
    List<MonthlyFixedExpense> findByUserIdAndYearMonth(UUID userId, String yearMonth);
    List<MonthlyFixedExpense> findByUserIdAndYearMonthIn(UUID userId, Collection<String> yearMonths);
    Optional<MonthlyFixedExpense> findByIdAndUserId(UUID id, UUID userId);
    boolean existsByUserIdAndYearMonth(UUID userId, String yearMonth);

    @Modifying
    @Query("UPDATE MonthlyFixedExpense mfe SET mfe.tag = null WHERE mfe.tag.id = :tagId")
    void unlinkTag(@Param("tagId") UUID tagId);
}
