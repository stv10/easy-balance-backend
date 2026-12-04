package stv10.mb2.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import stv10.mb2.dto.CategoryTrendDTO;
import stv10.mb2.dto.MonthlyTrendDTO;
import stv10.mb2.model.BudgetConfig;
import stv10.mb2.model.Expense;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.MonthlyBudgetConfig;
import stv10.mb2.model.MonthlyFixedExpense;
import stv10.mb2.service.MonthlyTrendCalculator.ResolvedBudget;
import stv10.mb2.service.MonthlyTrendCalculator.TrendData;

class MonthlyTrendCalculatorTest {

  private static final YearMonth MARCH = YearMonth.of(2026, 3);

  private Expense expense(ExpenseCategory category, String amount, LocalDateTime createdAt, UUID fixedExpenseId) {
    Expense e = new Expense();
    e.setId(UUID.randomUUID());
    e.setCategory(category);
    e.setAmount(amount == null ? null : new BigDecimal(amount));
    e.setCreatedAt(createdAt);
    e.setFixedExpenseId(fixedExpenseId);
    return e;
  }

  private MonthlyFixedExpense fixed(UUID id, ExpenseCategory category, String amount) {
    return MonthlyFixedExpense.builder()
        .id(id).yearMonth("2026-03").description("fixed")
        .amount(amount == null ? null : new BigDecimal(amount)).category(category).build();
  }

  private MonthlyBudgetConfig snapshot(String yearMonth, String total, Integer vida, Integer ocio, Integer inversion) {
    return MonthlyBudgetConfig.builder()
        .yearMonth(yearMonth)
        .totalAmount(new BigDecimal(total))
        .vidaPercentage(vida)
        .ocioPercentage(ocio)
        .inversionPercentage(inversion)
        .build();
  }

  private BudgetConfig global(String total, Integer vida, Integer ocio, Integer inversion) {
    BudgetConfig gc = new BudgetConfig();
    gc.setId(UUID.randomUUID());
    gc.setTotalAmount(new BigDecimal(total));
    gc.setVidaPercentage(vida);
    gc.setOcioPercentage(ocio);
    gc.setInversionPercentage(inversion);
    return gc;
  }

  private void assertAmount(String expected, BigDecimal actual) {
    assertNotNull(actual);
    assertEquals(0, new BigDecimal(expected).compareTo(actual), "expected " + expected + " but was " + actual);
  }

  // --- resolveMonthsSize

  @Test
  void resolveMonthsSize_NullReturnsDefault() {
    assertEquals(6, MonthlyTrendCalculator.resolveMonthsSize(null, 6, 24));
  }

  @Test
  void resolveMonthsSize_AboveMaxIsClampedToMax() {
    assertEquals(24, MonthlyTrendCalculator.resolveMonthsSize(100, 6, 24));
  }

  @Test
  void resolveMonthsSize_BelowOneIsClampedToOne() {
    assertEquals(1, MonthlyTrendCalculator.resolveMonthsSize(0, 6, 24));
    assertEquals(1, MonthlyTrendCalculator.resolveMonthsSize(-5, 6, 24));
  }

  @Test
  void resolveMonthsSize_InRangeIsKept() {
    assertEquals(12, MonthlyTrendCalculator.resolveMonthsSize(12, 6, 24));
  }

  // --- parseYearMonthOrDefault

  @Test
  void parseYearMonthOrDefault_NullReturnsFallback() {
    assertEquals(MARCH, MonthlyTrendCalculator.parseYearMonthOrDefault(null, MARCH));
  }

  @Test
  void parseYearMonthOrDefault_BlankReturnsFallback() {
    assertEquals(MARCH, MonthlyTrendCalculator.parseYearMonthOrDefault("   ", MARCH));
  }

  @Test
  void parseYearMonthOrDefault_GarbageReturnsFallback() {
    assertEquals(MARCH, MonthlyTrendCalculator.parseYearMonthOrDefault("not-a-month", MARCH));
  }

  @Test
  void parseYearMonthOrDefault_TrimsAndParsesValidValue() {
    assertEquals(YearMonth.of(2026, 3), MonthlyTrendCalculator.parseYearMonthOrDefault(" 2026-03 ", YearMonth.of(2000, 1)));
  }

  // --- buildYearMonthRange

  @Test
  void buildYearMonthRange_IsAscending() {
    assertEquals(List.of("2026-01", "2026-02", "2026-03"),
        MonthlyTrendCalculator.buildYearMonthRange(YearMonth.of(2026, 1), 3));
  }

  @Test
  void buildYearMonthRange_CrossesYearBoundary() {
    assertEquals(List.of("2025-11", "2025-12", "2026-01", "2026-02"),
        MonthlyTrendCalculator.buildYearMonthRange(YearMonth.of(2025, 11), 4));
  }

  // --- grouping and indexing

  @Test
  void groupExpensesByMonth_SkipsNullCreatedAtAndGroupsByMonth() {
    Expense march1 = expense(ExpenseCategory.VIDA, "10", LocalDateTime.of(2026, 3, 1, 8, 0), null);
    Expense march2 = expense(ExpenseCategory.OCIO, "20", LocalDateTime.of(2026, 3, 31, 23, 59), null);
    Expense april = expense(ExpenseCategory.VIDA, "30", LocalDateTime.of(2026, 4, 2, 8, 0), null);
    Expense undated = expense(ExpenseCategory.VIDA, "40", null, null);

    Map<String, List<Expense>> grouped =
        MonthlyTrendCalculator.groupExpensesByMonth(List.of(march1, undated, march2, april));

    assertEquals(2, grouped.size());
    assertEquals(List.of(march1, march2), grouped.get("2026-03"));
    assertEquals(List.of(april), grouped.get("2026-04"));
  }

  @Test
  void groupFixedByMonth_GroupsByYearMonth() {
    MonthlyFixedExpense a = fixed(UUID.randomUUID(), ExpenseCategory.VIDA, "1");
    MonthlyFixedExpense b = fixed(UUID.randomUUID(), ExpenseCategory.OCIO, "2");
    b.setYearMonth("2026-04");

    Map<String, List<MonthlyFixedExpense>> grouped = MonthlyTrendCalculator.groupFixedByMonth(List.of(a, b));

    assertEquals(List.of(a), grouped.get("2026-03"));
    assertEquals(List.of(b), grouped.get("2026-04"));
  }

  @Test
  void indexConfigsByMonth_DuplicateKeyDoesNotThrowAndLastWins() {
    MonthlyBudgetConfig first = snapshot("2026-03", "100", 50, 30, 20);
    MonthlyBudgetConfig last = snapshot("2026-03", "200", 50, 30, 20);

    Map<String, MonthlyBudgetConfig> indexed = MonthlyTrendCalculator.indexConfigsByMonth(List.of(first, last));

    assertEquals(1, indexed.size());
    assertSame(last, indexed.get("2026-03"));
  }

  // --- resolveBudget

  @Test
  void resolveBudget_PrefersSnapshotOverGlobalConfig() {
    ResolvedBudget budget = MonthlyTrendCalculator.resolveBudget(
        snapshot("2026-03", "2000.00", 60, 25, 15),
        Optional.of(global("1000.00", 50, 30, 20)),
        true);

    assertTrue(budget.hasSnapshot());
    assertAmount("2000.00", budget.totalBudget());
    assertEquals(60, budget.vidaPct());
    assertEquals(25, budget.ocioPct());
    assertEquals(15, budget.inversionPct());
  }

  @Test
  void resolveBudget_UsesGlobalWhenMonthHasActivityOrIsCurrent() {
    ResolvedBudget budget = MonthlyTrendCalculator.resolveBudget(
        null, Optional.of(global("1000.00", 50, 30, 20)), true);

    assertFalse(budget.hasSnapshot());
    assertAmount("1000.00", budget.totalBudget());
    assertEquals(50, budget.vidaPct());
    assertEquals(30, budget.ocioPct());
    assertEquals(20, budget.inversionPct());
  }

  @Test
  void resolveBudget_ZeroWhenNoActivityAndNotCurrent() {
    ResolvedBudget budget = MonthlyTrendCalculator.resolveBudget(
        null, Optional.of(global("1000.00", 50, 30, 20)), false);

    assertFalse(budget.hasSnapshot());
    assertAmount("0", budget.totalBudget());
    assertEquals(0, budget.vidaPct());
  }

  @Test
  void resolveBudget_ZeroWhenGlobalAbsent() {
    ResolvedBudget budget = MonthlyTrendCalculator.resolveBudget(null, Optional.empty(), true);

    assertFalse(budget.hasSnapshot());
    assertAmount("0", budget.totalBudget());
    assertEquals(0, budget.inversionPct());
  }

  @Test
  void resolveBudget_NullGlobalPercentagesAreTreatedAsZero() {
    ResolvedBudget budget = MonthlyTrendCalculator.resolveBudget(
        null, Optional.of(global("1000.00", null, 30, null)), true);

    assertAmount("1000.00", budget.totalBudget());
    assertEquals(0, budget.vidaPct());
    assertEquals(30, budget.ocioPct());
    assertEquals(0, budget.inversionPct());
  }

  @Test
  void resolveBudget_NullSnapshotPercentagesAreTreatedAsZero() {
    ResolvedBudget budget = MonthlyTrendCalculator.resolveBudget(
        snapshot("2026-03", "500.00", null, null, 100), Optional.empty(), false);

    assertTrue(budget.hasSnapshot());
    assertEquals(0, budget.vidaPct());
    assertEquals(0, budget.ocioPct());
    assertEquals(100, budget.inversionPct());
  }

  @Test
  void resolvedBudgetEmpty_HasZeroTotalAndNoSnapshot() {
    ResolvedBudget empty = ResolvedBudget.empty();

    assertAmount("0", empty.totalBudget());
    assertEquals(0, empty.vidaPct());
    assertFalse(empty.hasSnapshot());
  }

  @Test
  void resolvedBudgetPercentageFor_ReturnsPercentagePerCategory() {
    ResolvedBudget budget = new ResolvedBudget(new BigDecimal("100"), 50, 30, 20, true);

    assertEquals(50, budget.percentageFor(ExpenseCategory.VIDA));
    assertEquals(30, budget.percentageFor(ExpenseCategory.OCIO));
    assertEquals(20, budget.percentageFor(ExpenseCategory.INVERSION));
  }

  // --- buildCategoryTrend

  @Test
  void buildCategoryTrend_SplitsFixedVariableUnpaidAndDifference() {
    UUID paidId = UUID.randomUUID();
    UUID unpaidId = UUID.randomUUID();
    ResolvedBudget budget = new ResolvedBudget(new BigDecimal("2000.00"), 60, 25, 15, true);

    CategoryTrendDTO dto = MonthlyTrendCalculator.buildCategoryTrend(
        ExpenseCategory.VIDA,
        budget,
        List.of(
            expense(ExpenseCategory.VIDA, "300.00", LocalDateTime.of(2026, 3, 5, 10, 0), paidId),
            expense(ExpenseCategory.VIDA, "120.50", LocalDateTime.of(2026, 3, 10, 10, 0), null)),
        List.of(
            fixed(paidId, ExpenseCategory.VIDA, "300.00"),
            fixed(unpaidId, ExpenseCategory.VIDA, "150.00")),
        Set.of(paidId));

    assertAmount("1200.00", dto.budgeted());
    assertAmount("300.00", dto.fixedSpent());
    assertAmount("120.50", dto.variableSpent());
    assertAmount("420.50", dto.spent());
    assertAmount("150.00", dto.unpaidFixed());
    assertAmount("779.50", dto.difference());
  }

  @Test
  void buildCategoryTrend_IgnoresNullAmounts() {
    UUID fixedId = UUID.randomUUID();
    ResolvedBudget budget = new ResolvedBudget(new BigDecimal("1000.00"), 50, 30, 20, false);

    CategoryTrendDTO dto = MonthlyTrendCalculator.buildCategoryTrend(
        ExpenseCategory.OCIO,
        budget,
        List.of(
            expense(ExpenseCategory.OCIO, null, LocalDateTime.of(2026, 3, 5, 10, 0), null),
            expense(ExpenseCategory.OCIO, "40.00", LocalDateTime.of(2026, 3, 6, 10, 0), null)),
        List.of(fixed(fixedId, ExpenseCategory.OCIO, null)),
        Set.of());

    assertAmount("40.00", dto.spent());
    assertAmount("40.00", dto.variableSpent());
    assertAmount("0", dto.fixedSpent());
    assertAmount("0", dto.unpaidFixed());
    assertAmount("260.00", dto.difference());
  }

  @Test
  void buildCategoryTrend_ExcludesItemsFromOtherCategories() {
    UUID otherFixedId = UUID.randomUUID();
    ResolvedBudget budget = new ResolvedBudget(new BigDecimal("1000.00"), 50, 30, 20, false);

    CategoryTrendDTO dto = MonthlyTrendCalculator.buildCategoryTrend(
        ExpenseCategory.INVERSION,
        budget,
        List.of(
            expense(ExpenseCategory.VIDA, "99.00", LocalDateTime.of(2026, 3, 5, 10, 0), null),
            expense(ExpenseCategory.OCIO, "77.00", LocalDateTime.of(2026, 3, 6, 10, 0), otherFixedId)),
        List.of(fixed(otherFixedId, ExpenseCategory.OCIO, "55.00")),
        Set.of());

    assertAmount("200.00", dto.budgeted());
    assertAmount("0", dto.spent());
    assertAmount("0", dto.unpaidFixed());
    assertAmount("200.00", dto.difference());
  }

  // --- buildMonthlyTrend

  @Test
  void buildMonthlyTrend_SumsSpentAcrossCategoriesAndPropagatesSnapshot() {
    UUID rentId = UUID.randomUUID();
    TrendData data = new TrendData(
        Map.of("2026-03", snapshot("2026-03", "2000.00", 60, 25, 15)),
        Map.of("2026-03", List.of(fixed(rentId, ExpenseCategory.VIDA, "300.00"))),
        Map.of("2026-03", List.of(
            expense(ExpenseCategory.VIDA, "300.00", LocalDateTime.of(2026, 3, 5, 10, 0), rentId),
            expense(ExpenseCategory.VIDA, "120.50", LocalDateTime.of(2026, 3, 10, 10, 0), null),
            expense(ExpenseCategory.OCIO, "80.00", LocalDateTime.of(2026, 3, 31, 23, 59), null))),
        Optional.empty());

    MonthlyTrendDTO dto = MonthlyTrendCalculator.buildMonthlyTrend("2026-03", YearMonth.of(2026, 5), data);

    assertEquals("2026-03", dto.yearMonth());
    assertEquals(ExpenseService.formatMonthLabel(MARCH), dto.label());
    assertTrue(dto.hasBudgetSnapshot());
    assertAmount("2000.00", dto.totalBudget());
    assertAmount("500.50", dto.totalSpent());
    assertEquals(3, dto.categories().size());
    for (ExpenseCategory category : ExpenseCategory.values()) {
      assertTrue(dto.categories().containsKey(category));
    }
    assertAmount("80.00", dto.categories().get(ExpenseCategory.OCIO).spent());
  }

  @Test
  void buildMonthlyTrend_CurrentMonthWithoutActivityUsesGlobalConfig() {
    TrendData data = new TrendData(Map.of(), Map.of(), Map.of(), Optional.of(global("1000.00", 50, 30, 20)));

    MonthlyTrendDTO dto = MonthlyTrendCalculator.buildMonthlyTrend("2026-03", MARCH, data);

    assertFalse(dto.hasBudgetSnapshot());
    assertAmount("1000.00", dto.totalBudget());
    assertAmount("500.00", dto.categories().get(ExpenseCategory.VIDA).budgeted());
  }

  @Test
  void buildMonthlyTrend_PastMonthWithoutActivityHasZeroBudget() {
    TrendData data = new TrendData(Map.of(), Map.of(), Map.of(), Optional.of(global("1000.00", 50, 30, 20)));

    MonthlyTrendDTO dto = MonthlyTrendCalculator.buildMonthlyTrend("2026-03", YearMonth.of(2026, 5), data);

    assertFalse(dto.hasBudgetSnapshot());
    assertAmount("0", dto.totalBudget());
    assertAmount("0", dto.totalSpent());
  }
}
