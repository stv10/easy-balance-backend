package stv10.mb2.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import stv10.mb2.dto.CategoryTrendDTO;
import stv10.mb2.dto.MonthlyTrendDTO;
import stv10.mb2.dto.MonthlyTrendsDTO;
import stv10.mb2.model.BudgetConfig;
import stv10.mb2.model.Expense;
import stv10.mb2.model.ExpenseCategory;
import stv10.mb2.model.MonthlyBudgetConfig;
import stv10.mb2.model.FixedExpense;
import stv10.mb2.model.MonthlyFixedExpense;
import stv10.mb2.model.User;
import stv10.mb2.repository.BudgetConfigRepository;
import stv10.mb2.repository.ExpenseRepository;
import stv10.mb2.repository.FixedExpenseRepository;
import stv10.mb2.repository.MonthlyBudgetConfigRepository;
import stv10.mb2.repository.MonthlyFixedExpenseRepository;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

  @Mock
  private BudgetConfigRepository budgetConfigRepository;

  @Mock
  private MonthlyBudgetConfigRepository monthlyBudgetConfigRepository;

  @Mock
  private ExpenseRepository expenseRepository;

  @Mock
  private MonthlyFixedExpenseRepository monthlyFixedExpenseRepository;

  @Mock
  private FixedExpenseRepository fixedExpenseRepository;

  @Mock
  private ExpenseService expenseService;

  @Mock
  private CurrentUserService currentUserService;

  @InjectMocks
  private DashboardService dashboardService;

  private User user;
  private UUID userId;
  private BudgetConfig globalConfig;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    user = new User();
    user.setId(userId);
    lenient().when(currentUserService.getCurrentUser()).thenReturn(user);
    lenient().when(currentUserService.getCurrentUserId()).thenReturn(userId);
    globalConfig = new BudgetConfig();
    globalConfig.setId(UUID.randomUUID());
    globalConfig.setTotalAmount(new BigDecimal("1000.00"));
    globalConfig.setVidaPercentage(50);
    globalConfig.setOcioPercentage(30);
    globalConfig.setInversionPercentage(20);
  }

  private Expense expense(ExpenseCategory category, String amount, LocalDateTime createdAt, UUID fixedExpenseId) {
    Expense e = new Expense();
    e.setId(UUID.randomUUID());
    e.setCategory(category);
    e.setAmount(new BigDecimal(amount));
    e.setCreatedAt(createdAt);
    e.setFixedExpenseId(fixedExpenseId);
    return e;
  }

  private MonthlyBudgetConfig snapshot(String yearMonth, String total, int vida, int ocio, int inversion) {
    return MonthlyBudgetConfig.builder()
        .yearMonth(yearMonth)
        .totalAmount(new BigDecimal(total))
        .vidaPercentage(vida)
        .ocioPercentage(ocio)
        .inversionPercentage(inversion)
        .build();
  }

  private void stubQueries(
      List<MonthlyBudgetConfig> configs,
      List<MonthlyFixedExpense> fixed,
      List<Expense> expenses) {
    when(monthlyBudgetConfigRepository.findByUserIdAndYearMonthIn(eq(userId), any(Collection.class))).thenReturn(configs);
    when(monthlyFixedExpenseRepository.findByUserIdAndYearMonthIn(eq(userId), any(Collection.class))).thenReturn(fixed);
    when(expenseRepository.findByUserIdAndCreatedAtBetween(eq(userId), any(LocalDateTime.class), any(LocalDateTime.class)))
        .thenReturn(expenses);
    when(budgetConfigRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(globalConfig));
  }

  @Test
  void getMonthlyTrends_UsesSnapshotAndSplitsFixedAndVariableSpending() {
    UUID mfeId = UUID.randomUUID();
    MonthlyFixedExpense rent = MonthlyFixedExpense.builder()
        .id(mfeId).yearMonth("2026-03").description("Rent")
        .amount(new BigDecimal("300.00")).category(ExpenseCategory.VIDA).build();

    stubQueries(
        List.of(snapshot("2026-03", "2000.00", 60, 25, 15)),
        List.of(rent),
        List.of(
            expense(ExpenseCategory.VIDA, "300.00", LocalDateTime.of(2026, 3, 5, 10, 0), mfeId),
            expense(ExpenseCategory.VIDA, "120.50", LocalDateTime.of(2026, 3, 10, 10, 0), null),
            expense(ExpenseCategory.OCIO, "80.00", LocalDateTime.of(2026, 3, 31, 23, 59), null)));

    MonthlyTrendsDTO result = dashboardService.getMonthlyTrends(1, "2026-03");

    MonthlyTrendDTO march = result.series().getFirst();
    assertTrue(march.hasBudgetSnapshot());
    assertEquals(0, new BigDecimal("2000.00").compareTo(march.totalBudget()));
    assertEquals(0, new BigDecimal("500.50").compareTo(march.totalSpent()));

    CategoryTrendDTO vida = march.categories().get(ExpenseCategory.VIDA);
    assertEquals(0, new BigDecimal("1200.00").compareTo(vida.budgeted()));
    assertEquals(0, new BigDecimal("300.00").compareTo(vida.fixedSpent()));
    assertEquals(0, new BigDecimal("120.50").compareTo(vida.variableSpent()));
    assertEquals(0, new BigDecimal("420.50").compareTo(vida.spent()));
    assertEquals(0, new BigDecimal("779.50").compareTo(vida.difference()));

    CategoryTrendDTO ocio = march.categories().get(ExpenseCategory.OCIO);
    assertEquals(0, new BigDecimal("500.00").compareTo(ocio.budgeted()));
    assertEquals(0, new BigDecimal("80.00").compareTo(ocio.variableSpent()));
  }

  @Test
  void getMonthlyTrends_FallsBackToGlobalConfigForCurrentMonthWithoutSnapshot() {
    YearMonth now = YearMonth.now();
    stubQueries(List.of(), List.of(), List.of());

    MonthlyTrendsDTO result = dashboardService.getMonthlyTrends(1, now.toString());

    MonthlyTrendDTO current = result.series().getFirst();
    assertFalse(current.hasBudgetSnapshot());
    assertEquals(0, new BigDecimal("1000.00").compareTo(current.totalBudget()));
    assertEquals(0, new BigDecimal("500.00")
        .compareTo(current.categories().get(ExpenseCategory.VIDA).budgeted()));
    assertEquals(0, new BigDecimal("200.00")
        .compareTo(current.categories().get(ExpenseCategory.INVERSION).budgeted()));
  }

  @Test
  void getMonthlyTrends_ReturnsZeroBudgetForPastMonthWithoutSnapshotOrActivity() {
    YearMonth past = YearMonth.now().minusMonths(3);
    stubQueries(List.of(), List.of(), List.of());

    MonthlyTrendsDTO result = dashboardService.getMonthlyTrends(1, past.toString());

    MonthlyTrendDTO month = result.series().getFirst();
    assertFalse(month.hasBudgetSnapshot());
    assertEquals(0, BigDecimal.ZERO.compareTo(month.totalBudget()));
    assertEquals(ExpenseCategory.values().length, month.categories().size());
    for (ExpenseCategory category : ExpenseCategory.values()) {
      assertEquals(0, BigDecimal.ZERO.compareTo(month.categories().get(category).budgeted()));
      assertEquals(0, BigDecimal.ZERO.compareTo(month.categories().get(category).spent()));
    }
  }

  @Test
  void getMonthlyTrends_ClampsMonthsAndReturnsAscendingSeries() {
    stubQueries(List.of(), List.of(), List.of());

    MonthlyTrendsDTO defaults = dashboardService.getMonthlyTrends(null, "2026-06");
    assertEquals(6, defaults.series().size());
    assertEquals("2026-01", defaults.startYearMonth());
    assertEquals("2026-06", defaults.endYearMonth());
    assertEquals("2026-01", defaults.series().get(0).yearMonth());
    assertEquals("2026-06", defaults.series().get(5).yearMonth());

    assertEquals(24, dashboardService.getMonthlyTrends(100, "2026-06").series().size());
    assertEquals(1, dashboardService.getMonthlyTrends(0, "2026-06").series().size());
    assertEquals(YearMonth.now().toString(),
        dashboardService.getMonthlyTrends(6, "garbage").endYearMonth());
  }

  @Test
  void getMonthlyTrends_ComputesUnpaidFixedAndDifference() {
    UUID paidId = UUID.randomUUID();
    UUID unpaidId = UUID.randomUUID();
    MonthlyFixedExpense paid = MonthlyFixedExpense.builder()
        .id(paidId).yearMonth("2026-02").description("Internet")
        .amount(new BigDecimal("50.00")).category(ExpenseCategory.OCIO).build();
    MonthlyFixedExpense unpaid = MonthlyFixedExpense.builder()
        .id(unpaidId).yearMonth("2026-02").description("Gym")
        .amount(new BigDecimal("70.00")).category(ExpenseCategory.OCIO).build();

    stubQueries(
        List.of(snapshot("2026-02", "1000.00", 50, 30, 20)),
        List.of(paid, unpaid),
        List.of(expense(ExpenseCategory.OCIO, "350.00", LocalDateTime.of(2026, 2, 12, 9, 0), paidId)));

    MonthlyTrendsDTO result = dashboardService.getMonthlyTrends(1, "2026-02");

    CategoryTrendDTO ocio = result.series().getFirst().categories().get(ExpenseCategory.OCIO);
    assertEquals(0, new BigDecimal("70.00").compareTo(ocio.unpaidFixed()));
    assertEquals(0, new BigDecimal("350.00").compareTo(ocio.spent()));
    assertEquals(0, new BigDecimal("-50.00").compareTo(ocio.difference()));
  }

  @Test
  @SuppressWarnings("unchecked")
  void generateMonthlyExpenses_SetsCurrentUserOnSnapshotAndCopiesFromUserTemplates() {
    FixedExpense template = new FixedExpense();
    template.setId(UUID.randomUUID());
    template.setDescription("Rent");
    template.setAmount(new BigDecimal("300.00"));
    template.setCategory(ExpenseCategory.VIDA);
    template.setDueDay(5);

    when(budgetConfigRepository.findByUserId(userId)).thenReturn(java.util.Optional.of(globalConfig));
    when(fixedExpenseRepository.findAllByUserId(userId)).thenReturn(List.of(template));

    dashboardService.generateMonthlyExpenses("2026-08");

    ArgumentCaptor<MonthlyBudgetConfig> snapshotCaptor = ArgumentCaptor.forClass(MonthlyBudgetConfig.class);
    verify(monthlyBudgetConfigRepository).save(snapshotCaptor.capture());
    assertSame(user, snapshotCaptor.getValue().getUser());

    ArgumentCaptor<List<MonthlyFixedExpense>> copiesCaptor = ArgumentCaptor.forClass(List.class);
    verify(monthlyFixedExpenseRepository).saveAll(copiesCaptor.capture());
    assertEquals(1, copiesCaptor.getValue().size());
    assertSame(user, copiesCaptor.getValue().getFirst().getUser());
    assertEquals("Rent", copiesCaptor.getValue().getFirst().getDescription());
  }

  @Test
  void generateMonthlyExpenses_AlreadyGeneratedForUser_Throws() {
    when(monthlyFixedExpenseRepository.existsByUserIdAndYearMonth(userId, "2026-08")).thenReturn(true);

    org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
        () -> dashboardService.generateMonthlyExpenses("2026-08"));
  }
}
