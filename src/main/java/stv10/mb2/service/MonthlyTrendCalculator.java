package stv10.mb2.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import stv10.mb2.dto.CategoryTrendDTO;
import stv10.mb2.dto.MonthlyTrendDTO;
import stv10.mb2.model.BudgetConfig;
import stv10.mb2.model.Expense;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.MonthlyBudgetConfig;
import stv10.mb2.model.MonthlyFixedExpense;

/**
 * Pure calculation helpers for the monthly trends report. No repositories and no clock access:
 * the current month is always passed in by the caller.
 */
final class MonthlyTrendCalculator {

  private static final BigDecimal ONE_HUNDRED = new BigDecimal(100);

  private MonthlyTrendCalculator() {
  }

  /** Pre-loaded data for the whole requested range, indexed by year-month. */
  record TrendData(
      Map<String, MonthlyBudgetConfig> configsByMonth,
      Map<String, List<MonthlyFixedExpense>> fixedByMonth,
      Map<String, List<Expense>> expensesByMonth,
      Optional<BudgetConfig> globalConfig) {
  }

  /** Budget amount and category percentages effective for one month. */
  record ResolvedBudget(
      BigDecimal totalBudget, int vidaPct, int ocioPct, int inversionPct, boolean hasSnapshot) {

    static ResolvedBudget empty() {
      return new ResolvedBudget(BigDecimal.ZERO, 0, 0, 0, false);
    }

    int percentageFor(ExpenseCategory category) {
      return switch (category) {
        case VIDA -> vidaPct;
        case OCIO -> ocioPct;
        case INVERSION -> inversionPct;
      };
    }
  }

  static int resolveMonthsSize(Integer months, int defaultMonths, int maxMonths) {
    return months == null ? defaultMonths : Math.clamp(months, 1, maxMonths);
  }

  static YearMonth parseYearMonthOrDefault(String value, YearMonth fallback) {
    if (value == null || value.isBlank()) {
      return fallback;
    }
    try {
      return YearMonth.parse(value.trim());
    } catch (DateTimeParseException _) {
      return fallback;
    }
  }

  static List<String> buildYearMonthRange(YearMonth start, int size) {
    return IntStream.range(0, size)
        .mapToObj(i -> start.plusMonths(i).toString())
        .toList();
  }

  static Map<String, MonthlyBudgetConfig> indexConfigsByMonth(List<MonthlyBudgetConfig> configs) {
    return configs.stream()
        .collect(Collectors.toMap(MonthlyBudgetConfig::getYearMonth, Function.identity(), (a, b) -> b));
  }

  static Map<String, List<MonthlyFixedExpense>> groupFixedByMonth(List<MonthlyFixedExpense> fixed) {
    return fixed.stream().collect(Collectors.groupingBy(MonthlyFixedExpense::getYearMonth));
  }

  static Map<String, List<Expense>> groupExpensesByMonth(List<Expense> expenses) {
    return expenses.stream()
        .filter(e -> e.getCreatedAt() != null)
        .collect(Collectors.groupingBy(e -> YearMonth.from(e.getCreatedAt()).toString()));
  }

  static ResolvedBudget resolveBudget(
      MonthlyBudgetConfig snapshot, Optional<BudgetConfig> globalConfig, boolean hasActivityOrIsCurrent) {
    if (snapshot != null) {
      return new ResolvedBudget(
          snapshot.getTotalAmount(),
          orZero(snapshot.getVidaPercentage()),
          orZero(snapshot.getOcioPercentage()),
          orZero(snapshot.getInversionPercentage()),
          true);
    }
    if (globalConfig.isPresent() && hasActivityOrIsCurrent) {
      BudgetConfig gc = globalConfig.get();
      return new ResolvedBudget(
          gc.getTotalAmount(),
          orZero(gc.getVidaPercentage()),
          orZero(gc.getOcioPercentage()),
          orZero(gc.getInversionPercentage()),
          false);
    }
    return ResolvedBudget.empty();
  }

  static CategoryTrendDTO buildCategoryTrend(
      ExpenseCategory category,
      ResolvedBudget budget,
      List<Expense> monthExpenses,
      List<MonthlyFixedExpense> monthFixed,
      Set<UUID> paidFixedIds) {
    BigDecimal budgeted = budget.totalBudget()
        .multiply(new BigDecimal(budget.percentageFor(category)))
        .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);

    BigDecimal fixedSpent = sumAmounts(monthExpenses.stream()
        .filter(e -> e.getCategory() == category && e.getFixedExpenseId() != null)
        .map(Expense::getAmount));
    BigDecimal variableSpent = sumAmounts(monthExpenses.stream()
        .filter(e -> e.getCategory() == category && e.getFixedExpenseId() == null)
        .map(Expense::getAmount));
    BigDecimal unpaidFixed = sumAmounts(monthFixed.stream()
        .filter(mfe -> mfe.getCategory() == category && !paidFixedIds.contains(mfe.getId()))
        .map(MonthlyFixedExpense::getAmount));
    BigDecimal spent = fixedSpent.add(variableSpent);

    return new CategoryTrendDTO(
        budgeted, spent, fixedSpent, variableSpent, unpaidFixed, budgeted.subtract(spent));
  }

  static MonthlyTrendDTO buildMonthlyTrend(String yearMonth, YearMonth currentMonth, TrendData data) {
    List<MonthlyFixedExpense> monthFixed = data.fixedByMonth().getOrDefault(yearMonth, List.of());
    List<Expense> monthExpenses = data.expensesByMonth().getOrDefault(yearMonth, List.of());
    boolean hasActivityOrIsCurrent = yearMonth.equals(currentMonth.toString())
        || !monthExpenses.isEmpty()
        || !monthFixed.isEmpty();

    ResolvedBudget budget = resolveBudget(
        data.configsByMonth().get(yearMonth), data.globalConfig(), hasActivityOrIsCurrent);

    Set<UUID> paidFixedIds = monthExpenses.stream()
        .map(Expense::getFixedExpenseId)
        .filter(Objects::nonNull)
        .collect(Collectors.toSet());

    Map<ExpenseCategory, CategoryTrendDTO> categories = new EnumMap<>(ExpenseCategory.class);
    for (ExpenseCategory category : ExpenseCategory.values()) {
      categories.put(category, buildCategoryTrend(category, budget, monthExpenses, monthFixed, paidFixedIds));
    }

    BigDecimal totalSpent = categories.values().stream()
        .map(CategoryTrendDTO::spent)
        .reduce(BigDecimal.ZERO, BigDecimal::add);

    return new MonthlyTrendDTO(
        yearMonth,
        ExpenseService.formatMonthLabel(YearMonth.parse(yearMonth)),
        budget.totalBudget(),
        totalSpent,
        budget.hasSnapshot(),
        categories);
  }

  private static int orZero(Integer value) {
    return value == null ? 0 : value;
  }

  private static BigDecimal sumAmounts(Stream<BigDecimal> amounts) {
    return amounts
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }
}
