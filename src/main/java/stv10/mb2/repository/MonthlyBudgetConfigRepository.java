package stv10.mb2.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import stv10.mb2.model.MonthlyBudgetConfig;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MonthlyBudgetConfigRepository extends JpaRepository<MonthlyBudgetConfig, UUID> {
    Optional<MonthlyBudgetConfig> findByUserIdAndYearMonth(UUID userId, String yearMonth);

    List<MonthlyBudgetConfig> findByUserIdAndYearMonthIn(UUID userId, Collection<String> yearMonths);

    boolean existsByUserIdAndYearMonth(UUID userId, String yearMonth);
}
